package edu.towson.cosc442.halls7800.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.Difficulty;
import edu.towson.cosc442.halls7800.engine.GameEvent;
import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.gen.GameFactory;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Determinism regression suite (Issue #1).
 *
 * <p>The game promises that the same seed, difficulty and actions always produce the same game, and
 * Continue relies on it: a save is the seed plus the recorded actions, and loading it replays them.
 * These tests play long scripted runs ({@link ScriptedPlayer}) on several seeds and every
 * difficulty, then check that
 * <ul>
 *   <li>playing the same run twice gives identical games, and</li>
 *   <li>saving at regular checkpoints and replaying the save reproduces the full game state
 *       ({@link GameStateSnapshot}) exactly.</li>
 * </ul>
 * A final test checks that the scripted runs really exercise combat, traps, items, shopping,
 * perks and floor changes, so a pass means something.
 *
 * <p><b>Known limitation until #2 is fixed:</b> stunned turns are not recorded, so a save made after
 * the player has been stunned does not replay correctly. Checkpoint comparisons therefore stop at the
 * first stun. The stun case itself is covered by {@link StunReplayTest}. When #2 is fixed, set
 * {@link #STOP_COMPARING_AFTER_STUN} to {@code false}.
 */
class DeterminismTest {

    /** Remove (set to false) when #2 is fixed; see the class comment. */
    static final boolean STOP_COMPARING_AFTER_STUN = true;

    /**
     * Set by the PIT configuration in {@code pom.xml}. PIT reruns the tests for every mutant, and
     * the full suite made mutation testing take over 30 minutes, so PIT plays fewer, shorter runs.
     * The normal test run always uses the full suite.
     */
    static final boolean LIGHT = Boolean.getBoolean("halls7800.determinism.light");

    private static final long[] SEEDS = LIGHT
            ? new long[] {61L, 7800L}
            : new long[] {4L, 61L, 2024L, 7800L, 442L};
    private static final int ACTIONS = LIGHT ? 300 : 1200;
    private static final int CHECKPOINT_EVERY = 75;

    static Stream<Arguments> runs() {
        List<Arguments> runs = new ArrayList<>();
        for (long seed : SEEDS) {
            for (Difficulty difficulty : Difficulty.values()) {
                runs.add(Arguments.of(seed, difficulty));
            }
        }
        return runs.stream();
    }

    @ParameterizedTest(name = "seed {0}, {1}")
    @MethodSource("runs")
    void sameSeedAndActionsProduceIdenticalGames(long seed, Difficulty difficulty) {
        List<String> first = playAndSnapshot(seed, difficulty);
        List<String> second = playAndSnapshot(seed, difficulty);

        assertEquals(first.size(), second.size(), "number of checkpoints");
        for (int i = 0; i < first.size(); i++) {
            assertEquals(first.get(i), second.get(i), "checkpoint " + i + " differs");
        }
    }

    @ParameterizedTest(name = "seed {0}, {1}")
    @MethodSource("runs")
    void savedGameReplaysToIdenticalStateAtEveryCheckpoint(long seed, Difficulty difficulty) {
        GameSession game = GameFactory.newGame(seed, "Ada", difficulty);
        ScriptedPlayer bot = new ScriptedPlayer(seed);
        int compared = 0;
        boolean stunned = false;

        for (int action = 1; action <= ACTIONS && game.phase() == GamePhase.PLAYING; action++) {
            bot.act(game);
            stunned |= game.player().effects().has(EffectType.STUNNED);
            if (STOP_COMPARING_AFTER_STUN && stunned) {
                break;
            }
            if (action % CHECKPOINT_EVERY == 0) {
                assertReplaysIdentically(game, "seed " + seed + ", " + difficulty + ", action " + action);
                compared++;
            }
        }
        if (!stunned) {
            assertReplaysIdentically(game, "seed " + seed + ", " + difficulty + ", end of run");
            compared++;
        }
        assertTrue(compared >= 1, "no checkpoint was compared before the first stun");
    }

    @ParameterizedTest(name = "seed {0}, {1}")
    @MethodSource("runs")
    void savedTextParsesBackToTheSameRecord(long seed, Difficulty difficulty) {
        GameSession game = GameFactory.newGame(seed, "Ada Lovelace", difficulty);
        new ScriptedPlayer(seed).play(game, 300, () -> { });

        RunRecord record = RunRecord.of(game);

        assertEquals(record, RunRecord.parse(record.toText()));
        assertEquals(game.recording(), record.actions());
    }

    @Test
    void scriptedRunsExerciseVariedGameplay() {
        assumeFalse(LIGHT, "checks the full suite's runs; the light PIT runs are too short");
        Map<GameEvent.Type, Integer> events = new EnumMap<>(GameEvent.Type.class);
        int buys = 0;
        int perks = 0;
        int deepest = 0;
        for (long seed : SEEDS) {
            for (Difficulty difficulty : Difficulty.values()) {
                GameSession game = GameFactory.newGame(seed, "Ada", difficulty);
                game.events().subscribe(e -> events.merge(e.type(), 1, Integer::sum));
                new ScriptedPlayer(seed).play(game, ACTIONS, () -> { });
                buys += (int) game.recording().stream().filter(t -> t.startsWith("BUY:")).count();
                perks += (int) game.recording().stream().filter(t -> t.startsWith("PERK:")).count();
                deepest = Math.max(deepest, game.deepestReached());
            }
        }

        assertTrue(deepest >= 3, "runs should reach depth 3 or deeper, deepest was " + deepest);
        for (GameEvent.Type required : List.of(GameEvent.Type.FLOOR_CHANGED, GameEvent.Type.ATTACK_HIT,
                GameEvent.Type.PLAYER_HURT, GameEvent.Type.CREATURE_DIED, GameEvent.Type.TRAP_TRIGGERED,
                GameEvent.Type.ITEM_PICKED_UP, GameEvent.Type.GOLD_PICKED_UP, GameEvent.Type.POTION_DRUNK,
                GameEvent.Type.SCROLL_READ, GameEvent.Type.LEVEL_UP)) {
            assertTrue(events.getOrDefault(required, 0) > 0, "no " + required + " events in the scripted runs");
        }
        assertTrue(buys > 0, "no purchases in the scripted runs");
        assertTrue(perks > 0, "no perks chosen in the scripted runs");
    }

    private static List<String> playAndSnapshot(long seed, Difficulty difficulty) {
        GameSession game = GameFactory.newGame(seed, "Ada", difficulty);
        List<String> snapshots = new ArrayList<>();
        int[] action = {0};
        new ScriptedPlayer(seed).play(game, ACTIONS, () -> {
            if (++action[0] % CHECKPOINT_EVERY == 0) {
                snapshots.add(GameStateSnapshot.of(game));
            }
        });
        snapshots.add(GameStateSnapshot.of(game));
        return snapshots;
    }

    private static void assertReplaysIdentically(GameSession original, String where) {
        RunRecord saved = RunRecord.parse(RunRecord.of(original).toText());

        GameSession restored = ReplayRunner.replay(saved);

        assertEquals(GameStateSnapshot.of(original), GameStateSnapshot.of(restored),
                "replayed game differs from the original (" + where + ")");
    }
}
