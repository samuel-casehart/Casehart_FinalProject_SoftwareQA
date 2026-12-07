package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.util.WeightedTable;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.FloorParser;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link MonsterPopulator}: how many monsters a floor starts with, which kinds, where,
 * and whether they sleep. Every roll is scripted.
 *
 * <p>Depth 1's table totals 22: giant rat 0-9, off-by-one goblin 10-21. Depth 2's totals 46 and
 * has the null-pointer imp, a pack monster, at 10-17. On the test floor monsters can start on 29
 * tiles: room 1 (9,1)-(13,3) row by row, then room 2 (17,1)-(21,3) without the stairs down.
 */
class MonsterPopulatorTest {

    private final MonsterPopulator populator = new MonsterPopulator();

    /** "TYPE@x,y:asleep" for each monster, to compare whole lists at once. */
    private static List<String> describe(List<Monster> monsters) {
        List<String> result = new ArrayList<>();
        for (Monster m : monsters) {
            result.add(m.type() + "@" + m.position().x() + "," + m.position().y() + (m.isAsleep() ? ":asleep" : ""));
        }
        return result;
    }

    private static int[] rolls(int[]... parts) {
        return java.util.Arrays.stream(parts).flatMapToInt(java.util.Arrays::stream).toArray();
    }

    @ParameterizedTest
    @CsvSource({"1, 4", "2, 5", "9, 12"})
    void deeperFloorsHaveMoreGroups(int depth, int groups) {
        assertEquals(groups, MonsterPopulator.groupCount(depth));
    }

    @Test
    void eachDepthHasItsOwnMonsters() {
        WeightedTable<MonsterType> first = MonsterPopulator.tableFor(1);
        WeightedTable<MonsterType> second = MonsterPopulator.tableFor(2);

        assertEquals(List.of(MonsterType.GIANT_RAT, MonsterType.OFF_BY_ONE_GOBLIN), first.items());
        assertEquals(22, first.totalWeight());
        assertEquals(List.of(MonsterType.GIANT_RAT, MonsterType.NULL_POINTER_IMP, MonsterType.OFF_BY_ONE_GOBLIN,
                MonsterType.SYNTAX_ERROR_SPRITE, MonsterType.MEMORY_LEAK_OOZE), second.items());
        assertEquals(8, second.weightOf(MonsterType.NULL_POINTER_IMP));
        assertEquals(46, second.totalWeight());
        assertEquals(List.of(), MonsterPopulator.tableFor(0).items());
    }

    @Test
    void eachGroupGetsAKindASpotAndMaybeSleep() {
        Floor floor = PopulationFloors.threeRooms(1);
        ScriptedRng rng = new ScriptedRng(
                0,              // no extra group: 4
                0, 0, 54,       // a rat on the first spot, asleep (54 is under 55)
                21, 28, 55,     // a goblin on the last spot, awake
                0, 0, 1, 0,     // a rat: the first spot is taken, so it picks again
                0, 14, 99);     // a rat at the end of room 1, awake

        List<Monster> monsters = populator.populate(floor, rng);

        assertEquals(List.of("GIANT_RAT@9,1:asleep", "OFF_BY_ONE_GOBLIN@21,3", "GIANT_RAT@10,1:asleep",
                "GIANT_RAT@13,3"), describe(monsters));
        assertEquals(List.of(2, 22, 29, 100, 22, 29, 100, 22, 29, 29, 100, 22, 29, 100), rng.bounds());
    }

    @Test
    void anExtraGroupIsAddedOnAHighRoll() {
        Floor floor = PopulationFloors.threeRooms(1);
        int[] group = {0, 0, 0};
        ScriptedRng rng = new ScriptedRng(rolls(new int[] {1}, group, new int[] {0, 1, 0}, new int[] {0, 2, 0},
                new int[] {0, 3, 0}, new int[] {0, 4, 0}));

        assertEquals(5, populator.populate(floor, rng).size());
    }

    /** Difficulty may remove groups, but never all of them. */
    @Test
    void thereIsAlwaysAtLeastOneGroup() {
        Floor floor = PopulationFloors.threeRooms(1);
        ScriptedRng rng = new ScriptedRng(0, 0, 0, 0);

        assertEquals(List.of("GIANT_RAT@9,1:asleep"), describe(populator.populate(floor, rng, -100)));
        assertEquals(0, rng.remaining());
    }

    @Test
    void harderDifficultiesAddGroups() {
        Floor floor = PopulationFloors.threeRooms(1);
        int[] script = rolls(new int[] {0}, IntStream.range(0, 6).flatMap(i -> IntStream.of(0, i, 0)).toArray());

        assertEquals(6, populator.populate(floor, new ScriptedRng(script), 2).size());
    }

