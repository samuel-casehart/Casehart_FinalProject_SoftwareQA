package edu.towson.cosc442.halls7800.gen;

import java.util.List;

/**
 * Hand-drawn floor layouts. Symbols are those of
 * {@link edu.towson.cosc442.halls7800.world.Terrain}; {@code @} marks the arrival point.
 *
 * <p>The layouts are unmodifiable lists, one string per row, so no code can change a floor for
 * later games in the same process.
 */
public final class FixedLayouts {

    /**
     * The Atrium of 7800: the hub at depth 0. The adventurer starts here, the up staircase at the
     * bottom leads back to the surface, and the down staircase in the east alcove leads into the
     * Halls. The side rooms are reserved for the hub's residents.
     */
    public static final List<String> ATRIUM = List.of(
        "#########################################",
        "#.......#...........................#...#",
        "#.......#..O.....O.....O.....O......#...#",
        "#.......+...........................+...#",
        "#.......#...........................#...#",
        "#########..O.....O.....O.....O......#####",
        "#.......#...........................#...#",
        "#.......#...........____............+.>.#",
        "#.......+...........____............#...#",
        "#.......#...........................#####",
        "#########..O.....O.....O.....O......#...#",
        "#.......#...........................#...#",
        "#.......+...........................+...#",
        "#.......#..O.....O.....O.....O......#...#",
        "#.......#.................@.........#...#",
        "######################<##################"
    );

    /**
     * The Sanctum at the bottom of the Halls: a pillared hall edged by chasms, with the Diploma's
     * altar in the north alcove. There is no down staircase.
     */
    public static final List<String> SANCTUM = List.of(
        "#######################################",
        "################..._...################",
        "################.......################",
        "################.......################",
        "#::.................................::#",
        "#::...O.......O.......O.......O.....::#",
        "#::.................................::#",
        "#::.................................::#",
        "#::.................................::#",
        "#::...O.......O.......O.......O.....::#",
        "#::.................................::#",
        "#::.................................::#",
        "#::.................................::#",
        "#::...O.......O.......O.......O.....::#",
        "#::.................................::#",
        "################.......################",
        "################...<...################",
        "#######################################"
    );

    /**
     * Orientation: the tutorial floor. Five rooms in a row teach movement, doors, items, combat,
     * traps and searching (the last room is behind a secret door), ending at a down staircase.
     */
    public static final List<String> ORIENTATION = List.of(
        "####################################################",
        "#.........#..........#..........#...........#......#",
        "#.........#..........#..........#...........#......#",
        "#.........#..........#..........#...........#......#",
        "#..@......+..........+..........+.........>.S......#",
        "#.........#..........#..........#...........#......#",
        "#.........#..........#..........#...........#......#",
        "#.........#..........#..........#...........#......#",
        "####################################################"
    );

    private FixedLayouts() {
    }
}
