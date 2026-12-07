package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.FloorContents;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.FloorParser;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Trap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link TrapPlacer}: where traps may go, how many, and which kinds at each depth.
 *
 * <p>At depth 1 the trap table totals 58: spike 0-29, alarm 30-39, trapdoor 40-47, snare 48-57.
 * At depth 9 it totals 95 and starts with spike 0-29.
 */
class TrapPlacerTest {

    private final TrapPlacer placer = new TrapPlacer();
    private final FloorContents contents = new FloorContents();

    private Map<Position, Trap.Type> placed() {
        Map<Position, Trap.Type> result = new LinkedHashMap<>();
        contents.traps().forEach((p, trap) -> result.put(p, trap.type()));
        return result;
    }

    @ParameterizedTest
    @CsvSource({"1, 1", "2, 2", "3, 2", "9, 5"})
    void deeperFloorsHaveMoreTraps(int depth, int count) {
        assertEquals(count, TrapPlacer.trapCount(depth));
    }

    /**
     * Columns: spike, poison needle, flame vent, alarm, teleporter, trapdoor, snare. Poison needles
     * start at depth 2, teleporters at 3, flame vents at 4. There are no trapdoors on the floor
     * above a boss (2, 5, 8) or above the Sanctum (9).
     */
    @ParameterizedTest
    @CsvSource({
        "1, 30, 0, 0, 10, 0, 8, 10",
        "2, 30, 20, 0, 10, 0, 0, 10",
        "3, 30, 20, 0, 10, 10, 8, 10",
        "4, 30, 20, 15, 10, 10, 8, 10",
        "5, 30, 20, 15, 10, 10, 0, 10",
        "7, 30, 20, 15, 10, 10, 8, 10",
        "8, 30, 20, 15, 10, 10, 0, 10",
        "9, 30, 20, 15, 10, 10, 0, 10",
    })
    void theTrapKindsDependOnTheDepth(int depth, int spike, int needle, int flame, int alarm, int teleporter,
                                      int trapdoor, int snare) {
        var table = TrapPlacer.tableFor(depth);

        assertEquals(List.of(spike, needle, flame, alarm, teleporter, trapdoor, snare), List.of(
                table.weightOf(Trap.Type.SPIKE), table.weightOf(Trap.Type.POISON_NEEDLE),
                table.weightOf(Trap.Type.FLAME_VENT), table.weightOf(Trap.Type.ALARM),
                table.weightOf(Trap.Type.TELEPORTER), table.weightOf(Trap.Type.TRAPDOOR),
                table.weightOf(Trap.Type.SNARE)));
    }

    /**
     * The test floor has 34 places for a trap: everything open outside the entrance room and more
     * than 4 tiles from the stairs up, except the stairs down. The first is (9,1), the last (21,3).
     */
    @Test
    void trapsAreHiddenOnScriptedSpots() {
        Floor floor = PopulationFloors.threeRooms(1);
        ScriptedRng rng = new ScriptedRng(
                1,      // one extra trap: 2 in all
                0, 0,   // the first spot, a spike
                32, 57  // the last of the 33 spots left, a snare
        );

        placer.place(floor, contents, rng);

        Map<Position, Trap.Type> expected = new LinkedHashMap<>();
        expected.put(new Position(9, 1), Trap.Type.SPIKE);
        expected.put(new Position(21, 3), Trap.Type.SNARE);
        assertEquals(expected, placed());
        assertTrue(contents.traps().values().stream().allMatch(Trap::isHidden));
        assertEquals(List.of(2, 34, 58, 33, 58), rng.bounds());
    }

    /**
     * Only plain floor in a corridor or an ordinary or exit room takes a trap; never the border,
     * water, or the entrance room, a vault or a hidden room. This floor has no arrival point, so
     * there is no safe radius, and exactly five places, which five traps at depth 9 fill.
     */
    @Test
    void trapsGoOnlyOnPlainFloorOutsideSpecialRooms() {
        Floor floor = new Floor(11, 3, 9, "Test");
        for (int x = 0; x <= 10; x++) {
            floor.setTerrain(new Position(x, 1), Terrain.FLOOR);
        }
        floor.setTerrain(new Position(1, 0), Terrain.FLOOR);   // the top border
        floor.setTerrain(new Position(3, 2), Terrain.FLOOR);   // the bottom border
        floor.setTerrain(new Position(8, 1), Terrain.WATER);
        Room.Role[] roles = {Room.Role.ORDINARY, Room.Role.EXIT, Room.Role.ENTRANCE, Room.Role.VAULT,
            Room.Role.HIDDEN};
        for (int i = 0; i < roles.length; i++) {
            Room room = new Room(i, 1 + i, 1, 1, 1);
            room.setRole(roles[i]);
            floor.addRoom(room);
        }
        Room last = new Room(5, 7, 1, 1, 1);
        floor.addRoom(last);
        ScriptedRng rng = new ScriptedRng(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

        placer.place(floor, contents, rng);

        assertEquals(List.of(new Position(1, 1), new Position(2, 1), new Position(6, 1), new Position(7, 1),
                new Position(9, 1)), List.copyOf(contents.traps().keySet()));
        assertEquals(List.of(2, 5, 95, 4, 95, 3, 95, 2, 95, 1, 95), rng.bounds());
    }

    /** A trap may be 5 tiles from the arrival point, not 4. */
    @Test
    void noTrapLiesWithinFourTilesOfTheArrivalPoint() {
        Floor floor = FloorParser.parse("Test", 1, "########", "#<.....#", "########");
        ScriptedRng rng = new ScriptedRng(0, 0, 0);

        placer.place(floor, contents, rng);

        assertEquals(List.of(new Position(6, 1)), List.copyOf(contents.traps().keySet()));
        assertEquals(List.of(2, 1, 58), rng.bounds());
    }

    @Test
    void aFloorWithNowhereToHideATrapGetsNone() {
        Floor floor = FloorParser.parse("Test", 1, "#####", "#.<.#", "#####");
        ScriptedRng rng = new ScriptedRng();

        placer.place(floor, contents, rng);

        assertEquals(Map.of(), contents.traps());
        assertEquals(List.of(), rng.bounds());
    }
}
