package edu.hitsz;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import edu.hitsz.application.BaseGame;
import edu.hitsz.application.Difficulty;
import edu.hitsz.application.EasyGame;
import edu.hitsz.application.MediumGame;
import edu.hitsz.application.HardGame;
import edu.hitsz.application.GameEvent;
import edu.hitsz.music.GameAudioManager;
import edu.hitsz.record.Record;
import edu.hitsz.record.RecordDaoProvider;

public class MainActivity extends AppCompatActivity {
    public static final String EXTRA_DIFFICULTY = "difficulty";
    public static final String EXTRA_SOUND_ENABLED = "sound_enabled";
    static final String EXTRA_HOST = "host";
    static final String EXTRA_NAME = "name";

    private BaseGame game;
    private OnlineClient battle;
    private boolean playing;
    private String opponent;
    private int opponentScore;
    private TextView status;
    private Difficulty difficulty;
    private GameAudioManager audio;
    private Handler gameHandler;
    private boolean resumed;
    private Integer finalScore;
    private AlertDialog resultDialog;
    /** 本局成绩已保存时的玩家名；为 null 表示还没保存。用它保证同一局只写入一次。 */
    private String savedName;
    /** 结算弹窗里的输入框，只在“尚未保存”的弹窗里存在。 */
    private EditText nameInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.game_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        difficulty = Difficulty.fromExtra(getIntent().getStringExtra(EXTRA_DIFFICULTY));
        status = findViewById(R.id.game_difficulty);
        status.setText(difficulty.getLabel());
        findViewById(R.id.leave_game).setOnClickListener(view -> finish());
        audio = new GameAudioManager(this, getIntent().getBooleanExtra(EXTRA_SOUND_ENABLED, true));
        game = createGame();
        if (getIntent().hasExtra(EXTRA_HOST)) {
            if (savedInstanceState != null) {
                // A recreated Activity cannot resume the old TCP session.
                finish();
            } else {
                status.setTextSize(15);
                status.setText(R.string.connecting);
                battle = new OnlineClient(getIntent().getStringExtra(EXTRA_HOST),
                        "JOIN " + difficulty.name() + " " + getIntent().getStringExtra(EXTRA_NAME),
                        this::onBattleMessage);
            }
        }

