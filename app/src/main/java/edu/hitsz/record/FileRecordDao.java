package edu.hitsz.record;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 文件存储版 DAO：每个难度一个文本文件，每行 “姓名,分数,时间”。
 * 目录由调用方传入（Android 里传 context.getFilesDir()），这里不硬编码任何路径。
 */
public class FileRecordDao implements RecordDao {
    private final File file;
    private final List<Record> records = new ArrayList<>();

    public FileRecordDao(File dir, String difficulty) {
        this.file = new File(dir, "record_" + difficulty + ".txt");
        load();
    }

    private void load() {
        if (!file.exists()) return;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                Record record = parse(line);
                if (record != null) records.add(record);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * 从行尾往前找两个逗号：最后一段是时间，倒数第二段是分数，其余都算姓名。
     * 这样玩家姓名里即使带逗号也不会把整行解析坏；坏行直接跳过而不是让程序崩溃。
     */
    static Record parse(String line) {
        int timeSep = line.lastIndexOf(',');
        if (timeSep < 0) return null;
        int scoreSep = line.lastIndexOf(',', timeSep - 1);
        if (scoreSep < 0) return null;
        try {
            int score = Integer.parseInt(line.substring(scoreSep + 1, timeSep));
            return new Record(line.substring(0, scoreSep), score, line.substring(timeSep + 1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 整个文件覆盖重写——正是实验课件里“文件存储的局限”：改一条也要写全部。 */
    private void save() {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            for (Record record : records) {
                String name = record.getUserName().replace('\r', ' ').replace('\n', ' ');
                writer.write(name + "," + record.getScore() + "," + record.getTime());
                writer.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public List<Record> getAllRecords() {
        // 返回副本：调用方（Adapter）拿到的列表怎么改都不会破坏内部数据。
        // Collections.sort 是稳定排序，同分时先打出的成绩排在前面。
        List<Record> sorted = new ArrayList<>(records);
        Collections.sort(sorted);
        return sorted;
    }

    @Override
    public void doAdd(Record record) {
        records.add(record);
        save();
    }

    @Override
    public void doDelete(Record record) {
        if (records.remove(record)) save();
    }
}
