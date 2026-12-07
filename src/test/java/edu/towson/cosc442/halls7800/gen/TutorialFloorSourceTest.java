package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.FloorContents;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Trap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tests for {@link TutorialFloorSource}, the one-floor Orientation. */
class TutorialFloorSourceTest {

    private final TutorialFloorSource source = new TutorialFloorSource();
    private final Floor floor = source.createFloor(0);
    private final FloorContents contents = source.populate(floor);

    @Test
    void orientationIsOneHandDrawnFloor() {
        assertEquals("Orientation Hall", floor.name());
        assertEquals(0, floor.depth());
        assertEquals(FixedLayouts.ORIENTATION.length, floor.height());
        assertEquals(0, source.deepestDepth());
        assertTrue(source.isTutorial());
        assertEquals("Welcome to Towson University Orientation! Walk into the sign to the northeast to begin.",
                source.welcomeMessage());
    }

    @ParameterizedTest
    @CsvSource({"1", "-1"})
    void thereIsNoSecondFloor(int depth) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> source.createFloor(depth));

        assertEquals("Orientation has only one floor", e.getMessage());
    }

    /** The nine signs stand where the table says, in order, each with its own text. */
    @Test
    void theSignsStandInOrder() {
        List<Npc> signs = contents.npcs();

        assertEquals(9, signs.size());
        for (int i = 0; i < signs.size(); i++) {
            assertEquals(Npc.Role.SIGN, signs.get(i).role());
            assertEquals(TutorialFloorSource.SIGNS[i][0], signs.get(i).position());
            assertEquals(TutorialFloorSource.SIGNS[i][1], signs.get(i).text());
        }
        assertTrue(signs.get(0).text().startsWith("ORIENTATION, ROOM 1"));
        assertTrue(signs.get(8).text().startsWith("You found a secret room!"));
    }

    @Test
    void theItemsLieReadyToBePickedUp() {
        List<String> items = new ArrayList<>();
        for (Map.Entry<Position, List<Item>> pile : contents.piles().entrySet()) {
            for (Item item : pile.getValue()) {
                items.add(pile.getKey() + " " + item.getClass().getSimpleName() + " x" + item.quantity());
            }
        }

        assertEquals(List.of("(14,4) Potion x1", "(16,3) ThrownWeapon x5", "(17,5) Weapon x1", "(18,4) Gold x25",
                "(15,6) Food x1", "(48,4) Scroll x1"), items);
    }

    /** One sleeping training dummy, and one spike trap left in plain sight. */
    @Test
    void theDummyAndTheTrapWait() {
        Monster dummy = contents.monsters().get(0);
        Trap trap = contents.traps().get(new Position(37, 4));

        assertEquals(1, contents.monsters().size());
        assertEquals(MonsterType.TRAINING_DUMMY, dummy.type());
        assertEquals(new Position(28, 4), dummy.position());
        assertTrue(dummy.isAsleep());
        assertEquals(1, contents.traps().size());
        assertEquals(Trap.Type.SPIKE, trap.type());
        assertFalse(trap.isHidden());
    }

    /** Signs are walls you walk into; everything else is placed on open floor. */
    @Test
    void everythingIsPlacedOnTheFloorAsDrawn() {
        for (Position p : contents.piles().keySet()) {
            assertTrue(floor.isPassable(p), p::toString);
        }
        assertTrue(floor.isPassable(contents.monsters().get(0).position()));
        assertTrue(floor.isPassable(new Position(37, 4)));
    }

    @Test
    void theTutorialIsTheSameEveryTime() {
        TutorialFloorSource again = new TutorialFloorSource();

        assertEquals(ProceduralFloorSourceTest.fingerprint(contents),
                ProceduralFloorSourceTest.fingerprint(again.populate(again.createFloor(0))));
        assertEquals(7800L, TutorialFloorSource.SEED);
    }
}
