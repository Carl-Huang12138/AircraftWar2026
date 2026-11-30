package edu.hitsz;

import android.os.Bundle;
import android.widget.ListView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButtonToggleGroup;

import java.util.ArrayList;

import edu.hitsz.application.Difficulty;
import edu.hitsz.record.Record;
import edu.hitsz.record.RecordDao;
import edu.hitsz.record.RecordDaoProvider;

/** 排行榜页面：Activity 只负责“选哪个难度、向 DAO 要数据、交给 Adapter 显示”。 */
public class ScoreboardActivity extends AppCompatActivity {
    private RankAdapter adapter;
    private RecordDao dao;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scoreboard);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.scoreboard_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // ListView 三步：找到控件 → 创建 Adapter → setAdapter
        ListView list = findViewById(R.id.rank_list);
        list.setEmptyView(findViewById(R.id.rank_empty));
        adapter = new RankAdapter(this, new ArrayList<>());
        adapter.setOnDeleteListener(this::deleteRecord);
        list.setAdapter(adapter);

        MaterialButtonToggleGroup group = findViewById(R.id.board_difficulty);
        group.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (isChecked) showBoard(difficultyOf(checkedId));
        });
        // 默认显示 Intent 传来的难度（菜单里当前选中的），check() 会触发上面的监听器完成首次加载
        Difficulty initial = Difficulty.fromExtra(getIntent().getStringExtra(MainActivity.EXTRA_DIFFICULTY));
        group.check(buttonIdOf(initial));

        findViewById(R.id.scoreboard_back).setOnClickListener(view -> finish());
    }

    private void showBoard(Difficulty difficulty) {
        // getFilesDir() 是应用沙箱目录：data/data/edu.hitsz/files
        dao = RecordDaoProvider.open(this, difficulty.name());
        adapter.setRecords(dao.getAllRecords());
    }

    /** 删除流程：先改数据源（DAO，已落盘），再用最新数据刷新列表。 */
    private void deleteRecord(Record record) {
        dao.doDelete(record);
        adapter.setRecords(dao.getAllRecords());
    }

    private static Difficulty difficultyOf(int buttonId) {
        if (buttonId == R.id.board_medium) return Difficulty.MEDIUM;
        if (buttonId == R.id.board_hard) return Difficulty.HARD;
        return Difficulty.EASY;
    }

    private static int buttonIdOf(Difficulty difficulty) {
        if (difficulty == Difficulty.MEDIUM) return R.id.board_medium;
        if (difficulty == Difficulty.HARD) return R.id.board_hard;
        return R.id.board_easy;
    }
}
