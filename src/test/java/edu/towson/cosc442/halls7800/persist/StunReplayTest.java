package edu.towson.cosc442.halls7800.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.CommandCodec;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MessageLog;
import edu.towson.cosc442.halls7800.engine.MoveCommand;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Trap;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Replays a run in which the player is held by a snare (Issue #1, reproducing bug #2).
 *
 * <p>The player walks east along a corridor. With a snare on the second tile, the player is stunned
 * and the next move command is spent struggling instead of moving. A save must still replay to the
 * same game.
 *
 * <p>{@link ReplayRunner} always rebuilds a generated dungeon, so these tests replay the recorded
 * tokens through {@link CommandCodec#apply} on the same hand-built floor, which is exactly what
 * {@code ReplayRunner} does for each recorded action.
 */
class StunReplayTest {

    private static final Position SNARE = new Position(2, 1);
    private static final int MOVES = 6;

    @Test
    void replayWithoutAStunReproducesTheGame() {
        GameSession original = walkEast(newGame(false));

        GameSession restored = replay(original, false);

        assertEquals(GameStateSnapshot.of(original), GameStateSnapshot.of(restored));
    }

    /**
     * The snare stuns for 2 turns, but one of them elapses at the end of the turn the snare is
     * triggered, so exactly one later move is lost.
     */
    @Test
    void steppingOnTheSnareCostsTheNextMove() {
        GameSession game = newGame(true);

        game.submit(new MoveCommand(Direction.EAST));
        assertTrue(game.player().effects().has(EffectType.STUNNED));
        game.submit(new MoveCommand(Direction.EAST));
        assertEquals(SNARE, game.player().position(), "the stunned turn should not move the player");
        assertEquals(List.of("You are stunned and cannot act!", "You are no longer stunned."),
                game.messages().recent(2).stream().map(MessageLog.Entry::text).toList());
        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(new Position(3, 1), game.player().position());
        assertEquals(3, game.turn());
    }

    @Test
    void everyActionTakenWhileStunnedIsRecorded() {
        GameSession game = walkEast(newGame(true));

        assertEquals(MOVES, game.recording().size());
    }

    @Test
    void replayAfterASnareStunReproducesTheGame() {
        GameSession original = walkEast(newGame(true));

        GameSession restored = replay(original, true);

        assertEquals(GameStateSnapshot.of(original), GameStateSnapshot.of(restored));
    }

    private static GameSession newGame(boolean withSnare) {
        FixedFloorSource source = new FixedFloorSource()
                .add("Corridor",
                        "############",
                        "#@.........#",
                        "############");
        GameSession game = new GameSession(1L, source, "Tester");
        if (withSnare) {
            game.contents().addTrap(SNARE, new Trap(Trap.Type.SNARE, false));
        }
        return game;
    }

    private static GameSession walkEast(GameSession game) {
        for (int i = 0; i < MOVES; i++) {
            game.submit(new MoveCommand(Direction.EAST));
        }
        return game;
    }

    private static GameSession replay(GameSession original, boolean withSnare) {
        String saved = RunRecord.of(original).toText();
        GameSession restored = newGame(withSnare);
        for (String token : RunRecord.parse(saved).actions()) {
            CommandCodec.apply(restored, token);
        }
        return restored;
    }
}
