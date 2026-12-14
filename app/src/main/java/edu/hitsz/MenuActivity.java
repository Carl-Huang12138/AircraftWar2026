package edu.hitsz;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioGroup;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.switchmaterial.SwitchMaterial;
import edu.hitsz.application.Difficulty;

/** 菜单只负责收集选择，玩法与音频由游戏页面管理。 */
public class MenuActivity extends AppCompatActivity {
    private static final String DEFAULT_HOST = "10.0.2.2";
    private OnlineClient query;
    private AlertDialog pending;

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
        findViewById(R.id.online).setOnClickListener(v ->
                openOnline(selectedDifficulty(group), sound.isChecked()));
        findViewById(R.id.start_game).setOnClickListener(view ->
                startActivity(gameIntent(selectedDifficulty(group), sound.isChecked())));
        findViewById(R.id.view_scoreboard).setOnClickListener(view ->
            startActivity(new Intent(this, ScoreboardActivity.class)
                    .putExtra(MainActivity.EXTRA_DIFFICULTY, selectedDifficulty(group).name())));
    }

    private Intent gameIntent(Difficulty mode, boolean sound) {
        return new Intent(this, MainActivity.class)
                .putExtra(MainActivity.EXTRA_DIFFICULTY, mode.name())
                .putExtra(MainActivity.EXTRA_SOUND_ENABLED, sound);
    }

    private void openOnline(Difficulty mode, boolean sound) {
        View form = getLayoutInflater().inflate(R.layout.online_setup, null);
        EditText name = form.findViewById(R.id.player_name);
        EditText host = form.findViewById(R.id.server_host);
        name.setText(getPreferences(MODE_PRIVATE).getString("name", ""));
        host.setText(getPreferences(MODE_PRIVATE).getString("host", DEFAULT_HOST));
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.online_title, mode.getLabel()))
                .setView(form)
                .setPositiveButton(R.string.match, (dialog, which) -> {
                    String player = name.getText().toString().trim().replaceAll("\\p{Cntrl}", "");
                    getPreferences(MODE_PRIVATE).edit().putString("name", player).apply();
                    startActivity(gameIntent(mode, sound)
                            .putExtra(MainActivity.EXTRA_HOST, address(host))
                            .putExtra(MainActivity.EXTRA_NAME, player.isEmpty() ? getString(R.string.anonymous_player) : player));
                })
                .setNeutralButton(R.string.ranking, (dialog, which) -> loadRanks(address(host), mode))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private String address(EditText field) {
        String host = field.getText().toString().trim();
        if (host.isEmpty()) host = DEFAULT_HOST;
        getPreferences(MODE_PRIVATE).edit().putString("host", host).apply();
        return host;
    }

    private void loadRanks(String host, Difficulty mode) {
        pending = new AlertDialog.Builder(this).setMessage(R.string.connecting)
                .setOnCancelListener(d -> query.close()).show();
        query = new OnlineClient(host, "RANK " + mode.name(), line -> {
            query.close();
            pending.dismiss();
            String rows = line.startsWith("RANKS ") ? line.substring(6).replace('\t', '\n')
                    : getString(R.string.lost);
            new AlertDialog.Builder(this).setTitle(getString(R.string.rank_title, mode.getLabel()))
                    .setMessage(rows.isEmpty() ? getString(R.string.scoreboard_empty) : rows)
                    .setPositiveButton(android.R.string.ok, null).show();
        });
    }

    @Override protected void onDestroy() {
        if (query != null) query.close();
        if (pending != null) pending.dismiss();
        super.onDestroy();
    }

    /** 把单选框当前选中的项换算成 Difficulty（开始游戏和查看排行榜共用）。 */
    private static Difficulty selectedDifficulty(RadioGroup group) {
        if (group.getCheckedRadioButtonId() == R.id.difficulty_medium) return Difficulty.MEDIUM;
        if (group.getCheckedRadioButtonId() == R.id.difficulty_hard) return Difficulty.HARD;
        return Difficulty.EASY;
    }
}
