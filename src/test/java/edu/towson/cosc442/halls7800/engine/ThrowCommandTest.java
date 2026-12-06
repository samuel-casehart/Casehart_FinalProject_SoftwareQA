package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.item.Wand;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Characterization tests for throwing missiles, written before Throwable Potions (#8) changes
 * {@link ThrowCommand}. Darts must keep working exactly like this (acceptance criterion 8).
 *
 * <p>The player stands at the west end of a long corridor. Throwing range is
 * {@value ThrownWeapon#RANGE} tiles.
 */
class ThrowCommandTest {

    private static final Position PLAYER = new Position(1, 1);

    private GameSession game;

    @BeforeEach
    void setUp() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Corridor",
                        "############",
                        "#@.........#",
                        "############");
        game = new GameSession(1L, source, "Tester");
    }

    @Test
    void aThrownDartLandsUnderItsTargetAndTakesOneFromTheStack() {
        int darts = give(new ThrownWeapon(ThrownWeapon.Kind.DART, 5));
        Monster rat = addMonster(MonsterType.GIANT_RAT, new Position(4, 1));

        CommandResult result = game.submit(new ThrowCommand(darts));

        assertTrue(result.performed());
        assertEquals(1, game.turn());
        assertEquals(4, game.player().inventory().get(darts).quantity());
        Item landed = game.itemsAt(new Position(4, 1)).get(0);
        assertInstanceOf(ThrownWeapon.class, landed);
        assertEquals(1, landed.quantity());
        assertEquals(Monster.State.HUNTING, rat.state());
    }

    @Test
    void aMonsterOutOfRangeCannotBeTargeted() {
        int darts = give(new ThrownWeapon(ThrownWeapon.Kind.DART, 5));
        addMonster(MonsterType.GIANT_RAT, new Position(1 + ThrownWeapon.RANGE + 1, 1));

        CommandResult result = game.submit(new ThrowCommand(darts));

        assertFalse(result.performed());
        assertEquals("There is nothing in range to throw at.", result.message());
        assertEquals(0, game.turn());
        assertEquals(5, game.player().inventory().get(darts).quantity());
    }

    @Test
    void aMonsterAtExactlyTheRangeCanBeTargeted() {
        int darts = give(new ThrownWeapon(ThrownWeapon.Kind.DART, 5));
        addMonster(MonsterType.GIANT_RAT, new Position(1 + ThrownWeapon.RANGE, 1));

        CommandResult result = game.submit(new ThrowCommand(darts));

        assertTrue(result.performed());
    }

    @Test
    void throwingWithNothingInSightIsRefused() {
        int darts = give(new ThrownWeapon(ThrownWeapon.Kind.DART, 5));

        CommandResult result = game.submit(new ThrowCommand(darts));

        assertFalse(result.performed());
        assertEquals("There is nothing in range to throw at.", result.message());
    }

    @Test
    void anEmptySlotCannotBeThrown() {
        CommandResult result = game.submit(new ThrowCommand(game.player().inventory().size()));

        assertFalse(result.performed());
        assertEquals("You don't have that item.", result.message());
    }

    @Test
    void itemsThatAreNotMissilesOrPotionsCannotBeThrown() {
        int wand = give(new Wand(Wand.Kind.THROTTLING, 2));
        addMonster(MonsterType.GIANT_RAT, new Position(4, 1));
        int packSize = game.player().inventory().size();

        CommandResult result = game.submit(new ThrowCommand(wand));

        assertFalse(result.performed());
        assertEquals("That isn't made for throwing.", result.message());
        assertEquals(packSize, game.player().inventory().size());
    }

    @Test
    void theNearestVisibleMonsterIsTheTarget() {
        addMonster(MonsterType.GIANT_RAT, new Position(6, 1));
        Monster near = addMonster(MonsterType.GIANT_RAT, new Position(3, 1));

        Monster target = ThrowCommand.nearestTarget(game);

        assertEquals(near, target);
    }

    /** A chasm blocks the flight but not the view: the dart lands in front of it and can be picked up. */
    @Test
    void aBlockedDartFallsShortAndLandsWhereItStopped() {
        game.floor().setTerrain(new Position(3, 1), edu.towson.cosc442.halls7800.world.Terrain.CHASM);
        int darts = give(new ThrownWeapon(ThrownWeapon.Kind.DART, 5));
        Monster rat = addMonster(MonsterType.GIANT_RAT, new Position(4, 1));

        CommandResult result = game.submit(new ThrowCommand(darts));

        assertTrue(result.performed());
        assertEquals(1, game.itemsAt(new Position(2, 1)).size());
        assertTrue(game.itemsAt(new Position(4, 1)).isEmpty());
        assertEquals(MonsterType.GIANT_RAT.maxHp(), rat.hp());
        assertTrue(game.messages().all().stream().anyMatch(e -> e.text().equals("The dart falls short.")));
    }

    /** Of two monsters at the same distance, the one listed first stays the target. */
    @Test
    void aTieInDistanceKeepsTheFirstMonsterFound() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Room",
                        "#######",
                        "#.....#",
                        "#.@...#",
                        "#.....#",
                        "#######");
        game = new GameSession(1L, source, "Tester");
        Monster first = addMonster(MonsterType.GIANT_RAT, new Position(4, 1));
        addMonster(MonsterType.GIANT_RAT, new Position(4, 3));

        assertEquals(first, ThrowCommand.nearestTarget(game));
    }

    @Test
    void throwIsEncodedForSavesWithItsSlot() {
        assertEquals("T:4", new ThrowCommand(4).encode());
    }

    /** Adds an item to the pack (after the starting kit) and returns its slot. */
    private int give(Item item) {
        game.player().inventory().add(item);
        return game.player().inventory().items().indexOf(item);
    }

    private Monster addMonster(MonsterType type, Position at) {
        Monster monster = new Monster(type, at, true);
        game.addMonster(monster);
        game.refreshVisibility();
        return monster;
    }
}
