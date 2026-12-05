package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Trap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Trapdoors and guardians (Issue #4, bug 5 in {@code BUGS.md}).
 *
 * <p>{@code HOW_TO_PLAY.md}: "While [a guardian] lives, the stairs below it are sealed." A trapdoor
 * must not be a way around that seal. The player starts on a three-floor tower and steps east onto a
 * hidden trapdoor. A trapdoor always deals 3 damage.
 */
class TrapsTest {

    private static final Position TRAPDOOR = new Position(2, 1);
    private static final Position FAR_CORNER = new Position(10, 3);

    private GameSession game;
    private int startHp;

    @BeforeEach
    void setUp() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Guardian floor",
                        "############",
                        "#@.........#",
                        "#..........#",
                        "#.........>#",
                        "############")
                .add("Below",
                        "#####",
                        "#<..#",
                        "#..>#",
                        "#####")
                .add("Bottom",
                        "#####",
                        "#<..#",
                        "#####");
        game = new GameSession(1L, source, "Tester");
        game.contents().addTrap(TRAPDOOR, new Trap(Trap.Type.TRAPDOOR, false));
        startHp = game.player().hp();
    }

    @Test
    void trapdoorDropsThePlayerToTheNextFloor() {
        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
        assertEquals(startHp - 3, game.player().hp());
        assertTrue(game.messages().all().stream().anyMatch(e -> e.text().equals(
                "The floor gives way beneath you! You fall, taking 3 damage.")));
    }

    @Test
    void aTrapdoorThatKillsThePlayerEndsTheRunInsteadOfDropping() {
        game.player().takeDamage(startHp - 3);

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(GamePhase.DEAD, game.phase());
        assertEquals(0, game.depth());
        assertEquals("killed by a trapdoor", game.stats().causeOfDeath());
    }

    @Test
    void trapdoorIsSealedWhileAGuardianLives() {
        game.addMonster(new Monster(MonsterType.SPAGHETTI_HYDRA, FAR_CORNER, true));

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(0, game.depth(), "the trapdoor let the player skip the guardian");
        assertEquals(TRAPDOOR, game.player().position());
        assertEquals(startHp - 3, game.player().hp());
        assertEquals("A trapdoor creaks open beneath you, but a shimmering seal holds it shut. "
                + "You take 3 damage.", game.messages().lastText());
    }

    @Test
    void trapdoorOpensOnceTheGuardianIsDefeated() {
        Monster guardian = new Monster(MonsterType.SPAGHETTI_HYDRA, FAR_CORNER, true);
        game.addMonster(guardian);
        guardian.takeDamage(guardian.hp());
        assertFalse(guardian.isAlive());

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
    }

    @Test
    void anOrdinaryMonsterDoesNotSealTheTrapdoor() {
        game.addMonster(new Monster(MonsterType.GIANT_RAT, FAR_CORNER, true));

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
    }

    @Test
    void trapdoorAboveTheDeepestFloorIsJammed() {
        game.submit(new MoveCommand(Direction.EAST));
        game.contents().addTrap(new Position(2, 1), new Trap(Trap.Type.TRAPDOOR, false));
        int hpOnFloorOne = game.player().hp();

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
        assertEquals(hpOnFloorOne - 3, game.player().hp());
        assertEquals("A trapdoor creaks open beneath you, but it is jammed. You take 3 damage.",
                game.messages().lastText());
    }
}
