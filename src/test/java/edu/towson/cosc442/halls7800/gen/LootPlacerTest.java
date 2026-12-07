package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.engine.FloorContents;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.util.ConstantRng;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link LootPlacer}: how much loot a floor gets and where it goes.
 *
 * <p>Item generation makes many rolls, so these tests use {@link ConstantRng}: every roll is the
 * lowest possible (the first open tile, the fewest items) or the highest (the last tile, the
 * most). On the test floor, ordinary loot can land on 43 tiles: the three rooms except the two
 * staircases. The first is (1,1) and the last (21,3).
 */
class LootPlacerTest {

    private final LootPlacer placer = new LootPlacer();
    private final FloorContents contents = new FloorContents();

    private List<Position> pileSpots() {
        return List.copyOf(contents.piles().keySet());
    }

    private long count(Class<? extends Item> kind) {
        return contents.piles().values().stream().flatMap(List::stream).filter(kind::isInstance).count();
    }

    private List<Item> at(int x, int y) {
        return contents.itemsAt(new Position(x, y));
    }

    @ParameterizedTest
    @CsvSource({"0, 3", "1, 3", "2, 4", "9, 7"})
    void deeperFloorsHaveMoreLoot(int depth, int items) {
        assertEquals(items, LootPlacer.itemCount(depth));
    }

    /** Fewest: 3 items, 2 gold piles and the page, all on the first open tile: 6 picks from 43. */
    @Test
    void theFewestItemsAllGoOnTheFirstOpenTile() {
        Floor floor = PopulationFloors.threeRooms(1);
        ConstantRng rng = ConstantRng.lowest();

        placer.place(floor, contents, rng);

        assertEquals(List.of(new Position(1, 1)), pileSpots());
        assertEquals(6, rng.rollsWithBound(43));
        assertEquals(1, count(QuestItem.class));
        assertEquals(1, count(Gold.class)); // the two piles stack into one
        assertEquals(0, count(KeyItem.class));
    }

    /** Most: 3 + 2 items, 2 + 2 gold piles and the page: 10 picks from 43, all on the last tile. */
    @Test
    void theMostItemsAllGoOnTheLastOpenTile() {
        Floor floor = PopulationFloors.threeRooms(1);
        ConstantRng rng = ConstantRng.highest();

        placer.place(floor, contents, rng);

        assertEquals(List.of(new Position(21, 3)), pileSpots());
        assertEquals(10, rng.rollsWithBound(43));
    }

    /** Loot never lands on a pillar; water is fine. */
    @Test
    void lootLandsOnlyOnTilesThatCanBeWalked() {
        Floor floor = PopulationFloors.threeRooms(1);
        floor.setTerrain(new Position(1, 1), Terrain.PILLAR);
        floor.setTerrain(new Position(2, 1), Terrain.WATER);
        ConstantRng rng = ConstantRng.lowest();

        placer.place(floor, contents, rng);

        assertEquals(List.of(new Position(2, 1)), pileSpots());
        assertEquals(6, rng.rollsWithBound(42));
    }

    /**
     * A vault gets its own items and gold on its own tiles, and the floor gets the vault's key
     * among the ordinary loot (29 open tiles: rooms 0 and 1 without the stairs up).
     */
    @Test
    void aVaultHoldsTreasureAndItsKeyLiesOutside() {
        Floor floor = PopulationFloors.threeRooms(1, Room.Role.ENTRANCE, Room.Role.ORDINARY, Room.Role.VAULT);
        ConstantRng rng = ConstantRng.lowest();

        placer.place(floor, contents, rng);

        assertEquals(List.of(new Position(17, 1), new Position(1, 1)), pileSpots());
        assertEquals(1, at(17, 1).stream().filter(Gold.class::isInstance).count());
        assertEquals(0, at(17, 1).stream().filter(KeyItem.class::isInstance).count());
        List<Item> keys = at(1, 1).stream().filter(KeyItem.class::isInstance).toList();
        assertEquals(1, keys.size());
        assertEquals(1, ((KeyItem) keys.get(0)).depth());
        assertEquals(7, rng.rollsWithBound(29)); // 3 items, 2 gold, the key, the page
    }

    @Test
    void aHiddenRoomHoldsAnItemAndGoldButNeedsNoKey() {
        Floor floor = PopulationFloors.threeRooms(1, Room.Role.ENTRANCE, Room.Role.ORDINARY, Room.Role.HIDDEN);
        ConstantRng rng = ConstantRng.highest();

        placer.place(floor, contents, rng);

        assertEquals(List.of(new Position(21, 3), new Position(13, 3)), pileSpots());
        assertEquals(1, at(21, 3).stream().filter(Gold.class::isInstance).count());
        assertEquals(0, count(KeyItem.class));
        assertEquals(10, rng.rollsWithBound(29));
    }

    /** With nowhere for ordinary loot, only the vaults are filled: no loose items, no key. */
    @Test
    void aFloorOfVaultsGetsOnlyVaultTreasure() {
        Floor floor = PopulationFloors.threeRooms(1, Room.Role.VAULT, Room.Role.VAULT, Room.Role.VAULT);

        placer.place(floor, contents, ConstantRng.lowest());

        // the first walkable tile of each vault; the stairs up count as walkable
        assertEquals(List.of(new Position(1, 1), new Position(9, 1), new Position(17, 1)), pileSpots());
        assertEquals(0, count(KeyItem.class));
        assertEquals(0, count(QuestItem.class));
    }

    /** A vault with no walkable tile gets its treasure in the middle. */
    @Test
    void aBlockedVaultGetsItsTreasureInTheMiddle() {
        Floor floor = PopulationFloors.threeRooms(1, Room.Role.ENTRANCE, Room.Role.VAULT, Room.Role.ORDINARY);
        floor.rooms().get(1).interior().forEach(p -> floor.setTerrain(p, Terrain.PILLAR));

        placer.place(floor, contents, ConstantRng.lowest());

        assertEquals(List.of(new Position(11, 2), new Position(1, 1)), pileSpots());
    }

    /** One requirements page lies on each of the first three floors. */
    @ParameterizedTest
    @CsvSource({"0, 0", "1, 1", "3, 1", "4, 0"})
    void theFirstThreeFloorsEachHaveARequirementsPage(int depth, long pages) {
        Floor floor = PopulationFloors.threeRooms(depth);

        placer.place(floor, contents, ConstantRng.lowest());

        assertEquals(pages, count(QuestItem.class));
        if (pages > 0) {
            QuestItem page = (QuestItem) at(1, 1).stream().filter(QuestItem.class::isInstance).findFirst().orElseThrow();
            assertEquals(QuestItem.Kind.REQUIREMENTS_PAGE, page.kind());
            assertEquals(1, page.quantity());
        }
    }
}
