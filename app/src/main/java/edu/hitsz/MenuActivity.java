package edu.hitsz;

import android.content.Intent;
import android.os.Bundle;
import android.widget.RadioGroup;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.switchmaterial.SwitchMaterial;
import edu.hitsz.application.Difficulty;

/** 菜单只负责收集选择，玩法与音频由游戏页面管理。 */
public class MenuActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.menu_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        RadioGroup group = findViewById(R.id.difficulty_group);
        SwitchMaterial sound = findViewById(R.id.sound_enabled);
        findViewById(R.id.start_game).setOnClickListener(view ->
            startActivity(new Intent(this, MainActivity.class)
                    .putExtra(MainActivity.EXTRA_DIFFICULTY, selectedDifficulty(group).name())
                    .putExtra(MainActivity.EXTRA_SOUND_ENABLED, sound.isChecked())));
        findViewById(R.id.view_scoreboard).setOnClickListener(view ->
            startActivity(new Intent(this, ScoreboardActivity.class)
                    .putExtra(MainActivity.EXTRA_DIFFICULTY, selectedDifficulty(group).name())));
    }

    /** 把单选框当前选中的项换算成 Difficulty（开始游戏和查看排行榜共用）。 */
    private static Difficulty selectedDifficulty(RadioGroup group) {
        if (group.getCheckedRadioButtonId() == R.id.difficulty_medium) return Difficulty.MEDIUM;
        if (group.getCheckedRadioButtonId() == R.id.difficulty_hard) return Difficulty.HARD;
        return Difficulty.EASY;
    }
}
