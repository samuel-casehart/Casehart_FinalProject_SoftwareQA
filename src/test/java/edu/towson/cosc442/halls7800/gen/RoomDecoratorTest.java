package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.RoomType;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Zone;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link RoomDecorator}: room roles (entrance, exit, vault, hidden), room types and how
 * each is painted, and where the stairs go. Every random roll is scripted.
 *
 * <p>The Undercroft is used throughout. Its room-type table has a total weight of 105: plain 0-49,
 * pillared 50-59, flooded 60-74, overgrown 75-79, collapsed 80-94, chasm rift 95-99, shrine
 * 100-104. Entrance and exit rooms cannot be rifts or shrines, so their table totals 95. Vaults
 * need a roll under 30, hidden rooms under 20.
 */
class RoomDecoratorTest {

    private final RoomDecorator decorator = new RoomDecorator();
    private Floor floor;

    // --- fixtures ---

    /**
     * Three 3 x 3 rooms in a row on row 3, joined by corridors with open doorways: A (x 2-4),
     * B (x 8-10) and C (x 14-16). A and C are dead ends; B has two doorways.
     */
    private List<Room> threeInARow() {
        Room a = new Room(0, 2, 2, 3, 3);
        Room b = new Room(1, 8, 2, 3, 3);
        Room c = new Room(2, 14, 2, 3, 3);
        floor = dig(19, 7, a, b, c);
        // no loops (15, 15), two straight corridors (0, 0), four doorways left open (99s)
        new CorridorCarver().connect(floor, List.of(a, b, c), Zone.UNDERCROFT,
                new ScriptedRng(15, 15, 0, 0, 99, 99, 99, 99));
        return List.of(a, b, c);
    }

    /**
     * A 3 x 3 room A at (1,1) and a room R of the given size at (6,2), not joined: neither has an
     * opening, so neither can be a dead end.
     */
    private List<Room> roomAndAnother(int width, int height) {
        Room a = new Room(0, 1, 1, 3, 3);
        Room r = new Room(1, 6, 2, width, height);
        floor = dig(14, 10, a, r);
        return List.of(a, r);
    }

    private static Floor dig(int width, int height, Room... rooms) {
        Floor dug = new Floor(width, height, 1, "Test");
        for (Room room : rooms) {
            room.interior().forEach(p -> dug.setTerrain(p, Terrain.FLOOR));
        }
        return dug;
    }

    private static int[] concat(int[]... parts) {
        return java.util.Arrays.stream(parts).flatMapToInt(java.util.Arrays::stream).toArray();
    }

    private static int[] repeat(int value, int times) {
        return IntStream.generate(() -> value).limit(times).toArray();
    }

    // --- roles and stairs ---

    @Test
    void theExitIsTheRoomFarthestFromTheEntrance() {
        List<Room> rooms = threeInARow();
        ScriptedRng rng = new ScriptedRng(
                0,          // entrance: room A
                0, 0, 0,    // all three rooms plain
                4,          // up stairs: the 5th of A's 8 free tiles, (3,3)
                7);         // down stairs: the last of C's 8 free tiles, (16,4)

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, true);