        gameHandler = new Handler(Looper.getMainLooper(), message -> {
            if (isFinishing() || isDestroyed()) return true;
            switch (message.what) {
                case GameEvent.HIT: audio.playEffect(R.raw.bullet_hit); break;
                case GameEvent.SUPPLY: audio.playEffect(R.raw.get_supply); break;
                case GameEvent.BOMB: audio.playEffect(R.raw.bomb_explosion); break;
                case GameEvent.BOSS: audio.setBossPresent(message.arg1 != 0); break;
                case GameEvent.SCORE:
                    if (battle != null && playing && finalScore == null) battle.send("SCORE " + message.arg1);
                    break;
                case GameEvent.GAME_OVER:
                    finishRound(message.arg1);
                    if (battle == null) showResult();
                    break;
                default: return false;
            }
            return true;
        });
        game.setEventHandler(gameHandler);
        ((FrameLayout) findViewById(R.id.game_container)).addView(game);
        if (savedInstanceState != null && savedInstanceState.containsKey("final_score")) {
            finalScore = savedInstanceState.getInt("final_score");
            savedName = savedInstanceState.getString("saved_name");
            audio.gameOver();
        }
    }

    // 主线程可能从游戏事件或恢复前台获知死亡，同一局只上报一次。
    private void finishRound(int score) {
        if (finalScore != null) return;
        finalScore = score;
        audio.gameOver();
        if (battle != null && playing) {
            status.setText(getString(R.string.watching, opponentScore));
            battle.send("DEAD " + score);
        }
    }

    private void onBattleMessage(String line) {
        if (isFinishing() || isDestroyed()) return;
        String[] parts = line.split(" ");
        switch (parts[0]) {
            case "WAIT":
                status.setText(getString(R.string.waiting, difficulty.getLabel()));
                return;
            case "START":
                opponent = line.substring(6);
                status.setText(getString(R.string.opponent, opponent, 0));
                playing = true;
                resumeRound();
                return;
            case "SCORE":
            case "DEAD":
                opponentScore = Integer.parseInt(parts[1]);
                int format = parts[0].equals("DEAD") ? R.string.opponent_dead : R.string.opponent;
                status.setText(finalScore == null ? getString(format, opponent, opponentScore)
                        : getString(R.string.watching, opponentScore));
                return;
            case "END":
                int mine = Integer.parseInt(parts[1]);
                int other = Integer.parseInt(parts[2]);
                int title = mine == other ? R.string.draw_game :
                        (mine > other ? R.string.won : R.string.lost_game);
                String result = getString(R.string.online_result,
                        getIntent().getStringExtra(EXTRA_NAME), mine, opponent, other);
                endBattle(title, result + ("OK".equals(parts[3]) ? "" : getString(R.string.unsaved)));
                return;
            default:
                endBattle(R.string.game_over, getString("LEFT".equals(line) ? R.string.left : R.string.lost));
        }
    }

    private void endBattle(int title, String message) {
        playing = false;
        battle.close();
        game.pauseGame();
        audio.pause();
        resultDialog = new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setCancelable(false).setPositiveButton(R.string.leave_game, (d, w) -> finish()).show();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        resumeRound();
    }

    private void resumeRound() {
        if (!resumed || isFinishing() || (battle != null && !playing)) return;
        if (game.isGameOver()) finishRound(game.getScore());
        // 结算页也恢复前台状态；finished 会阻止音乐，重开时则可立即播放。
        audio.resume();
        if (finalScore == null) {
            audio.setBossPresent(game.hasBoss());
            game.resumeGame();
        }
        if (battle == null) showResult();
    }

    @Override protected void onPause() {
        resumed = false;
        game.pauseGame();
        audio.pause();
        for (int event = GameEvent.HIT; event <= GameEvent.BOSS; event++) gameHandler.removeMessages(event);
        super.onPause();
    }

    private void showResult() {
        if (battle != null || !resumed || finalScore == null || isFinishing() || isDestroyed()
                || (resultDialog != null && resultDialog.isShowing())) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.game_over)
                .setCancelable(false);
        if (savedName == null) {
            // 还没保存：弹窗里嵌入姓名输入框
            View form = getLayoutInflater().inflate(R.layout.dialog_save_score, null);
            nameInput = form.findViewById(R.id.player_name);
            builder.setMessage(getString(R.string.game_result, difficulty.getLabel(), finalScore))
                    .setView(form);
        } else {
            // 已经保存过（例如看完排行榜返回）：不再让输入，避免同一局重复入榜
            nameInput = null;
            builder.setMessage(getString(R.string.game_result_saved,
                    difficulty.getLabel(), finalScore, savedName));
        }
        resultDialog = builder
                .setPositiveButton(R.string.play_again, (dialog, which) -> { saveScoreOnce(); startNewRound(); })
                .setNeutralButton(R.string.view_scoreboard, (dialog, which) -> { saveScoreOnce(); openScoreboard(); })
                .setNegativeButton(R.string.leave_game, (dialog, which) -> { saveScoreOnce(); finish(); })
                .show();
    }

    /** 把本局成绩写入排行榜。三个按钮都会调用它，但 savedName 保证只会真正写一次。 */
    private void saveScoreOnce() {
        if (savedName != null || finalScore == null) return;
        String name = nameInput == null ? "" : nameInput.getText().toString().trim();
        if (name.isEmpty()) name = getString(R.string.anonymous_player);
        String time = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date());
        RecordDaoProvider.open(this, difficulty.name()).doAdd(new Record(name, finalScore, time));
        savedName = name;
    }

    private void openScoreboard() {
        startActivity(new Intent(this, ScoreboardActivity.class)
                .putExtra(EXTRA_DIFFICULTY, difficulty.name()));
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        if (finalScore != null) outState.putInt("final_score", finalScore);
        else if (game.isGameOver()) outState.putInt("final_score", game.getScore());
        if (savedName != null) outState.putString("saved_name", savedName);
        super.onSaveInstanceState(outState);
    }

    private BaseGame createGame() {
        if (difficulty == Difficulty.HARD) return new HardGame(this);
        if (difficulty == Difficulty.MEDIUM) return new MediumGame(this);
        return new EasyGame(this);
    }

    private void startNewRound() {
        detachGame();
        FrameLayout container = findViewById(R.id.game_container);
        container.removeAllViews();
        if (resultDialog != null) {
            resultDialog.dismiss();
            resultDialog = null;
        }
        finalScore = null;
        savedName = null;
        audio.resetForNewGame();
        game = createGame();
        game.setEventHandler(gameHandler);
        container.addView(game);
        if (resumed) game.resumeGame();
    }

    private void detachGame() {
        game.pauseGame();
        game.setEventHandler(null);
        gameHandler.removeCallbacksAndMessages(null);
    }

    @Override protected void onDestroy() {
        if (battle != null) battle.close();
        detachGame();
        if (resultDialog != null) resultDialog.dismiss();
        audio.release();
        super.onDestroy();
    }
}
