package edu.hitsz;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.List;

import edu.hitsz.record.Record;

/**
 * 排行榜的适配器：只负责“把 Record 列表变成一行行 View”，不碰数据库或文件。
 * 数据变了就调用 setRecords()，它会通知 ListView 重新绘制。
 */
public class RankAdapter extends BaseAdapter {
    /** 行内“×”被点击时回调。Adapter 自己不删数据，只把“哪条被点了”上报给外部。 */
    public interface OnDeleteListener {
        void onDelete(Record record);
    }

    private final LayoutInflater inflater;
    private final int textColor;
    private final int accentColor;
    private final int highlightColor;
    private List<Record> records;
    private OnDeleteListener deleteListener;

    public RankAdapter(Context context, List<Record> records) {
        this.inflater = LayoutInflater.from(context);
        this.records = records;
        this.textColor = ContextCompat.getColor(context, R.color.game_text);
        this.accentColor = ContextCompat.getColor(context, R.color.game_accent);
        this.highlightColor = ContextCompat.getColor(context, R.color.rank_highlight);
    }

    /** 换一批数据并通知列表刷新。 */
    public void setRecords(List<Record> records) {
        this.records = records;
        notifyDataSetChanged();
    }

    public void setOnDeleteListener(OnDeleteListener listener) {
        this.deleteListener = listener;
    }

    @Override public int getCount() { return records.size(); }
    @Override public Record getItem(int position) { return records.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            // 首次创建：inflate 一次单行布局，并把找到的控件缓存进 holder
            convertView = inflater.inflate(R.layout.item_rank, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            // 复用：滚出屏幕的旧行被拿来显示新数据，直接取缓存，省掉 findViewById
            holder = (ViewHolder) convertView.getTag();
        }

        Record record = getItem(position);
        holder.rank.setText(String.valueOf(position + 1));
        holder.name.setText(record.getUserName());
        holder.time.setText(record.getTime());
        holder.score.setText(String.valueOf(record.getScore()));
        // 点击监听必须在 getView 里“每次重新绑定”：行是被复用的，
        // 上一次绑定的监听还指着旧数据，不重设的话会删错记录。
        holder.delete.setOnClickListener(view -> {
            if (deleteListener != null) deleteListener.onDelete(record);
        });

        // 第一名高亮。注意必须同时写 else 分支：复用的旧行可能刚好是“上一次的第一名”，
        // 不把样式复位的话，滚动后别的名次也会变成高亮。
        boolean first = position == 0;
        convertView.setBackgroundColor(first ? highlightColor : Color.TRANSPARENT);
        int color = first ? accentColor : textColor;
        holder.rank.setTextColor(color);
        holder.name.setTextColor(color);
        holder.score.setTextColor(color);
        return convertView;
    }

    /** 缓存一行里的控件，避免每次 getView 都重复 findViewById。 */
    private static final class ViewHolder {
        final TextView rank;
        final TextView name;
        final TextView time;
        final TextView score;
        final View delete;

        ViewHolder(View row) {
            rank = row.findViewById(R.id.rank_no);
            name = row.findViewById(R.id.rank_name);
            time = row.findViewById(R.id.rank_time);
            score = row.findViewById(R.id.rank_score);
            delete = row.findViewById(R.id.rank_delete);
        }
    }
}
