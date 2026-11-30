package edu.hitsz.record;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FileRecordDaoTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test public void recordsAreSortedByScoreDescendingAndTiesKeepInsertionOrder() throws IOException {
        FileRecordDao dao = new FileRecordDao(folder.getRoot(), "EASY");
        dao.doAdd(new Record("甲", 100, "11-30 10:00"));
        dao.doAdd(new Record("乙", 300, "11-30 10:01"));
        dao.doAdd(new Record("丙", 100, "11-30 10:02"));

        List<Record> all = dao.getAllRecords();
        assertEquals("乙", all.get(0).getUserName());
        assertEquals("甲", all.get(1).getUserName());
        assertEquals("丙", all.get(2).getUserName());
    }

    @Test public void recordsSurviveReopeningTheDao() throws IOException {
        new FileRecordDao(folder.getRoot(), "HARD").doAdd(new Record("张三", 250, "11-30 12:00"));

        List<Record> reopened = new FileRecordDao(folder.getRoot(), "HARD").getAllRecords();
        assertEquals(1, reopened.size());
        assertEquals("张三", reopened.get(0).getUserName());
        assertEquals(250, reopened.get(0).getScore());
        assertEquals("11-30 12:00", reopened.get(0).getTime());
    }

    @Test public void eachDifficultyHasItsOwnBoard() throws IOException {
        new FileRecordDao(folder.getRoot(), "EASY").doAdd(new Record("a", 1, "t"));
        assertTrue(new FileRecordDao(folder.getRoot(), "HARD").getAllRecords().isEmpty());
    }

    @Test public void deleteRemovesOnlyTheChosenRecordAndPersists() throws IOException {
        FileRecordDao dao = new FileRecordDao(folder.getRoot(), "EASY");
        dao.doAdd(new Record("同名", 100, "t1"));
        dao.doAdd(new Record("同名", 100, "t1"));
        dao.doAdd(new Record("别人", 50, "t2"));

        dao.doDelete(dao.getAllRecords().get(0));

        assertEquals(2, dao.getAllRecords().size());
        assertEquals(2, new FileRecordDao(folder.getRoot(), "EASY").getAllRecords().size());
    }

    @Test public void namesWithCommasSurviveTheRoundTrip() throws IOException {
        new FileRecordDao(folder.getRoot(), "EASY").doAdd(new Record("a,b,c", 70, "11-30 09:00"));

        Record loaded = new FileRecordDao(folder.getRoot(), "EASY").getAllRecords().get(0);
        assertEquals("a,b,c", loaded.getUserName());
        assertEquals(70, loaded.getScore());
    }

    @Test public void corruptedLinesAreSkippedInsteadOfCrashing() throws IOException {
        File file = new File(folder.getRoot(), "record_EASY.txt");
        Files.write(file.toPath(), "好行,10,t\n只有一段\n坏分数,abc,t\n另一行,20,t\n"
                .getBytes(StandardCharsets.UTF_8));

        List<Record> all = new FileRecordDao(folder.getRoot(), "EASY").getAllRecords();
        assertEquals(2, all.size());
        assertEquals("另一行", all.get(0).getUserName());
    }
}
