package edu.towson.cosc442.halls7800.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link Room}: the geometry the generator relies on (bounds, walls, spacing) and the
 * bookkeeping that decides dead ends.
 *
 * <p>Most tests use a 4 x 3 room whose interior spans x 3..6 and y 2..4, so its wall ring spans
 * x 2..7 and y 1..5.
 */
class RoomTest {

    private final Room room = new Room(0, 3, 2, 4, 3);

    // --- bounds ---

    @Test
    void theBoundsAreTheInteriorInclusive() {
        assertEquals(3, room.left());
        assertEquals(2, room.top());
        assertEquals(6, room.right());
        assertEquals(4, room.bottom());
        assertEquals(4, room.width());
        assertEquals(3, room.height());
        assertEquals(12, room.area());
    }

    /** (4 - 1) / 2 = 1 and (3 - 1) / 2 = 1: an even width rounds toward the left. */
    @Test
    void theCenterRoundsTowardTheTopLeft() {
        assertEquals(new Position(4, 3), room.center());
        assertEquals(new Position(5, 3), new Room(1, 3, 2, 5, 4).center());
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "1, 0", "0, 0", "-1, 3"})
    void aRoomNeedsAtLeastOneTileEachWay(int width, int height) {
        assertThrows(IllegalArgumentException.class, () -> new Room(0, 1, 1, width, height));
    }

    @Test
    void aOneByOneRoomIsAllowed() {
        Room tiny = new Room(0, 1, 1, 1, 1);

        assertEquals(List.of(new Position(1, 1)), tiny.interior());
        assertEquals(new Position(1, 1), tiny.center());
    }

    @ParameterizedTest
    @CsvSource({
        "3, 2, true", "6, 4, true", "4, 3, true",
        "2, 2, false", "7, 2, false", "3, 1, false", "3, 5, false",
    })
    void containsOnlyTheInterior(int x, int y, boolean inside) {
        assertEquals(inside, room.contains(new Position(x, y)));
    }

    // --- walls ---

    @ParameterizedTest
    @CsvSource({
        "3, 1, true", "6, 1, true", "3, 5, true", "6, 5, true",     // north and south walls
        "2, 2, true", "2, 4, true", "7, 2, true", "7, 4, true",     // west and east walls
        "2, 1, false", "7, 1, false", "2, 5, false", "7, 5, false", // the corners
        "4, 3, false",                                              // inside
        "2, 0, false", "2, 6, false", "7, 6, false", "8, 3, false", "1, 3, false", // beyond the ring
        "3, 0, false", "3, 6, false",
    })
    void theWallIsTheRingAroundTheInteriorWithoutCorners(int x, int y, boolean onWall) {
        assertEquals(onWall, room.isOnWall(new Position(x, y)));
    }

    @ParameterizedTest
    @CsvSource({"4, 1, NORTH", "4, 5, SOUTH", "2, 3, WEST", "7, 3, EAST"})
    void eachWallFacesOutward(int x, int y, Direction out) {
        assertEquals(out, room.outwardFrom(new Position(x, y)));
    }

    @Test
    void anInteriorTileHasNoOutwardDirection() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> room.outwardFrom(new Position(4, 3)));

        assertEquals("(4,3) is not on the wall of room 0", e.getMessage());
    }

    @Test
    void theInteriorIsListedRowByRow() {
        Room small = new Room(0, 1, 1, 2, 2);

        assertEquals(List.of(new Position(1, 1), new Position(2, 1), new Position(1, 2), new Position(2, 2)),
                small.interior());
    }

    @Test
    void theWallIsListedClockwiseFromTheTopLeft() {
        Room small = new Room(0, 1, 1, 2, 2);

        assertEquals(List.of(
                new Position(1, 0), new Position(2, 0),   // north, left to right
                new Position(3, 1), new Position(3, 2),   // east, top to bottom
                new Position(2, 3), new Position(1, 3),   // south, right to left
                new Position(0, 2), new Position(0, 1)),  // west, bottom to top
                small.wallPositions());
    }

    // --- spacing ---

    /**
     * Two rooms are too close when fewer than {@code margin} tiles separate their walls. The room
     * under test has walls at x 2..7 and y 1..5; the other room is 2 x 2. Each case is checked in
     * both directions, so the left and top comparisons are tested too.
     */
    @ParameterizedTest
    @CsvSource({
        "10, 2, 2, true",   // other's west wall at x 9: one tile of space east of x 7
        "11, 2, 2, false",  // west wall at x 10: two tiles of space
        "3, 8, 2, true",    // north wall at y 7: one tile of space south of y 5
        "3, 9, 2, false",   // north wall at y 8: two tiles of space
        "8, 2, 0, true",    // walls touch at x 7 and x 7
        "9, 2, 0, false",   // walls side by side: x 7 and x 8
        "3, 6, 0, true",    // walls touch at y 5 and y 5
        "3, 7, 0, false",   // walls one above the other: y 5 and y 6
        "4, 3, 0, true",    // overlapping interiors
    })
    void roomsMustKeepTheirDistance(int otherX, int otherY, int margin, boolean tooClose) {
        Room other = new Room(1, otherX, otherY, 2, 2);

        assertEquals(tooClose, room.intersects(other, margin));
        assertEquals(tooClose, other.intersects(room, margin));
    }

    // --- bookkeeping ---

    @Test
    void aNewRoomIsAnOrdinaryPlainRoomWithNoWayIn() {
        assertEquals(Room.Role.ORDINARY, room.role());
        assertEquals(RoomType.PLAIN, room.type());
        assertEquals(List.of(), room.doorways());
        assertEquals(0, room.openings());
        assertFalse(room.isDeadEnd());
    }

    @Test
    void aDoorwayIsRecordedOnce() {
        room.addDoorway(new Position(4, 1));
        room.addDoorway(new Position(4, 1));
        room.addDoorway(new Position(7, 3));

        assertEquals(List.of(new Position(4, 1), new Position(7, 3)), room.doorways());
    }

    @Test
    void theDoorwayListCannotBeChangedFromOutside() {
        assertThrows(UnsupportedOperationException.class, () -> room.doorways().add(new Position(4, 1)));
    }

    /** A dead end has exactly one opening, and it is a proper doorway. */
    @ParameterizedTest
    @CsvSource({"1, 1, true", "2, 1, false", "1, 0, false", "0, 0, false", "2, 2, false"})
    void aDeadEndHasOneWayInThroughADoorway(int openings, int doorways, boolean deadEnd) {
        room.setOpenings(openings);
        for (int i = 0; i < doorways; i++) {
            room.addDoorway(new Position(3 + i, 1));
        }

        assertEquals(deadEnd, room.isDeadEnd());
    }

    @Test
    void connectionsAreKeptInOrderWithoutRepeats() {
        room.connectTo(5);
        room.connectTo(2);
        room.connectTo(5);

        assertEquals(List.of(2, 5), List.copyOf(room.connections()));
        assertThrows(UnsupportedOperationException.class, () -> room.connections().add(9));
    }

    @Test
    void roleAndTypeCanBeSet() {
        room.setRole(Room.Role.VAULT);
        room.setType(RoomType.SHRINE);

        assertEquals(Room.Role.VAULT, room.role());
        assertEquals(RoomType.SHRINE, room.type());
        assertTrue(room.toString().endsWith("VAULT/SHRINE]"));
    }

    @Test
    void theDescriptionGivesIdBoundsRoleAndType() {
        assertEquals("Room#0[3,2 4x3 ORDINARY/PLAIN]", room.toString());
    }
}
