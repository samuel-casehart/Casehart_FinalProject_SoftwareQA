package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Zone;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link CorridorCarver}: which rooms are joined, the exact corridor tiles, and which wall
 * openings become doorways and doors. The Undercroft is used throughout: loops 15%, doors 70%.
 */
class CorridorCarverTest {

    private final CorridorCarver carver = new CorridorCarver();

    /** Layout symbols, one string per row. */
    static List<String> rows(Floor floor) {
        List<String> rows = new ArrayList<>();
        for (int y = 0; y < floor.height(); y++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < floor.width(); x++) {
                row.append(floor.terrainAt(new Position(x, y)).symbol());
            }
            rows.add(row.toString());
        }
        return rows;
    }

    /** A solid floor with the given rooms' interiors dug out. */
    private static Floor dug(int width, int height, Room... rooms) {
        Floor floor = new Floor(width, height, 1, "Test");
        for (Room room : rooms) {
            room.interior().forEach(p -> floor.setTerrain(p, Terrain.FLOOR));
        }
        return floor;
    }

    private static List<List<Integer>> pairs(List<int[]> edges) {
        return edges.stream().map(e -> List.of(e[0], e[1])).toList();
    }

    // --- the spanning tree ---

    @Test
    void theTreeAlwaysAddsTheClosestRoomNext() {
        List<Room> rooms = List.of(new Room(0, 2, 2, 1, 1), new Room(1, 20, 2, 1, 1), new Room(2, 5, 2, 1, 1));

        assertEquals(List.of(List.of(0, 2), List.of(2, 1)), pairs(CorridorCarver.spanningTree(rooms)));
    }

    /**
     * Distance is Manhattan: from (1,1), (4,4) is 6 away and (6,1) is 5, so (6,1) joins first even
     * though (4,4) is closer in king moves. (4,4) then joins from (6,1), which is 5 away.
     */
    @Test
    void distanceIsCountedAlongRowsAndColumns() {
        List<Room> rooms = List.of(new Room(0, 1, 1, 1, 1), new Room(1, 4, 4, 1, 1), new Room(2, 6, 1, 1, 1));

        assertEquals(List.of(List.of(0, 2), List.of(2, 1)), pairs(CorridorCarver.spanningTree(rooms)));
    }

    @Test
    void tiesGoToTheLowerRoomIds() {
        List<Room> rooms = List.of(new Room(0, 10, 10, 1, 1), new Room(1, 5, 10, 1, 1), new Room(2, 15, 10, 1, 1));

        assertEquals(List.of(List.of(0, 1), List.of(0, 2)), pairs(CorridorCarver.spanningTree(rooms)));
    }

    @Test
    void zeroOrOneRoomNeedsNoCorridors() {
        assertEquals(List.of(), CorridorCarver.spanningTree(List.of()));
        assertEquals(List.of(), CorridorCarver.spanningTree(List.of(new Room(0, 2, 2, 3, 3))));
    }

    // --- carving ---

    @ParameterizedTest
    @CsvSource({"true", "false"})
    void aCorridorIsAnLShape(boolean horizontalFirst) {
        Floor floor = new Floor(8, 6, 1, "Test");

        CorridorCarver.carve(floor, new Position(1, 1), new Position(5, 4), horizontalFirst);

        List<String> expected = horizontalFirst
                ? List.of("########", "#.....##", "#####.##", "#####.##", "#####.##", "########")
                : List.of("########", "#.######", "#.######", "#.######", "#.....##", "########");
        assertEquals(expected, rows(floor));
    }

    @Test
    void aCorridorKeepsOffTheBorderAndLeavesOtherTerrainAlone() {
        Floor floor = new Floor(7, 3, 1, "Test");
        floor.setTerrain(new Position(3, 1), Terrain.WATER);

        CorridorCarver.carve(floor, new Position(0, 1), new Position(6, 1), true);

        assertEquals(List.of("#######", "#..~..#", "#######"), rows(floor));
    }

    // --- connecting rooms and placing doors ---

    /**
     * Two 3 x 3 rooms side by side: one corridor along row 3 breaks one tile of each facing wall.
     * Rolls: corridor shape (any), then a door roll for each doorway: 69 makes a door (under 70),
     * 70 leaves it open.
     */
    @Test
    void twoRoomsAreJoinedThroughProperDoorways() {
        Room west = new Room(0, 2, 2, 3, 3);
        Room east = new Room(1, 10, 2, 3, 3);
        Floor floor = dug(15, 7, west, east);
        ScriptedRng rng = new ScriptedRng(0, 69, 70);

        List<int[]> edges = carver.connect(floor, List.of(west, east), Zone.UNDERCROFT, rng);

        assertEquals(List.of(List.of(0, 1)), pairs(edges));
        assertEquals(List.of(
                "###############",
                "###############",
                "##...#####...##",
                "##...+.......##",
                "##...#####...##",
                "###############",
                "###############"), rows(floor));
        assertEquals(List.of(new Position(5, 3)), west.doorways());
        assertEquals(List.of(new Position(9, 3)), east.doorways());
        assertEquals(1, west.openings());
        assertEquals(1, east.openings());
        assertTrue(west.isDeadEnd());
        assertEquals(List.of(1), List.copyOf(west.connections()));
        assertEquals(List.of(0), List.copyOf(east.connections()));
        assertEquals(List.of(1000, 100, 100), rng.bounds());
        assertEquals(0, rng.remaining());
    }

    /**
     * Three rooms in a row. The tree joins neighbors; then the first room may get a loop to its
     * nearest unjoined room (the third). Once that loop exists, the third room has no unjoined
     * room left, so it does not roll.
     */
    @Test
    void aLoopJoinsARoomToItsNearestUnjoinedRoom() {
        Room a = new Room(0, 2, 2, 3, 3);
        Room b = new Room(1, 8, 2, 3, 3);
        Room c = new Room(2, 14, 2, 3, 3);
        Floor floor = dug(19, 7, a, b, c);
        ScriptedRng rng = new ScriptedRng(
                14,             // room 0's loop roll: under 15, so 0-2 is added
                0, 0, 0,        // three corridor shapes
                99, 99, 99, 99  // four doorways, all left open
        );

        List<int[]> edges = carver.connect(floor, List.of(a, b, c), Zone.UNDERCROFT, rng);

        assertEquals(List.of(List.of(0, 1), List.of(1, 2), List.of(0, 2)), pairs(edges));
        assertEquals(List.of(1, 2), List.copyOf(a.connections()));
        assertEquals(List.of(0, 1), List.copyOf(c.connections()));
        assertEquals(List.of(100, 1000, 1000, 1000, 100, 100, 100, 100), rng.bounds());
        assertEquals("##...............##", rows(floor).get(3));
        assertEquals(2, b.doorways().size());
    }

    @Test
    void noLoopWhenTheRollFails() {
        Room a = new Room(0, 2, 2, 3, 3);
        Room b = new Room(1, 8, 2, 3, 3);
        Room c = new Room(2, 14, 2, 3, 3);
        Floor floor = dug(19, 7, a, b, c);
        ScriptedRng rng = new ScriptedRng(
                15, 15,         // rooms 0 and 2 roll for a loop and fail
                0, 0,           // two corridor shapes
                99, 99, 99, 99  // four doorways
        );

        List<int[]> edges = carver.connect(floor, List.of(a, b, c), Zone.UNDERCROFT, rng);

        assertEquals(List.of(List.of(0, 1), List.of(1, 2)), pairs(edges));
        assertEquals(List.of(1), List.copyOf(a.connections()));
        assertEquals(0, rng.remaining());
    }

    /** Openings that are not proper doorways are counted but get no door and no roll. */
    @Test
    void aWideBreachIsAnOpeningButNotADoorway() {
        Room room = new Room(0, 2, 2, 3, 3);
        Floor floor = dug(10, 7, room);
        for (int y = 2; y <= 3; y++) {
            floor.setTerrain(new Position(5, y), Terrain.FLOOR);
            floor.setTerrain(new Position(6, y), Terrain.FLOOR);
        }
        ScriptedRng rng = new ScriptedRng();

        carver.connect(floor, List.of(room), Zone.UNDERCROFT, rng);

        assertEquals(2, room.openings());
        assertEquals(List.of(), room.doorways());
        assertFalse(room.isDeadEnd());
        assertEquals(List.of(), rng.bounds());
    }

    @ParameterizedTest
    @CsvSource({
        "6, 3, WALL",    // nothing open outside the gap
        "4, 3, PILLAR",  // the tile inside the gap is blocked
    })
    void aGapThatLeadsNowhereIsNotADoorway(int x, int y, Terrain blocker) {
        Room room = new Room(0, 2, 2, 3, 3);
        Floor floor = dug(10, 7, room);
        floor.setTerrain(new Position(5, 3), Terrain.FLOOR);
        floor.setTerrain(new Position(6, 3), Terrain.FLOOR);
        floor.setTerrain(new Position(x, y), blocker);

        carver.connect(floor, List.of(room), Zone.UNDERCROFT, new ScriptedRng());

        assertEquals(1, room.openings());
        assertEquals(List.of(), room.doorways());
    }

    @Test
    void aProperGapInTheNorthWallIsADoorway() {
        Room room = new Room(0, 2, 3, 3, 3);
        Floor floor = dug(8, 8, room);
        floor.setTerrain(new Position(3, 2), Terrain.FLOOR);
        floor.setTerrain(new Position(3, 1), Terrain.FLOOR);

        carver.connect(floor, List.of(room), Zone.UNDERCROFT, new ScriptedRng(0));

        assertEquals(List.of(new Position(3, 2)), room.doorways());
        assertEquals(Terrain.DOOR_CLOSED, floor.terrainAt(new Position(3, 2)));
    }
}
