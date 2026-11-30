package edu.hitsz.record;

import android.content.Context;

/**
 * 全 App 获取 RecordDao 的唯一入口。
 * 游戏结束页（存成绩）和排行榜页（读成绩）都从这里拿 DAO，
 * 所以“成绩存在哪里 / 用哪种实现”只需要在这一处决定。
 */
public final class RecordDaoProvider {
    /** 创建 DAO 的策略，单独抽成接口是为了让测试可以换成临时目录，避免污染真实榜单。 */
    public interface Factory {
        RecordDao create(Context context, String difficulty);
    }

    private static final Factory DEFAULT =
            (context, difficulty) -> new SqliteRecordDao(context, difficulty);
    private static Factory factory = DEFAULT;

    private RecordDaoProvider() { }

    public static RecordDao open(Context context, String difficulty) {
        return factory.create(context.getApplicationContext(), difficulty);
    }

    /** 仅供测试使用；传 null 恢复默认实现。 */
    public static void setFactoryForTesting(Factory testFactory) {
        factory = testFactory != null ? testFactory : DEFAULT;
    }
}
