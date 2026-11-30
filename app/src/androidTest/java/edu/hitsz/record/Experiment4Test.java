package edu.hitsz.record;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import edu.hitsz.MainActivity;
import edu.hitsz.MenuActivity;
import edu.hitsz.R;
import edu.hitsz.ScoreboardActivity;
import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.application.BaseGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class Experiment4Test {
    private static final String TEST_DB_NAME = "test_exp4_rank.db";
    private Context context;
    private RankDbHelper dbHelper;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.deleteDatabase(TEST_DB_NAME);
        dbHelper = new RankDbHelper(context, TEST_DB_NAME);
        RecordDaoProvider.setFactoryForTesting(
                (ctx, difficulty) -> new SqliteRecordDao(dbHelper, difficulty));
    }

    @After
    public void tearDown() {
        RecordDaoProvider.setFactoryForTesting(null);
        if (dbHelper != null) dbHelper.close();
        context.deleteDatabase(TEST_DB_NAME);
    }

    @Test
    public void sqliteDaoOrdersByScoreDescAndPersistsAcrossReopen() {
        SqliteRecordDao easyDao = new SqliteRecordDao(dbHelper, "EASY");
        easyDao.doAdd(new Record("甲", 100, "11-30 10:00"));
        easyDao.doAdd(new Record("乙", 300, "11-30 10:01"));
        easyDao.doAdd(new Record("丙", 100, "11-30 10:02"));
        new SqliteRecordDao(dbHelper, "HARD").doAdd(new Record("困难玩家", 999, "11-30 10:03"));

        // 关闭数据库再用同名文件重开，验证真持久化
        dbHelper.close();
        dbHelper = new RankDbHelper(context, TEST_DB_NAME);

        List<Record> easy = new SqliteRecordDao(dbHelper, "EASY").getAllRecords();
        assertEquals(3, easy.size());
        assertEquals("乙", easy.get(0).getUserName());
        assertEquals("甲", easy.get(1).getUserName());
        assertEquals("丙", easy.get(2).getUserName());

        List<Record> hard = new SqliteRecordDao(dbHelper, "HARD").getAllRecords();
        assertEquals(1, hard.size());
        assertEquals("困难玩家", hard.get(0).getUserName());
    }

    @Test
    public void sqliteDaoDeletesOnlySelectedRowById() {
        SqliteRecordDao dao = new SqliteRecordDao(dbHelper, "MEDIUM");
        dao.doAdd(new Record("同名", 200, "11-30 11:00"));
        dao.doAdd(new Record("同名", 200, "11-30 11:00"));
        dao.doAdd(new Record("另一人", 150, "11-30 11:01"));

        List<Record> before = dao.getAllRecords();
        assertEquals(3, before.size());
        dao.doDelete(before.get(0));

        List<Record> after = dao.getAllRecords();
        assertEquals(2, after.size());
        assertEquals("同名", after.get(0).getUserName());
        assertEquals("另一人", after.get(1).getUserName());
    }

    @Test
    public void scoreboardDisplaysSwitchesDifficultyAndDeletesRow() {
        RecordDaoProvider.open(context, "EASY").doAdd(new Record("第一名", 500, "11-30 12:00"));
        RecordDaoProvider.open(context, "EASY").doAdd(new Record("第二名", 200, "11-30 12:01"));
        RecordDaoProvider.open(context, "HARD").doAdd(new Record("困难大神", 880, "11-30 12:02"));

        Intent intent = new Intent(context, ScoreboardActivity.class)
                .putExtra(MainActivity.EXTRA_DIFFICULTY, "EASY");
        try (ActivityScenario<ScoreboardActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                ListView list = activity.findViewById(R.id.rank_list);
                assertEquals(2, list.getCount());
                View row0 = list.getAdapter().getView(0, null, list);
                assertEquals("第一名", ((TextView) row0.findViewById(R.id.rank_name)).getText().toString());
                assertEquals("500", ((TextView) row0.findViewById(R.id.rank_score)).getText().toString());

                // 点击第一行末尾“×”删除按钮
                row0.findViewById(R.id.rank_delete).performClick();
                assertEquals(1, list.getCount());
                View newRow0 = list.getAdapter().getView(0, null, list);
                assertEquals("第二名", ((TextView) newRow0.findViewById(R.id.rank_name)).getText().toString());
                assertEquals(1, RecordDaoProvider.open(context, "EASY").getAllRecords().size());

                // 切换到困难难度
                activity.findViewById(R.id.board_hard).performClick();
                assertEquals(1, list.getCount());
                View hardRow0 = list.getAdapter().getView(0, null, list);
                assertEquals("困难大神", ((TextView) hardRow0.findViewById(R.id.rank_name)).getText().toString());
            });
        }
    }

    @Test
    public void menuOpensScoreboardWithSelectedDifficulty() throws Exception {
        RecordDaoProvider.open(context, "MEDIUM").doAdd(new Record("普通榜首", 360, "11-30 13:00"));
        try (ActivityScenario<MenuActivity> scenario = ActivityScenario.launch(MenuActivity.class)) {
            scenario.onActivity(activity -> {
                activity.findViewById(R.id.difficulty_medium).performClick();
                activity.findViewById(R.id.view_scoreboard).performClick();
            });
            ScoreboardActivity board = waitForResumedActivity(ScoreboardActivity.class);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                ListView list = board.findViewById(R.id.rank_list);
                assertEquals(1, list.getCount());
                assertEquals("普通榜首", ((Record) list.getAdapter().getItem(0)).getUserName());
                board.finish();
            });
        }
    }

    @Test
    public void gameOverSavesPlayerNameOnceAndOpensScoreboard() throws Exception {
        Intent intent = new Intent(context, MainActivity.class)
                .putExtra(MainActivity.EXTRA_DIFFICULTY, "EASY")
                .putExtra(MainActivity.EXTRA_SOUND_ENABLED, false);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
            AtomicReference<BaseGame> gameRef = new AtomicReference<>();
            scenario.onActivity(activity -> {
                try {
                    BaseGame g = getField(MainActivity.class, activity, "game", BaseGame.class);
                    gameRef.set(g);
                    Object lock = getField(BaseGame.class, g, "gameLock", Object.class);
                    HeroAircraft hero = getField(BaseGame.class, g, "heroAircraft", HeroAircraft.class);
                    synchronized (lock) {
                        hero.decreaseHp(Integer.MAX_VALUE);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (!gameRef.get().isGameOver() && System.nanoTime() < deadline) Thread.sleep(20);
            assertTrue(gameRef.get().isGameOver());

            // 等结算弹窗出现
            AlertDialog dialog = waitForDialog(scenario);
            scenario.onActivity(activity -> {
                try {
                    EditText input = getField(MainActivity.class, activity, "nameInput", EditText.class);
                    assertNotNull(input);
                    input.setText("测试玩家");
                    dialog.getButton(DialogInterface.BUTTON_NEUTRAL).performClick();
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });

            ScoreboardActivity board = waitForResumedActivity(ScoreboardActivity.class);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                ListView list = board.findViewById(R.id.rank_list);
                assertEquals(1, list.getCount());
                assertEquals("测试玩家", ((Record) list.getAdapter().getItem(0)).getUserName());
                board.findViewById(R.id.scoreboard_back).performClick();
            });

            // 返回后弹窗重新出现，但不再带输入框，且数据库里仍然只有一条
            AlertDialog afterBack = waitForDialog(scenario);
            scenario.onActivity(activity -> {
                try {
                    EditText input = getField(MainActivity.class, activity, "nameInput", EditText.class);
                    assertNull("已保存过不应再出现输入框", input);
                    assertNotNull(afterBack);
                    assertEquals(1, RecordDaoProvider.open(context, "EASY").getAllRecords().size());
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        }
    }

    private static <T> T getField(Class<?> owner, Object target, String name, Class<T> type)
            throws ReflectiveOperationException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return type.cast(f.get(target));
    }

    private static AlertDialog waitForDialog(ActivityScenario<MainActivity> scenario) throws Exception {
        AtomicReference<AlertDialog> ref = new AtomicReference<>();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline) {
            scenario.onActivity(activity -> {
                try {
                    AlertDialog d = getField(MainActivity.class, activity, "resultDialog", AlertDialog.class);
                    if (d != null && d.isShowing()) ref.set(d);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
            if (ref.get() != null) return ref.get();
            Thread.sleep(25);
        }
        throw new AssertionError("Timed out waiting for resultDialog");
    }

    private static <T extends Activity> T waitForResumedActivity(Class<T> clazz) throws Exception {
        AtomicReference<T> ref = new AtomicReference<>();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                Collection<Activity> resumed = ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED);
                for (Activity a : resumed) {
                    if (clazz.isInstance(a)) {
                        ref.set(clazz.cast(a));
                        break;
                    }
                }
            });
            if (ref.get() != null) return ref.get();
            Thread.sleep(25);
        }
        throw new AssertionError("Timed out waiting for " + clazz.getSimpleName());
    }
}
