package edu.towson.cosc442.halls7800.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link Camera#origin}, which picks the first floor column (or row) drawn on screen
 * (Issue #45). The view is centered on the player, clamped so it never shows past the floor's
 * edge, and a floor smaller than the view is centered in it.
 */
class CameraTest {

    /** A floor 40 wide in a view 20 wide: the player is kept in the middle (column 10 of the view). */
    @ParameterizedTest
    @CsvSource({
        "20, 10",   // the middle of the floor
        "11, 1",    // one short of the left edge
        "10, 0",    // the view's left edge meets the floor's
        "3, 0",     // near the left edge: clamped
        "0, 0",
        "29, 19",   // one short of the right edge
        "30, 20",   // the view's right edge meets the floor's (20 + 20 = 40)
        "35, 20",   // near the right edge: clamped
        "39, 20",
    })
    void aLargeFloorFollowsThePlayerAndStopsAtTheEdges(int center, int origin) {
        assertEquals(origin, Camera.origin(center, 20, 40));
    }

    /** An odd-sized view puts the extra tile after the player. */
    @ParameterizedTest
    @CsvSource({"20, 10", "4, 0", "34, 19"})
    void anOddViewCentersTheSameWay(int center, int origin) {
        assertEquals(origin, Camera.origin(center, 21, 40));
    }

    /** A floor that fits is centered: a negative origin leaves empty columns before it. */
    @ParameterizedTest
    @CsvSource({
        "20, 20, 0",   // exactly fits
        "20, 10, -5",  // 10 spare columns, 5 on each side
        "20, 11, -4",  // 9 spare: the odd one goes after the floor
        "20, 1, -9",
    })
    void aFloorThatFitsIsCentered(int view, int floor, int origin) {
        assertEquals(origin, Camera.origin(0, view, floor));
        assertEquals(origin, Camera.origin(floor - 1, view, floor)); // wherever the player is
    }

    /** One tile wider than the view: the view can scroll by exactly one column. */
    @ParameterizedTest
    @CsvSource({"0, 0", "10, 0", "11, 1", "20, 1"})
    void aFloorOneWiderThanTheViewScrollsOneColumn(int center, int origin) {
        assertEquals(origin, Camera.origin(center, 20, 21));
    }
}