        assertEquals(Room.Role.ENTRANCE, rooms.get(0).role());
        assertEquals(Room.Role.ORDINARY, rooms.get(1).role());
        assertEquals(Room.Role.EXIT, rooms.get(2).role());
        assertEquals(new Position(3, 3), floor.entrance());
        assertEquals(new Position(16, 4), floor.exit());
        assertEquals(List.of(new Position(3, 3)), floor.positionsOf(Terrain.STAIRS_UP));
        assertEquals(List.of(new Position(16, 4)), floor.positionsOf(Terrain.STAIRS_DOWN));
        // no dead end is ordinary, so no vault or hidden-room rolls
        assertEquals(List.of(3, 95, 105, 95, 8, 8), rng.bounds());
    }

    @Test
    void theExitIsFoundFromWhereverTheEntranceIs() {
        List<Room> rooms = threeInARow();

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(2, 0, 0, 0, 0, 0), true);

        assertEquals(Room.Role.ENTRANCE, rooms.get(2).role());
        assertEquals(Room.Role.EXIT, rooms.get(0).role());
    }

    /** A room that cannot be reached (here behind a locked door) never holds the exit. */
    @Test
    void anUnreachableRoomIsNeverTheExit() {
        List<Room> rooms = threeInARow();
        floor.setTerrain(new Position(13, 3), Terrain.DOOR_LOCKED);
        // entrance A; C is then an ordinary dead end: vault and hidden rolls fail; plain; two stairs
        ScriptedRng rng = new ScriptedRng(0, 99, 99, 0, 0, 0, 0, 0);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, true);

        assertEquals(Room.Role.EXIT, rooms.get(1).role());
        assertEquals(Room.Role.ORDINARY, rooms.get(2).role());
    }

    @Test
    void withoutAnExitThereAreNoDownStairs() {
        List<Room> rooms = threeInARow();
        ScriptedRng rng = new ScriptedRng(
                0,          // entrance: A
                30, 20,     // C is an ordinary dead end: vault (30, not under 30) and hidden (20) both fail
                0, 0, 0,    // all plain
                0);         // up stairs

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        assertEquals(Room.Role.ORDINARY, rooms.get(2).role());
        assertNull(floor.exit());
        assertEquals(0, floor.count(Terrain.STAIRS_DOWN));
        assertEquals(List.of(3, 100, 100, 95, 105, 105, 8), rng.bounds());
    }

    @Test
    void aDeadEndCanBecomeAVaultBehindALockedDoor() {
        List<Room> rooms = threeInARow();
        ScriptedRng rng = new ScriptedRng(0, 29, 0, 0, 0, 0);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        assertEquals(Room.Role.VAULT, rooms.get(2).role());
        assertEquals(Terrain.DOOR_LOCKED, floor.terrainAt(new Position(13, 3)));
        // with the only dead end used, there is no hidden-room roll
        assertEquals(List.of(3, 100, 95, 105, 105, 8), rng.bounds());
    }

    @Test
    void aDeadEndCanBecomeAHiddenRoomBehindASecretDoor() {
        List<Room> rooms = threeInARow();

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 30, 19, 0, 0, 0, 0), false);

        assertEquals(Room.Role.HIDDEN, rooms.get(2).role());
        assertEquals(Terrain.SECRET_DOOR, floor.terrainAt(new Position(13, 3)));
    }

    /**
     * With the entrance in the middle, A and C are both dead ends. They are shuffled first
     * (one roll: 0 swaps them), so C is offered as the vault and A as the hidden room.
     */
    @Test
    void theDeadEndsAreShuffledBeforeTheVaultAndHiddenRoomArePicked() {
        List<Room> rooms = threeInARow();
        ScriptedRng rng = new ScriptedRng(1, 0, 0, 0, 0, 0, 0, 0);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        assertEquals(Room.Role.HIDDEN, rooms.get(0).role());
        assertEquals(Room.Role.ENTRANCE, rooms.get(1).role());
        assertEquals(Room.Role.VAULT, rooms.get(2).role());
        assertEquals(Terrain.SECRET_DOOR, floor.terrainAt(new Position(5, 3)));
        assertEquals(Terrain.DOOR_LOCKED, floor.terrainAt(new Position(13, 3)));
        // B has doorways on both sides, so 7 of its 9 tiles are free for the stairs
        assertEquals(List.of(3, 1, 100, 100, 105, 95, 105, 7), rng.bounds());
        assertEquals(new Position(8, 2), floor.entrance());
    }

    // --- room types ---

    @ParameterizedTest
    @CsvSource({
        "50, 5, 5, PILLARED", "50, 4, 5, PLAIN", "50, 5, 4, PLAIN",
        "60, 4, 4, FLOODED", "60, 3, 4, PLAIN", "60, 4, 3, PLAIN",
        "95, 6, 3, CHASM_RIFT", "95, 3, 6, CHASM_RIFT", "95, 5, 3, PLAIN", "95, 6, 2, PLAIN",
        "100, 5, 4, SHRINE", "100, 4, 4, PLAIN", "100, 5, 3, PLAIN",
        "75, 1, 1, OVERGROWN", "80, 1, 1, COLLAPSED", "49, 6, 6, PLAIN",
    })
    void aRoomTooSmallForItsTypeStaysPlain(int roll, int width, int height, RoomType expected) {
        List<Room> rooms = roomAndAnother(width, height);
        int[] paint = repeat(0, width * height); // enough for scattering; a rift uses one of these
        ScriptedRng rng = new ScriptedRng(concat(new int[] {0, 0, roll}, paint, new int[] {0}));

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        assertEquals(expected, rooms.get(1).type());
    }

    /** The entrance (and exit) room never rolls on the rift and shrine entries. */
    @Test
    void theEntranceRoomRollsOnASmallerTable() {
        List<Room> rooms = roomAndAnother(5, 5);
        // entrance A, A collapsed (94: the last entry of 95), R plain, 9 rubble rolls all missing, stairs
        ScriptedRng rng = new ScriptedRng(concat(new int[] {0, 94, 0}, repeat(999, 9), new int[] {0}));

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        assertEquals(RoomType.COLLAPSED, rooms.get(0).type());
        assertEquals(95, rng.bounds().get(1));
    }

    /** After one shrine the table loses the shrine entry: 100 instead of 105. */
    @Test
    void aFloorHasAtMostOneShrine() {
        Room a = new Room(0, 1, 1, 3, 3);
        Room first = new Room(1, 6, 1, 5, 4);
        Room second = new Room(2, 6, 7, 5, 4);
        floor = dig(14, 13, a, first, second);
        ScriptedRng rng = new ScriptedRng(0, 0, 100, 0, 0);

        decorator.decorate(floor, List.of(a, first, second), Zone.UNDERCROFT, rng, false);

        assertEquals(RoomType.SHRINE, first.type());
        assertEquals(RoomType.PLAIN, second.type());
        assertEquals(List.of(3, 95, 105, 100, 9), rng.bounds());
    }

    // --- painting ---

    /** R is 5 x 5 at (6,2): pillars on the odd inner tiles, never on the edge. */
    @Test
    void aPillaredRoomHasAGridOfPillars() {
        List<Room> rooms = roomAndAnother(5, 5);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 50, 0), false);

        assertEquals(List.of(new Position(7, 3), new Position(9, 3), new Position(7, 5), new Position(9, 5)),
                floor.positionsOf(Terrain.PILLAR));
    }

    /** A 7 x 5 room gets a 5 x 3 pool in the middle. */
    @Test
    void aFloodedRoomHasAnOvalPool() {
        List<Room> rooms = roomAndAnother(7, 5);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 60, 0), false);

        List<Position> pool = new ArrayList<>();
        for (int y = 3; y <= 5; y++) {
            for (int x = 7; x <= 11; x++) {
                pool.add(new Position(x, y));
            }
        }
        assertEquals(pool, floor.positionsOf(Terrain.WATER));
    }

    /** A 4 x 4 pool: only the middle 2 x 2 is inside the oval. */
    @Test
    void aSmallFloodedRoomHasASmallPool() {
        List<Room> rooms = roomAndAnother(4, 4);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 60, 0), false);

        assertEquals(List.of(new Position(7, 3), new Position(8, 3), new Position(7, 4), new Position(8, 4)),
                floor.positionsOf(Terrain.WATER));
    }

    /**
     * Grass grows on a tile with a 55% chance and rubble falls with 30%. The rolls are in
     * thousandths: just under the chance covers the tile, the chance itself does not.
     */
    @ParameterizedTest
    @CsvSource({"75, 549, 550, TALL_GRASS", "80, 299, 300, RUBBLE"})
    void scatteredRoomsCoverEachTileByChance(int typeRoll, int covers, int misses, Terrain cover) {
        List<Room> rooms = roomAndAnother(2, 2);
        ScriptedRng rng = new ScriptedRng(0, 0, typeRoll, covers, misses, misses, covers, 0);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        assertEquals(List.of(new Position(6, 2), new Position(7, 3)), floor.positionsOf(cover));
    }

    /** A 6 x 3 rift runs north-south down column 9, with a bridge at the scripted tile. */
    @Test
    void aRiftCutsTheRoomWithOneBridge() {
        List<Room> rooms = roomAndAnother(6, 3);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 95, 1, 0), false);

        assertEquals(List.of(new Position(9, 2), new Position(9, 4)), floor.positionsOf(Terrain.CHASM));
    }

    /** A 3 x 6 rift runs east-west along row 5. */
    @Test
    void aTallRiftRunsAcrossTheRoom() {
        List<Room> rooms = roomAndAnother(3, 6);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 95, 2, 0), false);

        assertEquals(List.of(new Position(6, 5), new Position(7, 5)), floor.positionsOf(Terrain.CHASM));
    }

    /** A square room's rift runs north-south, like a wide room's. */
    @Test
    void aSquareRiftRunsDownTheMiddleColumn() {
        List<Room> rooms = roomAndAnother(6, 6);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 95, 0, 0), false);

        assertEquals(List.of(new Position(9, 3), new Position(9, 4), new Position(9, 5), new Position(9, 6),
                new Position(9, 7)), floor.positionsOf(Terrain.CHASM));
    }

    /** The rift never cuts the tile just inside a doorway. */
    @Test
    void aRiftLeavesDoorwaysPassable() {
        List<Room> rooms = roomAndAnother(6, 3);
        floor.setTerrain(new Position(9, 1), Terrain.FLOOR); // a gap in R's north wall, above the rift

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 95, 2, 0), false);

        assertEquals(List.of(new Position(9, 3)), floor.positionsOf(Terrain.CHASM));
    }

    @Test
    void aShrineHasAnAltarAndCornerPillars() {
        List<Room> rooms = roomAndAnother(5, 4);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 100, 0), false);

        assertEquals(List.of(new Position(8, 3)), floor.positionsOf(Terrain.ALTAR));
        assertEquals(List.of(new Position(6, 2), new Position(10, 2), new Position(6, 5), new Position(10, 5)),
                floor.positionsOf(Terrain.PILLAR));
    }

    @Test
    void aShrineLeavesACornerDoorwayPassable() {
        List<Room> rooms = roomAndAnother(5, 4);
        floor.setTerrain(new Position(5, 2), Terrain.FLOOR); // a gap in the west wall beside (6,2)

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, new ScriptedRng(0, 0, 100, 0), false);

        assertEquals(List.of(new Position(10, 2), new Position(6, 5), new Position(10, 5)),
                floor.positionsOf(Terrain.PILLAR));
    }

    // --- doorways and stairs ---

    /** Any wall tile that can be walked or opened through, including a secret door, has an approach. */
    @Test
    void theApproachTilesAreJustInsideEachWayIn() {
        Room room = new Room(0, 2, 2, 3, 3);
        floor = dig(8, 8, room);
        floor.setTerrain(new Position(3, 1), Terrain.FLOOR);
        floor.setTerrain(new Position(5, 3), Terrain.DOOR_CLOSED);
        floor.setTerrain(new Position(3, 5), Terrain.SECRET_DOOR);
        floor.setTerrain(new Position(1, 3), Terrain.DOOR_LOCKED);
        floor.setTerrain(new Position(5, 4), Terrain.PILLAR); // solid: not a way in

        assertEquals(Set.of(new Position(3, 2), new Position(4, 3), new Position(3, 4), new Position(2, 3)),
                RoomDecorator.approachTiles(floor, room));
    }

    /** Stairs prefer bare floor: here only the one grass-free tile qualifies. */
    @Test
    void stairsPreferBareFloor() {
        List<Room> rooms = roomAndAnother(1, 1);
        ScriptedRng rng = new ScriptedRng(concat(new int[] {0, 75, 0}, repeat(0, 8), new int[] {999, 0}));

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        assertEquals(new Position(3, 3), floor.entrance());
        assertEquals(1, rng.bounds().get(rng.bounds().size() - 1));
    }

    /** With no bare floor left, any other passable tile will do. */
    @Test
    void stairsSettleForAnyPassableTile() {
        List<Room> rooms = roomAndAnother(1, 1);
        ScriptedRng rng = new ScriptedRng(concat(new int[] {0, 75, 0}, repeat(0, 9), new int[] {4}));

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        assertEquals(new Position(2, 2), floor.entrance());
        assertEquals(Terrain.STAIRS_UP, floor.terrainAt(new Position(2, 2)));
        assertEquals(9, rng.bounds().get(rng.bounds().size() - 1));
    }

    /** Floor beside a pillar is acceptable but not preferred. */
    @Test
    void stairsAvoidTilesBesidePillars() {
        List<Room> rooms = roomAndAnother(1, 1);
        Room a = rooms.get(0);
        floor.setTerrain(new Position(2, 2), Terrain.PILLAR); // the centre of A
        ScriptedRng rng = new ScriptedRng(0, 0, 0, 3);

        decorator.decorate(floor, rooms, Zone.UNDERCROFT, rng, false);

        // A's corners are the only floor tiles not beside the pillar
        assertEquals(new Position(3, 3), floor.entrance());
        assertEquals(4, rng.bounds().get(3));
        assertEquals(RoomType.PLAIN, a.type());
    }

    /** If every tile is just inside a doorway, the stairs go in the centre without a roll. */
    @Test
    void aRoomWithNoFreeTileGetsItsStairsInTheCentre() {
        Room a = new Room(0, 2, 2, 1, 1);
        Room r = new Room(1, 6, 2, 1, 1);
        floor = dig(10, 6, a, r);
        floor.setTerrain(new Position(3, 2), Terrain.FLOOR); // a gap in A's east wall
        ScriptedRng rng = new ScriptedRng(0, 0, 0);

        decorator.decorate(floor, List.of(a, r), Zone.UNDERCROFT, rng, false);

        assertEquals(new Position(2, 2), floor.entrance());
        assertEquals(List.of(2, 95, 105), rng.bounds());
    }
}
