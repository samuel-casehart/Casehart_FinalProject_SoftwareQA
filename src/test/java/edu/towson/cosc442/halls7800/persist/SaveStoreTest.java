package edu.towson.cosc442.halls7800.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.Difficulty;
import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.progression.Achievement;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Characterization tests for {@link SaveStore} (Issue #7). Every test works in a JUnit temporary
 * directory, never in the player's real {@code ~/.halls7800}.
 */
class SaveStoreTest {

    private static final RunRecord RUN = new RunRecord(7800L, Difficulty.GRADUATE, "Tester",
            List.of("M:N", "W", "T:5"));

    @TempDir
    Path dir;

    private SaveStore store() {
        return new SaveStore(dir.resolve("halls"));
    }

    private Path file(String name) {
        return dir.resolve("halls").resolve(name);
    }

    // ---- the saved run ----

    @Test
    void aNewDirectoryHasNoSavedRun() {
        SaveStore store = store();

        assertFalse(store.hasSavedRun());
        assertEquals(Optional.empty(), store.loadRun());
    }

    @Test
    void aSavedRunLoadsBackUnchanged() {
        SaveStore store = store();

        store.saveRun(RUN);

        assertTrue(store.hasSavedRun());
        assertEquals(Optional.of(RUN), store.loadRun());
    }

    @Test
    void savingCreatesTheDirectoryAndLeavesNoTemporaryFile() throws IOException {
        SaveStore store = store();

        store.saveRun(RUN);

        assertEquals(RUN.toText(), Files.readString(file(SaveStore.CURRENT_RUN), StandardCharsets.UTF_8));
        assertFalse(Files.exists(file(SaveStore.CURRENT_RUN + ".tmp")));
    }

    @Test
    void savingAgainReplacesTheEarlierRun() {
        SaveStore store = store();
        RunRecord later = new RunRecord(61L, Difficulty.FRESHMAN, "Other", List.of("W"));

        store.saveRun(RUN);
        store.saveRun(later);

        assertEquals(Optional.of(later), store.loadRun());
    }

    @Test
    void deletingTheRunRemovesIt() {
        SaveStore store = store();
        store.saveRun(RUN);

        store.deleteRun();

        assertFalse(store.hasSavedRun());
        assertFalse(Files.exists(file(SaveStore.CURRENT_RUN)));
    }

    @Test
    void deletingWhenNothingIsSavedDoesNothing() {
        SaveStore store = store();

        store.deleteRun();

        assertFalse(store.hasSavedRun());
    }

    @Test
    void aCorruptSaveIsReportedAsInvalid() throws IOException {
        SaveStore store = store();
        Files.createDirectories(dir.resolve("halls"));
        Files.writeString(file(SaveStore.CURRENT_RUN), "not a save");

        assertThrows(IllegalArgumentException.class, store::loadRun);
    }

    @Test
    void aDirectoryWhereTheSaveShouldBeIsNotASavedRun() throws IOException {
        SaveStore store = store();
        Files.createDirectories(file(SaveStore.CURRENT_RUN));

        assertFalse(store.hasSavedRun());
        assertEquals(Optional.empty(), store.loadRun());
    }

    @Test
    void aWriteThatFailsIsReportedWithTheFileName() throws IOException {
        Path blocker = dir.resolve("blocker");
        Files.writeString(blocker, "a file, not a directory");
        SaveStore store = new SaveStore(blocker);

        UncheckedIOException e = assertThrows(UncheckedIOException.class, () -> store.saveRun(RUN));

        assertEquals("Could not write " + SaveStore.CURRENT_RUN, e.getMessage());
    }

    // ---- the last finished run ----

    @Test
    void theLastRunIsKeptApartFromTheSavedRun() {
        SaveStore store = store();
        RunRecord finished = new RunRecord(61L, Difficulty.FRESHMAN, "Done", List.of("W", "W"));

        store.saveRun(RUN);
        store.saveLastRun(finished);

        assertEquals(Optional.of(RUN), store.loadRun());
        assertEquals(Optional.of(finished), store.loadLastRun());
    }

    @Test
    void thereIsNoLastRunAtFirst() {
        assertEquals(Optional.empty(), store().loadLastRun());
    }

    // ---- high scores and lifetime statistics ----

    @Test
    void scoresStartEmpty() {
        assertEquals(List.of(), store().loadScores().entries());
    }

    @Test
    void savedScoresLoadBackInOrder() {
        SaveStore store = store();
        HighScoreTable table = new HighScoreTable();
        table.add(new HighScoreTable.Entry(300, "Low", 2, GamePhase.DEAD, Difficulty.FRESHMAN, 120, 1L,
                "2026-12-01"));
        table.add(new HighScoreTable.Entry(900, "High", 10, GamePhase.VICTORY, Difficulty.GRADUATE, 4000, 2L,
                "2026-12-02"));

        store.saveScores(table);

        assertEquals(table.entries(), store.loadScores().entries());
    }

    @Test
    void lifetimeStatisticsStartAtZero() {
        LifetimeStats stats = store().loadLifetimeStats();

        assertEquals(0, stats.runs());
        assertEquals(new LifetimeStats().toText(), stats.toText());
    }

    @Test
    void savedLifetimeStatisticsLoadBack() {
        SaveStore store = store();
        LifetimeStats stats = LifetimeStats.parse("runs=5\nwins=1\ndeaths=4\ndeepestDepth=7\n");

        store.saveLifetimeStats(stats);
        LifetimeStats loaded = store.loadLifetimeStats();

        assertEquals(5, loaded.runs());
        assertEquals(1, loaded.wins());
        assertEquals(4, loaded.deaths());
        assertEquals(7, loaded.deepestDepth());
    }

    // ---- achievements ----

    @Test
    void noAchievementsAtFirst() {
        assertEquals(Set.of(), store().loadAchievements());
    }

    @Test
    void recordingAchievementsReturnsTheNewOnesAndSavesThem() {
        SaveStore store = store();

        Set<Achievement> fresh = store.recordAchievements(EnumSet.of(Achievement.HELLO_WORLD, Achievement.UNTANGLED));

        assertEquals(EnumSet.of(Achievement.HELLO_WORLD, Achievement.UNTANGLED), fresh);
        assertEquals(EnumSet.of(Achievement.HELLO_WORLD, Achievement.UNTANGLED), store.loadAchievements());
    }

    @Test
    void achievementsAlreadyEarnedAreNotNewAgain() {
        SaveStore store = store();
        store.recordAchievements(EnumSet.of(Achievement.HELLO_WORLD));

        Set<Achievement> fresh = store.recordAchievements(EnumSet.of(Achievement.HELLO_WORLD, Achievement.ORIENTATION));

        assertEquals(EnumSet.of(Achievement.ORIENTATION), fresh);
        assertEquals(EnumSet.of(Achievement.HELLO_WORLD, Achievement.ORIENTATION), store.loadAchievements());
    }

    @Test
    void recordingNothingNewWritesNoFile() {
        SaveStore store = store();

        Set<Achievement> fresh = store.recordAchievements(EnumSet.noneOf(Achievement.class));

        assertEquals(Set.of(), fresh);
        assertFalse(Files.exists(file(SaveStore.ACHIEVEMENTS)));
    }

    @Test
    void savedAchievementsAreOnePerLine() throws IOException {
        SaveStore store = store();

        store.recordAchievements(EnumSet.of(Achievement.HELLO_WORLD, Achievement.ORIENTATION));

        assertEquals("ORIENTATION\nHELLO_WORLD\n", Files.readString(file(SaveStore.ACHIEVEMENTS)));
    }

    @Test
    void unknownAndBlankAchievementLinesAreIgnored() throws IOException {
        SaveStore store = store();
        Files.createDirectories(dir.resolve("halls"));
        Files.writeString(file(SaveStore.ACHIEVEMENTS), "HELLO_WORLD\n\nFROM_A_NEWER_VERSION\n  UNTANGLED  \r\n");

        assertEquals(EnumSet.of(Achievement.HELLO_WORLD, Achievement.UNTANGLED), store.loadAchievements());
    }

    // ---- where the files live ----

    @Test
    void theHomePropertyChoosesTheDirectory() {
        String old = System.getProperty("halls7800.home");
        try {
            System.setProperty("halls7800.home", dir.toString());

            assertEquals(dir, SaveStore.standard().directory());
        } finally {
            restore(old);
        }
    }

    @Test
    void withoutTheHomePropertyTheDirectoryIsInTheUsersHome() {
        String old = System.getProperty("halls7800.home");
        try {
            System.setProperty("halls7800.home", "  ");

            assertEquals(Path.of(System.getProperty("user.home"), ".halls7800"), SaveStore.standard().directory());

            System.clearProperty("halls7800.home");

            assertEquals(Path.of(System.getProperty("user.home"), ".halls7800"), SaveStore.standard().directory());
        } finally {
            restore(old);
        }
    }

    private static void restore(String old) {
        if (old == null) {
            System.clearProperty("halls7800.home");
        } else {
            System.setProperty("halls7800.home", old);
        }
    }
}
