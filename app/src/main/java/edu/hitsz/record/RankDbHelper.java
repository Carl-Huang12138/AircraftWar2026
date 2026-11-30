package edu.hitsz.record;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * 排行榜 SQLite 数据库帮助类：负责建表与版本升级。
 * 数据库文件位于应用沙箱：data/data/edu.hitsz/databases/rank.db
 */
public class RankDbHelper extends SQLiteOpenHelper {
    public static final String DB_NAME = "rank.db";
    public static final int DB_VERSION = 1;

    public static final String TABLE_RANK = "rank";
    public static final String COL_ID = "_id";
    public static final String COL_DIFFICULTY = "difficulty";
    public static final String COL_NAME = "name";
    public static final String COL_SCORE = "score";
    public static final String COL_TIME = "time";

    private static volatile RankDbHelper instance;

    /** 全局单例：多个页面/难度共用一个 OpenHelper，避免并发打开多个连接导致锁库。 */
    public static RankDbHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (RankDbHelper.class) {
                if (instance == null) {
                    instance = new RankDbHelper(context.getApplicationContext(), DB_NAME);
                }
            }
        }
        return instance;
    }

    /** 允许传入自定义库名（传 null 为内存库），供自动化测试隔离使用。 */
    public RankDbHelper(Context context, String dbName) {
        super(context, dbName, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String sql = "CREATE TABLE " + TABLE_RANK + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_DIFFICULTY + " TEXT NOT NULL, "
                + COL_NAME + " TEXT NOT NULL, "
                + COL_SCORE + " INTEGER NOT NULL, "
                + COL_TIME + " TEXT NOT NULL)";
        db.execSQL(sql);
        db.execSQL("CREATE INDEX idx_rank_diff_score ON " + TABLE_RANK
                + "(" + COL_DIFFICULTY + ", " + COL_SCORE + " DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_RANK);
        onCreate(db);
    }
}
