package edu.hitsz.record;

import java.util.List;

/**
 * 排行榜数据访问接口（DAO）。
 * Activity / Adapter 只依赖这个接口，不关心数据存在文件还是 SQLite 里。
 */
public interface RecordDao {
    /** 返回该难度下的全部成绩，已按分数从高到低排好序。 */
    List<Record> getAllRecords();

    /** 新增一条成绩并立即持久化。 */
    void doAdd(Record record);

    /** 删除一条成绩并立即持久化。 */
    void doDelete(Record record);
}
