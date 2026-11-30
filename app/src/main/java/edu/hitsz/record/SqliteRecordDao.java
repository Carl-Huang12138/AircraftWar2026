package edu.hitsz.record;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * SQLite 数据库版 DAO 实现。
 * 对外实现同一套 RecordDao 接口，Activity 和 Adapter 完全感知不到底层从文件换成了数据库。
 */
public class SqliteRecordDao implements RecordDao {
    private final RankDbHelper dbHelper;
    private final String difficulty;

    public SqliteRecordDao(Context context, String difficulty) {
        this(RankDbHelper.getInstance(context), difficulty);
    }

    public SqliteRecordDao(RankDbHelper dbHelper, String difficulty) {
        this.dbHelper = dbHelper;
        this.difficulty = difficulty;
    }

    @Override
    public List<Record> getAllRecords() {
        List<Record> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String[] columns = {
                RankDbHelper.COL_ID,
                RankDbHelper.COL_NAME,
                RankDbHelper.COL_SCORE,
                RankDbHelper.COL_TIME
        };
        // 按分数降序，同分按入库先后（_id 升序）排列
        try (Cursor cursor = db.query(
                RankDbHelper.TABLE_RANK,
                columns,
                RankDbHelper.COL_DIFFICULTY + " = ?",
                new String[]{difficulty},
                null,
                null,
                RankDbHelper.COL_SCORE + " DESC, " + RankDbHelper.COL_ID + " ASC")) {
            int idIdx = cursor.getColumnIndexOrThrow(RankDbHelper.COL_ID);
            int nameIdx = cursor.getColumnIndexOrThrow(RankDbHelper.COL_NAME);
            int scoreIdx = cursor.getColumnIndexOrThrow(RankDbHelper.COL_SCORE);
            int timeIdx = cursor.getColumnIndexOrThrow(RankDbHelper.COL_TIME);
            while (cursor.moveToNext()) {
                result.add(new Record(
                        cursor.getLong(idIdx),
                        cursor.getString(nameIdx),
                        cursor.getInt(scoreIdx),
                        cursor.getString(timeIdx)
                ));
            }
        }
        return result;
    }

    @Override
    public void doAdd(Record record) {
        if (record == null) return;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(RankDbHelper.COL_DIFFICULTY, difficulty);
        values.put(RankDbHelper.COL_NAME, record.getUserName());
        values.put(RankDbHelper.COL_SCORE, record.getScore());
        values.put(RankDbHelper.COL_TIME, record.getTime());
        db.insert(RankDbHelper.TABLE_RANK, null, values);
    }

    @Override
    public void doDelete(Record record) {
        if (record == null) return;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        if (record.getId() >= 0) {
            // 有主键时按 _id 精确删除，同名同分同时间的记录也只删被点中的那一条
            db.delete(RankDbHelper.TABLE_RANK,
                    RankDbHelper.COL_ID + " = ?",
                    new String[]{String.valueOf(record.getId())});
            return;
        }
        // 兜底：若传入的是未带 _id 的内存对象，仅查出第一条匹配行的 _id 并删除
        String[] args = {
                difficulty,
                record.getUserName(),
                String.valueOf(record.getScore()),
                record.getTime()
        };
        try (Cursor cursor = db.query(
                RankDbHelper.TABLE_RANK,
                new String[]{RankDbHelper.COL_ID},
                RankDbHelper.COL_DIFFICULTY + " = ? AND "
                        + RankDbHelper.COL_NAME + " = ? AND "
                        + RankDbHelper.COL_SCORE + " = ? AND "
                        + RankDbHelper.COL_TIME + " = ?",
                args,
                null,
                null,
                RankDbHelper.COL_ID + " ASC",
                "1")) {
            if (cursor.moveToFirst()) {
                long id = cursor.getLong(0);
                db.delete(RankDbHelper.TABLE_RANK,
                        RankDbHelper.COL_ID + " = ?",
                        new String[]{String.valueOf(id)});
            }
        }
    }
}
