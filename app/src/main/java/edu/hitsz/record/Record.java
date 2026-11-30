package edu.hitsz.record;

/**
 * 排行榜中的一条成绩（值对象）。
 * 字段全部 final：成绩一旦产生就不应被修改，排行榜只做“增 / 查 / 删”。
 */
public class Record implements Comparable<Record> {
    /** 数据库主键 _id；未入库或文件存储时为 -1。 */
    private final long id;
    private final String userName;
    private final int score;
    private final String time;

    public Record(String userName, int score, String time) {
        this(-1L, userName, score, time);
    }

    public Record(long id, String userName, int score, String time) {
        this.id = id;
        this.userName = userName;
        this.score = score;
        this.time = time;
    }

    public long getId() { return id; }
    public String getUserName() { return userName; }
    public int getScore() { return score; }
    public String getTime() { return time; }

    /** 按分数降序：分数高的排在前面。 */
    @Override
    public int compareTo(Record other) {
        return Integer.compare(other.score, this.score);
    }
}
