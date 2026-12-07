package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.FloorParser;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link FloorValidator}: it accepts a playable floor and names each way a floor can be
 * broken. Every test checks the exact list of problems.
 */
class FloorValidatorTest {

    /** Two halves joined by a closed door; up stairs on the left, down stairs on the right. */
    private static final String[] TWO_HALVES = {
        "############",
        "#....#.....#",
        "#.<..+..>..#",
        "#....#.....#",
        "############",
    };

    private final FloorValidator validator = new FloorValidator();

    private static Floor parse(String... rows) {
        return FloorParser.parse("Test", 1, rows);
    }

    @Test
    void aPlayableFloorHasNoProblems() {
        assertEquals(List.of(), validator.validate(parse(TWO_HALVES), true));
    }

    @Test
    void theEntranceMustBeAnUpStaircase() {
        Floor floor = parse(
                "############",
                "#....#.....#",
                "#.@..+..>..#",
                "#....#.....#",
                "############");

        assertEquals(List.of("entrance is not an up staircase"), validator.validate(floor, true));
    }

    /** Without an entrance nothing else can be checked, so the validator stops at once. */
    @Test
    void aFloorWithoutAnEntranceReportsOnlyThat() {
        Floor floor = new Floor(5, 5, 1, "Empty");
        floor.setTerrain(new Position(0, 2), Terrain.FLOOR); // would also be a border problem

        assertEquals(List.of("entrance is not an up staircase"), validator.validate(floor, true));
    }

    @Test
    void anExitIsRequiredOnlyWhenAsked() {
        Floor floor = parse(
                "############",
                "#....#.....#",
                "#.<..+.....#",
                "#....#.....#",
                "############");

        assertEquals(List.of("exit is not a down staircase"), validator.validate(floor, true));
        assertEquals(List.of(), validator.validate(floor, false));
    }

    @Test
    void theExitMustBeADownStaircase() {
        Floor floor = parse(TWO_HALVES);
        floor.setExit(new Position(9, 2));

        assertEquals(List.of("exit is not a down staircase"), validator.validate(floor, true));
    }

    /** Closed doors can be opened; a locked door blocks the way. */
    @Test
    void theExitMustBeReachableWithoutPassingALockedDoor() {
        Floor floor = parse(
                "############",
                "#....#.....#",
                "#.<..=..>..#",
                "#....#.....#",
                "############");

        assertEquals(List.of("exit is unreachable from entrance"), validator.validate(floor, true));
        assertEquals(List.of(), validator.validate(floor, false));
    }

    @Test
    void aSecretDoorAlsoHidesTheExit() {
        Floor floor = parse(
                "############",
                "#....#.....#",
                "#.<..S..>..#",
                "#....#.....#",
                "############");

        assertEquals(List.of("exit is unreachable from entrance"), validator.validate(floor, true));
    }

    /** Each edge is checked, including the corners, and each open tile is reported once. */
    @ParameterizedTest
    @CsvSource({"3, 0", "3, 4", "0, 1", "11, 3", "0, 0", "11, 0", "0, 4", "11, 4"})
    void nothingOpenMayLieOnTheBorder(int x, int y) {
        Floor floor = parse(TWO_HALVES);
        floor.setTerrain(new Position(x, y), Terrain.FLOOR);

        assertEquals(List.of("open tile on border at (" + x + "," + y + ")"), validator.validate(floor, true));
    }

    @Test
    void aDoorOnTheBorderIsAProblemEvenWhenClosed() {
        Floor floor = parse(TWO_HALVES);
        floor.setTerrain(new Position(5, 0), Terrain.DOOR_CLOSED);
        floor.setTerrain(new Position(0, 2), Terrain.DOOR_LOCKED);

        assertEquals(List.of("open tile on border at (5,0)", "open tile on border at (0,2)"),
                validator.validate(floor, true));
    }

    @Test
    void everyOrdinaryRoomMustBeReachable() {
        Floor floor = parse(
                "############",
                "#....#.....#",
                "#.<..#..>..#",
                "#....#.....#",
                "############");
        floor.addRoom(new Room(0, 1, 1, 4, 3));
        floor.addRoom(new Room(1, 6, 1, 5, 3));

        assertEquals(List.of("exit is unreachable from entrance", "room 1 is unreachable"),
                validator.validate(floor, true));
    }

    /** One reachable tile is enough, wherever it is in the room. */
    @Test
    void aRoomIsReachableIfAnyOfItsTilesIs() {
        Floor floor = parse(TWO_HALVES);
        floor.addRoom(new Room(0, 1, 1, 4, 3));
        floor.addRoom(new Room(1, 6, 1, 5, 3));
        floor.addRoom(new Room(2, 4, 1, 2, 1)); // (4,1) is open, (5,1) is wall

        assertEquals(List.of(), validator.validate(floor, true));
    }

    /** Vaults and hidden rooms are behind locked and secret doors on purpose. */
    @ParameterizedTest
    @CsvSource({"VAULT", "HIDDEN"})
    void vaultsAndHiddenRoomsMayBeUnreachable(Room.Role role) {
        Floor floor = parse(
                "############",
                "#....#.....#",
                "#.<>.#.....#",
                "#....#.....#",
                "############");
        Room shut = new Room(0, 6, 1, 5, 3);
        shut.setRole(role);
        floor.addRoom(shut);

        assertEquals(List.of(), validator.validate(floor, true));
    }

    /** At least 12% of the floor must be open: 12 tiles of a 10 x 10 floor. */
    @ParameterizedTest
    @CsvSource({"12, ''", "11, only 11 open tiles"})
    void enoughOfTheFloorMustBeOpen(int open, String problem) {
        Floor floor = new Floor(10, 10, 1, "Cramped");
        int placed = 0;
        for (int y = 1; y < 9 && placed < open; y++) {
            for (int x = 1; x < 9 && placed < open; x++) {
                floor.setTerrain(new Position(x, y), Terrain.FLOOR);
                placed++;
            }
        }
        floor.setTerrain(new Position(1, 1), Terrain.STAIRS_UP);
        floor.setEntrance(new Position(1, 1));

        List<String> expected = problem.isEmpty() ? List.of() : List.of(problem);
        assertEquals(expected, validator.validate(floor, false));
    }
}