    /** A pack monster brings one or two of its kind onto neighbouring free spots, sharing its sleep. */
    @ParameterizedTest
    @CsvSource({"1, 'NULL_POINTER_IMP@13,2:asleep, NULL_POINTER_IMP@13,1:asleep, NULL_POINTER_IMP@13,3:asleep'",
        "0, 'NULL_POINTER_IMP@13,2:asleep, NULL_POINTER_IMP@13,1:asleep'"})
    void aPackArrivesTogether(int extraRoll, String expected) {
        Floor floor = PopulationFloors.threeRooms(2);
        // one group; an imp at (13,2), asleep; then the pack size. North of it is a spot, the
        // tiles east of it are wall or corridor, and south of it is a spot.
        ScriptedRng rng = new ScriptedRng(0, 10, 9, 0, extraRoll);

        List<Monster> monsters = populator.populate(floor, rng, -100);

        assertEquals(List.of(expected.split(", ")), describe(monsters));
        assertEquals(List.of(2, 46, 29, 100, 2), rng.bounds());
    }

    /**
     * Monsters start in ordinary and exit rooms only, never on stairs or solid tiles. The number
     * of spots shows in the bound of the spot roll.
     */
    @ParameterizedTest
    @CsvSource({"EXIT, 29", "ORDINARY, 30", "VAULT, 15", "HIDDEN, 15", "ENTRANCE, 15"})
    void monstersStartOnlyInOrdinaryAndExitRooms(Room.Role third, int spots) {
        Floor floor = PopulationFloors.threeRooms(1, Room.Role.ENTRANCE, Room.Role.ORDINARY, third);
        ScriptedRng rng = new ScriptedRng(0, 0, 0, 0);

        populator.populate(floor, rng, -100);

        assertEquals(List.of(2, 22, spots, 100), rng.bounds());
    }

    @Test
    void monstersNeverStartOnStairsOrPillars() {
        Floor floor = PopulationFloors.threeRooms(1);
        floor.setTerrain(new Position(9, 1), Terrain.PILLAR);
        floor.setTerrain(new Position(11, 2), Terrain.STAIRS_UP);
        floor.setTerrain(new Position(10, 1), Terrain.WATER);
        ScriptedRng rng = new ScriptedRng(0, 0, 0, 0);

        List<Monster> monsters = populator.populate(floor, rng, -100);

        assertEquals(List.of("GIANT_RAT@10,1:asleep"), describe(monsters)); // water is fine
        assertEquals(27, rng.bounds().get(2));
    }

    /** A monster may start 7 tiles from the arrival point, not 6. */
    @Test
    void noMonsterStartsWithinSixTilesOfTheArrivalPoint() {
        Floor floor = FloorParser.parse("Test", 1, "##########", "#<.......#", "##########");
        floor.addRoom(new Room(0, 1, 1, 8, 1));
        ScriptedRng rng = new ScriptedRng(0, 0, 0, 0);

        List<Monster> monsters = populator.populate(floor, rng);

        // four groups were due, but there is only one spot
        assertEquals(List.of("GIANT_RAT@8,1:asleep"), describe(monsters));
        assertEquals(List.of(2, 22, 1, 100), rng.bounds());
    }

    /** After 50 picks of taken spots, the first free spot is used. */
    @Test
    void aCrowdedFloorFallsBackToTheFirstFreeSpot() {
        Floor floor = FloorParser.parse("Test", 1, "###########", "#<........#", "###########");
        floor.addRoom(new Room(0, 1, 1, 9, 1));
        ScriptedRng rng = new ScriptedRng(rolls(new int[] {0, 0, 0, 0, 0}, new int[50], new int[] {0}));

        List<Monster> monsters = populator.populate(floor, rng, -2);

        assertEquals(List.of("GIANT_RAT@8,1:asleep", "GIANT_RAT@9,1:asleep"), describe(monsters));
        assertEquals(0, rng.remaining());
    }

    @Test
    void aFloorWithNoMonsterKindsOrNoRoomStaysEmpty() {
        ScriptedRng rng = new ScriptedRng();

        assertEquals(List.of(), populator.populate(PopulationFloors.threeRooms(0), rng));
        assertEquals(List.of(), populator.populate(
                PopulationFloors.threeRooms(1, Room.Role.ENTRANCE, Room.Role.VAULT, Room.Role.HIDDEN), rng));
        assertEquals(List.of(), rng.bounds());
    }
}
