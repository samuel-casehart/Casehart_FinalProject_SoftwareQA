package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.AsciiRenderer;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Zone;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link DungeonGenerator} as a whole.
 *
 * <ul>
 *   <li><b>Golden master:</b> fixed seeds must keep producing exactly the same floors. Saves are
 *       replayed from the seed, so any change to generation breaks them. If one of these tests
 *       fails, generation changed: that is only acceptable as a deliberate, documented change.</li>
 *   <li><b>Properties:</b> every floor from many seeds at every generated depth is playable and
 *       follows the generator's rules.</li>
 * </ul>
 */
class DungeonGeneratorTest {

    /** Seeds for the property tests: 40 per depth, 360 floors in all. */
    private static final int SEEDS_PER_DEPTH = 40;

    /** Layout symbols, the rooms (with roles, types and connections) and the stairs, hashed. */
    static String fingerprint(Floor floor) {
        StringBuilder text = new StringBuilder(String.join("\n", CorridorCarverTest.rows(floor)));
        for (Room room : floor.rooms()) {
            text.append('\n').append(room).append(room.connections()).append(room.doorways());
        }
        text.append('\n').append(floor.entrance()).append(floor.exit());
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // --- golden master ---

    @Test
    void sameSeedProducesSameFloor() {
        Floor first = new DungeonGenerator().generate(3, 12345L, true);
        Floor second = new DungeonGenerator().generate(3, 12345L, true);

        assertEquals(AsciiRenderer.render(first, null, false), AsciiRenderer.render(second, null, false));
    }

    /** The first floor of seed 12345, in full. */
    @Test
    void seed12345StillProducesTheSameFirstFloor() {
        DungeonGenerator generator = new DungeonGenerator();

        Floor floor = generator.generate(1, 12345L, true);

        assertEquals(GOLDEN_12345, String.join("\n", CorridorCarverTest.rows(floor)));
        assertEquals(List.of(
                "Room#0[17,17 8x6 ORDINARY/PLAIN][3, 5]",
                "Room#1[36,5 9x5 ORDINARY/FLOODED][3, 4, 6]",
                "Room#2[5,3 6x4 EXIT/PLAIN][5]",
                "Room#3[23,9 5x4 ORDINARY/PLAIN][0, 1]",
                "Room#4[36,16 6x6 ORDINARY/SHRINE][1, 6]",
                "Room#5[6,11 6x6 ORDINARY/PLAIN][0, 2]",
                "Room#6[46,17 8x6 ENTRANCE/PLAIN][1, 4]"),
                floor.rooms().stream().map(r -> r.toString() + r.connections()).toList());
        assertEquals(new Position(51, 18), floor.entrance());
        assertEquals(new Position(6, 6), floor.exit());
        assertEquals(1, generator.lastAttempts());
        assertFalse(generator.lastUsedFallback());
    }

    private static final String GOLDEN_12345 = String.join("\n",
            "########################################################",
            "########################################################",
            "########################################################",
            "#####......#############################################",
            "#####......#############################################",
            "#####......#########################.........###########",
            "#####.>....#########################.~~~~~~~.###########",
            "########+################..........+.~~~~~~~.+....######",
            "########.################.##########.~~~~~~~.####.######",
            "########.##############.....########.........####.######",
            "########.##############.....##########+##########.######",
            "######......###########.....##########.##########.######",
            "######......###########.....##########.##########.######",
            "######......+........####+############.##########.######",
            "######......########.####.############.##########.######",
            "######......########.####.############.##########.######",
            "######......########+####.##########O....O#######+######",
            "#################.........##########......####........##",
            "#################.........##########.._......+.....<..##",
            "#################.........##########......####........##",
            "#################........###########......####........##",
            "#################........###########O....O####........##",
            "#################........#####################........##",
            "########################################################",
            "########################################################",
            "########################################################",
            "########################################################",
            "########################################################",
            "########################################################",
            "########################################################",
            "########################################################",
            "########################################################");

    /**
     * Three seeds in each zone, and the last generated floor without an exit (the boss floor
     * follows it). Within a zone the layout depends only on the seed; depth changes the name.
     */
    @ParameterizedTest
    @CsvSource({
        "1, 1, true, b16a88cead40d9bb", "1, 42, true, a42cd4ab81d3ec87", "1, 7800, true, cf6b9ae283982d10",
        "3, 42, true, a42cd4ab81d3ec87",
        "4, 1, true, f80f8b19205e47ee", "4, 42, true, 08007d58f8bbc59d", "4, 7800, true, 98bda9c099aa63cd",
        "7, 1, true, f199b9277764b82d", "7, 42, true, 3cf681ffabbf7c71", "7, 7800, true, 6155ce4ff88fa6fb",
        "9, 1, false, 9dc8c4c00100c962", "9, 42, false, 76dbd9978a3a8caa", "9, 7800, false, d00c77d45cb2e955",
    })
    void fixedSeedsStillProduceTheSameFloors(int depth, long seed, boolean needsExit, String expected) {
        assertEquals(expected, fingerprint(new DungeonGenerator().generate(depth, seed, needsExit)));
    }

    // --- properties of every generated floor ---

    /** A generated floor with the seed and depth it came from, for failure messages. */
    private record Sample(int depth, long seed, Floor floor, int attempts, boolean fallback) {
        @Override
        public String toString() {
            return "depth " + depth + ", seed " + seed;
        }
    }

    private static List<Sample> samples;

    /** Every generated depth with {@link #SEEDS_PER_DEPTH} seeds each, generated once. */
    private static synchronized List<Sample> samples() {
        if (samples == null) {
            List<Sample> all = new ArrayList<>();
            for (int depth = 1; depth <= 9; depth++) {
                for (long i = 1; i <= SEEDS_PER_DEPTH; i++) {
                    long seed = i * 7919L;
                    DungeonGenerator generator = new DungeonGenerator();
                    Floor floor = generator.generate(depth, seed, true);
                    all.add(new Sample(depth, seed, floor, generator.lastAttempts(), generator.lastUsedFallback()));
                }
            }
            samples = List.copyOf(all);
        }
        return samples;
    }

    @Test
    void everyFloorIsPlayable() {
        for (Sample sample : samples()) {
            assertEquals(List.of(), new FloorValidator().validate(sample.floor(), true), sample::toString);
            assertFalse(sample.fallback(), sample::toString);
            assertTrue(sample.attempts() >= 1 && sample.attempts() <= DungeonGenerator.MAX_ATTEMPTS, sample::toString);
        }
    }

    @Test
    void everyFloorHasOneStaircaseEachWayInItsRoom() {
        for (Sample sample : samples()) {
            Floor floor = sample.floor();
            assertEquals(List.of(floor.entrance()), floor.positionsOf(Terrain.STAIRS_UP), sample::toString);
            assertEquals(List.of(floor.exit()), floor.positionsOf(Terrain.STAIRS_DOWN), sample::toString);
            assertEquals(floor.roomWithRole(Room.Role.ENTRANCE), floor.roomAt(floor.entrance()), sample::toString);
            assertEquals(floor.roomWithRole(Room.Role.EXIT), floor.roomAt(floor.exit()), sample::toString);
        }
    }

    @Test
    void roomsFollowTheZonesRulesAndKeepTheirDistance() {
        for (Sample sample : samples()) {
            assertRoomRules(sample.floor(), Zone.forDepth(sample.depth()));
        }
    }

    private static void assertRoomRules(Floor floor, Zone zone) {
        List<Room> rooms = floor.rooms();

        assertTrue(rooms.size() >= DungeonGenerator.MIN_ROOMS && rooms.size() <= zone.maxRooms(), rooms::toString);
        assertEquals(zone.width(), floor.width());
        assertEquals(zone.height(), floor.height());
        for (int i = 0; i < rooms.size(); i++) {
            Room room = rooms.get(i);
            assertEquals(i, room.id());
            assertTrue(room.width() >= zone.minRoomWidth() && room.width() <= zone.maxRoomWidth(), room::toString);
            assertTrue(room.height() >= zone.minRoomHeight() && room.height() <= zone.maxRoomHeight(), room::toString);
            assertTrue(room.left() >= 2 && room.top() >= 2, room::toString);
            assertTrue(room.right() <= floor.width() - 3 && room.bottom() <= floor.height() - 3, room::toString);
            for (int j = i + 1; j < rooms.size(); j++) {
                assertFalse(room.intersects(rooms.get(j), RoomPlacer.ROOM_MARGIN), room + " / " + rooms.get(j));
            }
        }
    }

    /** The corridors form one connected network, and each connection is recorded on both ends. */
    @Test
    void everyRoomIsJoinedToTheOthers() {
        for (Sample sample : samples()) {
            assertConnected(sample.floor().rooms());
        }
    }

    private static void assertConnected(List<Room> rooms) {
        Set<Integer> reached = new HashSet<>(Set.of(0));
        Deque<Integer> toVisit = new ArrayDeque<>(List.of(0));
        while (!toVisit.isEmpty()) {
            Room room = rooms.get(toVisit.poll());
            for (int other : room.connections()) {
                assertTrue(rooms.get(other).connections().contains(room.id()));
                if (reached.add(other)) {
                    toVisit.add(other);
                }
            }
        }
        assertEquals(rooms.size(), reached.size());
    }

    /** Locked and secret doors lead only into vaults and hidden rooms, one of each at most. */
    @Test
    void lockedAndSecretDoorsGuardVaultsAndHiddenRooms() {
        int vaults = 0;
        int hidden = 0;
        for (Sample sample : samples()) {
            vaults += assertSpecialRoom(sample.floor(), Room.Role.VAULT, Terrain.DOOR_LOCKED);
            hidden += assertSpecialRoom(sample.floor(), Room.Role.HIDDEN, Terrain.SECRET_DOOR);
        }
        // the samples include both kinds, so the checks above are not vacuous
        assertTrue(vaults > 0 && hidden > 0, vaults + " vaults, " + hidden + " hidden rooms");
    }

    private static int assertSpecialRoom(Floor floor, Room.Role role, Terrain door) {
        List<Room> special = floor.rooms().stream().filter(r -> r.role() == role).toList();
        List<Position> doors = floor.positionsOf(door);
        assertTrue(special.size() <= 1);
        assertEquals(special.size(), doors.size());
        for (Room room : special) {
            assertEquals(List.of(doors.get(0)), room.doorways());
            assertEquals(1, room.openings());
        }
        return special.size();
    }

    @ParameterizedTest
    @CsvSource({"3, 5", "6, 11", "9, 17"})
    void aFloorWithoutAnExitHasNoDownStairs(int depth, long seed) {
        Floor floor = new DungeonGenerator().generate(depth, seed, false);

        assertNull(floor.exit());
        assertEquals(0, floor.count(Terrain.STAIRS_DOWN));
        assertNull(floor.roomWithRole(Room.Role.EXIT));
        assertEquals(List.of(), new FloorValidator().validate(floor, false));
    }

    @Test
    void aFloorIsNamedForItsDepth() {
        Floor floor = new DungeonGenerator().generate(5, 1L, true);

        assertEquals(5, floor.depth());
        assertEquals(Zone.CLOCKWORK_STACKS.floorName(5), floor.name());
    }

    @ParameterizedTest
    @CsvSource({"0, ATRIUM", "10, SANCTUM"})
    void handDrawnZonesAreNotGenerated(int depth, Zone zone) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new DungeonGenerator().generate(depth, 1L, true));

        assertEquals(zone + " floors are hand-drawn, not generated", e.getMessage());
    }
}
