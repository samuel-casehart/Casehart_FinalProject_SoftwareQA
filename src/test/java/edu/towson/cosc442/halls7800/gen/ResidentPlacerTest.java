package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.FloorContents;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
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
 * Tests for {@link ResidentPlacer}: the Atrium's residents, the zone bosses, Warden Deng and the
 * Hollow Registrar. On the test floor the stairs down are at (20,2) in room 2 and the stairs up
 * at (2,2) in room 0.
 */
class ResidentPlacerTest {

    private final FloorContents contents = new FloorContents();

    private static String describe(Npc npc) {
        return npc.role() + "@" + npc.position().x() + "," + npc.position().y();
    }

    @Test
    void theAtriumResidentsStandInTheirRooms() {
        ResidentPlacer.placeAtriumResidents(contents);

        assertEquals(List.of("ARCHIVIST@22,6", "TINKERER@4,7", "LOREMASTER@4,2", "SCRIBE@38,2",
                "TIGER_STATUE@4,12", "NOTICE_BOARD@38,12", "LOCKSMITH@39,10", "ZOMBIE_KID@2,14"),
                contents.npcs().stream().map(ResidentPlacerTest::describe).toList());
        assertEquals(List.of(), contents.monsters());
    }

    /** Every resident stands on an open tile of the Atrium as drawn. */
    @Test
    void theAtriumResidentsMatchTheAtriumLayout() {
        Floor atrium = FloorParser.parse("Atrium", 0, FixedLayouts.ATRIUM.toArray(String[]::new));

        ResidentPlacer.placeAtriumResidents(contents);

        for (Npc npc : contents.npcs()) {
            assertTrue(atrium.isPassable(npc.position()), npc::toString);
        }
    }

    @ParameterizedTest
    @CsvSource({"3, SPAGHETTI_HYDRA", "6, DEADLOCK_COLOSSUS", "9, ZERO_DAY_WYRM"})
    void eachZoneEndsWithItsBoss(int depth, MonsterType boss) {
        assertEquals(boss, ResidentPlacer.bossFor(depth));
    }

    @ParameterizedTest
    @CsvSource({"0", "1", "2", "4", "5", "7", "8", "10"})
    void otherFloorsHaveNoBoss(int depth) {
        assertNull(ResidentPlacer.bossFor(depth));
    }

    /** The boss sleeps on the free floor tile nearest the stairs down: the first of eight at distance 1. */
    @Test
    void theBossGuardsTheStairsDown() {
        Floor floor = PopulationFloors.threeRooms(3);

        ResidentPlacer.placeZoneBoss(floor, contents);

        assertEquals(1, contents.monsters().size());
        Monster boss = contents.monsters().get(0);
        assertEquals(MonsterType.SPAGHETTI_HYDRA, boss.type());
        assertEquals(new Position(19, 1), boss.position());
        assertTrue(boss.isAsleep());
    }

    /** Taken tiles and anything but plain floor are passed over. */
    @Test
    void theBossTakesTheNearestFreePlainFloor() {
        Floor floor = PopulationFloors.threeRooms(6);
        contents.addMonster(new Monster(MonsterType.GIANT_RAT, new Position(19, 1), false));
        contents.addNpc(new Npc(Npc.Role.SIGN, new Position(20, 1), "sign"));
        floor.setTerrain(new Position(21, 1), Terrain.WATER);

        ResidentPlacer.placeZoneBoss(floor, contents);

        assertEquals(new Position(19, 2), contents.monsters().get(1).position());
        assertEquals(MonsterType.DEADLOCK_COLOSSUS, contents.monsters().get(1).type());
    }

    @Test
    void aFarTileIsUsedWhenTheNearOnesAreTaken() {
        Floor floor = PopulationFloors.threeRooms(9);
        floor.rooms().get(2).interior().forEach(p -> {
            if (p.distanceTo(new Position(20, 2)) == 1) {
                floor.setTerrain(p, Terrain.RUBBLE);
            }
        });

        ResidentPlacer.placeZoneBoss(floor, contents);

        assertEquals(new Position(18, 1), contents.monsters().get(0).position());
    }

    @Test
    void noBossWhereTheDepthHasNoneOrThereIsNoExitRoom() {
        ResidentPlacer.placeZoneBoss(PopulationFloors.threeRooms(2), contents);
        ResidentPlacer.placeZoneBoss(
                PopulationFloors.threeRooms(3, Room.Role.ENTRANCE, Room.Role.ORDINARY, Room.Role.ORDINARY), contents);

        assertEquals(List.of(), contents.monsters());
    }

    @Test
    void noBossWhenTheExitRoomIsFull() {
        Floor floor = PopulationFloors.threeRooms(3);
        floor.rooms().get(2).interior().forEach(p -> {
            if (floor.terrainAt(p) == Terrain.FLOOR) {
                floor.setTerrain(p, Terrain.WATER);
            }
        });

        ResidentPlacer.placeZoneBoss(floor, contents);

        assertEquals(List.of(), contents.monsters());
    }

    @Test
    void theWardenWaitsBesideTheArrivalPoint() {
        Floor floor = PopulationFloors.threeRooms(4);

        ResidentPlacer.placeWarden(floor, contents);

        assertEquals(List.of("WARDEN@1,1"), contents.npcs().stream().map(ResidentPlacerTest::describe).toList());
    }

    @Test
    void noWardenWithoutAnEntranceRoomOrASpareTile() {
        ResidentPlacer.placeWarden(
                PopulationFloors.threeRooms(4, Room.Role.ORDINARY, Room.Role.ORDINARY, Room.Role.EXIT), contents);
        Floor tiny = FloorParser.parse("Test", 4, "###", "#<#", "###");
        Room room = new Room(0, 1, 1, 1, 1);
        room.setRole(Room.Role.ENTRANCE);
        tiny.addRoom(room);
        ResidentPlacer.placeWarden(tiny, contents);

        assertEquals(List.of(), contents.npcs());
    }

    @Test
    void theRegistrarSitsInTheMiddleOfTheHall() {
        Floor floor = FloorParser.parse("Sanctum", 10, "#######", "#.....#", "#..<..#", "#.....#", "#######");
        floor.setTerrain(new Position(3, 2), Terrain.FLOOR);

        ResidentPlacer.placeRegistrar(floor, contents);

        Monster registrar = contents.monsters().get(0);
        assertEquals(MonsterType.HOLLOW_REGISTRAR, registrar.type());
        assertEquals(new Position(3, 2), registrar.position());
        assertTrue(registrar.isAsleep());
    }

    @Test
    void withTheMiddleBlockedTheRegistrarTakesTheFirstFloorTile() {
        Floor floor = FloorParser.parse("Sanctum", 10, "#######", "#<....#", "#..O..#", "#.....#", "#######");

        ResidentPlacer.placeRegistrar(floor, contents);

        assertEquals(new Position(2, 1), contents.monsters().get(0).position());
    }
}
