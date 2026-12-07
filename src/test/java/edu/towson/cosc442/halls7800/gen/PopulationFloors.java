package edu.towson.cosc442.halls7800.gen;

import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.FloorParser;
import edu.towson.cosc442.halls7800.world.Room;

/**
 * A small floor for the population tests: three 5 x 3 rooms in a row on rows 1-3, joined along
 * row 2 by open doorways and one-tile corridors.
 *
 * <pre>
 * #######################
 * #.....###.....###.....#
 * #.<.................>.#   (the exit '>' at (20,2) only when the third room is the exit)
 * #.....###.....###.....#
 * #######################
 * </pre>
 *
 * Room 0 is x 1-5 with the up stairs at (2,2), room 1 is x 9-13 and room 2 is x 17-21. The
 * corridor tiles (6,2) to (8,2) and (14,2) to (16,2) belong to no room.
 */
final class PopulationFloors {

    private PopulationFloors() {
    }

    static Floor threeRooms(int depth, Room.Role first, Room.Role second, Room.Role third) {
        boolean exit = third == Room.Role.EXIT;
        Floor floor = FloorParser.parse("Test", depth,
                "#######################",
                "#.....###.....###.....#",
                "#.<................." + (exit ? ">" : ".") + ".#",
                "#.....###.....###.....#",
                "#######################");
        Room[] rooms = {new Room(0, 1, 1, 5, 3), new Room(1, 9, 1, 5, 3), new Room(2, 17, 1, 5, 3)};
        Room.Role[] roles = {first, second, third};
        for (int i = 0; i < rooms.length; i++) {
            rooms[i].setRole(roles[i]);
            floor.addRoom(rooms[i]);
        }
        return floor;
    }

    /** The usual layout: entrance, an ordinary room, and the exit. */
    static Floor threeRooms(int depth) {
        return threeRooms(depth, Room.Role.ENTRANCE, Room.Role.ORDINARY, Room.Role.EXIT);
    }
}
