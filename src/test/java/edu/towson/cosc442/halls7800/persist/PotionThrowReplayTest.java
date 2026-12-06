package edu.towson.cosc442.halls7800.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.CommandCodec;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MoveCommand;
import edu.towson.cosc442.halls7800.engine.ThrowCommand;
import edu.towson.cosc442.halls7800.engine.WaitCommand;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Throwable Potions acceptance criterion 8 (Issue #8): a run that includes potion throws saves,
 * continues and replays to exactly the same game.
 *
 * <p>As in {@link StunReplayTest}, the recorded tokens are replayed with {@link CommandCodec#apply}
 * on the same hand-built floor, which is what {@link ReplayRunner} does for each recorded action.
 */
class PotionThrowReplayTest {

    private static final List<Potion.Kind> KINDS = List.of(Potion.Kind.POISON, Potion.Kind.CONFUSION,
            Potion.Kind.HEALING, Potion.Kind.LIQUID_FIRE);

    @Test
    void aRunWithPotionThrowsReplaysToTheSameGame() {
        GameSession original = play(newGame());

        GameSession restored = newGame();
        for (String token : RunRecord.parse(RunRecord.of(original).toText()).actions()) {
            CommandCodec.apply(restored, token);
        }

        assertTrue(original.recording().stream().filter(t -> t.startsWith("T:")).count() >= 3);
        assertEquals(GameStateSnapshot.of(original), GameStateSnapshot.of(restored));
    }

    @Test
    void playingTheSameThrowsTwiceGivesTheSameGame() {
        assertEquals(GameStateSnapshot.of(play(newGame())), GameStateSnapshot.of(play(newGame())));
    }

    /** Throws poison, confusion, a wasted healing potion and liquid fire, moving and waiting between throws. */
    private static GameSession play(GameSession game) {
        for (Potion.Kind kind : KINDS) {
            int slot = slotOf(game, kind);
            game.submit(new ThrowCommand(slot));
            game.submit(new WaitCommand());
            game.submit(new MoveCommand(Direction.EAST));
        }
        return game;
    }

    private static int slotOf(GameSession game, Potion.Kind kind) {
        for (int i = 0; i < game.player().inventory().size(); i++) {
            if (game.player().inventory().get(i) instanceof Potion p && p.kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind + " potion");
    }

    private static GameSession newGame() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Hall",
                        "##############",
                        "#@...........#",
                        "#............#",
                        "##############");
        GameSession game = new GameSession(7800L, source, "Tester");
        // Both the original and the replayed game start with these potions. Adding items is not a
        // recorded command, so it must happen before play starts.
        for (Potion.Kind kind : KINDS) {
            game.player().inventory().add(new Potion(kind, 1));
        }
        game.addMonster(new Monster(MonsterType.GIANT_RAT, new Position(6, 1), true));
        game.addMonster(new Monster(MonsterType.OFF_BY_ONE_GOBLIN, new Position(9, 2), true));
        game.refreshVisibility();
        return game;
    }
}
