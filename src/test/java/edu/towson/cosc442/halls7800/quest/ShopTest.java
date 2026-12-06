package edu.towson.cosc442.halls7800.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.EquippableItem;
import edu.towson.cosc442.halls7800.item.Food;
import edu.towson.cosc442.halls7800.item.Identification;
import edu.towson.cosc442.halls7800.item.Inventory;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.ItemGenerator;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.item.Wand;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.util.SplitMixRng;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Buying from and selling to Conover's shop (Issue #3, bug 2 in {@code BUGS.md}; selling, prices
 * and labels added as characterization tests for Issue #7).
 *
 * <p>The shop's fixed stock starts with two healing potions (slots 0 and 1), a scroll of
 * introspection (slot 3), 10 darts (slot 7), a weapon (slot 9) and a piece of armor (slot 10). A
 * healing potion costs 45 gold (value 30 at 150%).
 */
class ShopTest {

    private static final int HEALING = 0;
    private static final int INTROSPECTION = 3;
    private static final int DARTS = 7;
    private static final int WEAPON = 9;
    private static final int ARMOR = 10;
    private static final String PACK_FULL = "\"Your pack's full. Even I can't fit more in there.\"";

    private Shop shop;
    private Player player;
    private Identification id;

    @BeforeEach
    void setUp() {
        shop = new Shop(new ItemGenerator(), new SplitMixRng(7800L));
        player = new Player("Tester", new Position(1, 1));
        id = new Identification(new SplitMixRng(1L));
        player.addGold(500);
    }

    @Test
    void buyingWithRoomTakesTheGoldAndPutsTheItemInThePack() {
        String message = shop.buy(HEALING, player, id);

        assertEquals("You buy a potion of healing for 45 gold.", message);
        assertEquals(455, player.gold());
        assertEquals(1, player.inventory().size());
        assertEquals(Potion.Kind.HEALING, ((Potion) player.inventory().get(0)).kind());
        assertEquals(11, shop.stock().size());
    }

    @Test
    void buyingWithAFullPackKeepsTheGoldAndTheStock() {
        fillPack();
        Item armor = shop.stock().get(ARMOR);
        List<Item> packBefore = List.copyOf(player.inventory().items());

        String message = shop.buy(ARMOR, player, id);

        assertEquals(PACK_FULL, message);
        assertEquals(500, player.gold());
        assertEquals(12, shop.stock().size());
        assertSame(armor, shop.stock().get(ARMOR));
        assertEquals(packBefore, player.inventory().items());
    }

    @Test
    void refusedPurchaseDoesNotIdentifyTheItem() {
        fillPack();
        assertInstanceOf(Scroll.class, shop.stock().get(INTROSPECTION));
        assertFalse(id.isKnown(Scroll.Kind.INTROSPECTION));

        shop.buy(INTROSPECTION, player, id);

        assertFalse(id.isKnown(Scroll.Kind.INTROSPECTION), "the player learned the scroll without buying it");
    }

    /** The beta tester's note: a healing potion bought with a full pack joins the existing stack. */
    @Test
    void buyingWithAFullPackSucceedsWhenTheItemJoinsAStack() {
        player.inventory().add(new Potion(Potion.Kind.HEALING, 1));
        fillPack();

        String message = shop.buy(HEALING, player, id);

        assertEquals("You buy a potion of healing for 45 gold.", message);
        assertEquals(455, player.gold());
        assertEquals(2, player.inventory().get(0).quantity());
        assertEquals(Inventory.DEFAULT_CAPACITY, player.inventory().size());
        assertEquals(11, shop.stock().size());
    }

    @Test
    void buyingWithoutEnoughGoldChangesNothing() {
        player.spendGold(500 - 44);

        String message = shop.buy(HEALING, player, id);

        assertEquals("\"That's 45 gold. Come back when the purse is heavier.\"", message);
        assertEquals(44, player.gold());
        assertEquals(0, player.inventory().size());
        assertEquals(12, shop.stock().size());
    }

    @Test
    void buyingWithExactlyEnoughGoldSucceeds() {
        player.spendGold(500 - 45);

        shop.buy(HEALING, player, id);

        assertEquals(0, player.gold());
        assertEquals(1, player.inventory().size());
    }

    @Test
    void successfulPurchaseIdentifiesTheItem() {
        assertFalse(id.isKnown(Scroll.Kind.INTROSPECTION));

        shop.buy(INTROSPECTION, player, id);

        assertTrue(id.isKnown(Scroll.Kind.INTROSPECTION));
        assertInstanceOf(Armor.class, shop.stock().get(ARMOR - 1));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 12})
    void buyingASlotOutsideTheStockChangesNothing(int index) {
        String message = shop.buy(index, player, id);

        assertEquals("Conover shrugs. \"Don't have one of those.\"", message);
        assertEquals(500, player.gold());
        assertEquals(12, shop.stock().size());
    }

    @Test
    void buyingTheLastSlotSucceeds() {
        shop.buy(11, player, id);

        assertEquals(11, shop.stock().size());
        assertEquals(1, player.inventory().size());
    }

    /** A stack is priced as a whole: 10 darts worth 2 gold each, at 150%. */
    @Test
    void aStackCostsItsQuantityTimesItsValue() {
        assertEquals(30, Shop.buyPrice(shop.stock().get(DARTS)));

        shop.buy(DARTS, player, id);

        assertEquals(470, player.gold());
        assertEquals(10, player.inventory().get(0).quantity());
    }

    /**
     * Generated equipment is cursed about 10% of the time, so this checks shops from 50 seeds to
     * include some whose weapon or armor was rolled cursed before the shop lifted the curse.
     */
    @ParameterizedTest
    @ValueSource(ints = {WEAPON, ARMOR})
    void stockedEquipmentIsRevealedAndUncursed(int index) {
        for (long seed = 1; seed <= 50; seed++) {
            Shop seeded = new Shop(new ItemGenerator(), new SplitMixRng(seed));

            EquippableItem item = (EquippableItem) seeded.stock().get(index);

            assertTrue(item.isKnown(), "seed " + seed);
            assertFalse(item.isCursed(), "seed " + seed);
        }
    }

    // ---- prices ----

    @Test
    void buyPricesRoundDown() {
        assertEquals(37, Shop.buyPrice(new Scroll(Scroll.Kind.INTROSPECTION, 1))); // 25 * 150% = 37.5
    }

    @Test
    void nothingIsSoldForLessThanOneGold() {
        assertEquals(1, Shop.buyPrice(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 1)));
    }

    @Test
    void sellPricesAreHalfTheValueOfTheWholeStackRoundedDown() {
        assertEquals(45, Shop.sellPrice(new Potion(Potion.Kind.HEALING, 3))); // 3 * 30 * 50%
        assertEquals(12, Shop.sellPrice(new Scroll(Scroll.Kind.INTROSPECTION, 1))); // 12.5
        assertEquals(1, Shop.sellPrice(new ThrownWeapon(ThrownWeapon.Kind.DART, 1)));
    }

    @Test
    void questItemsHaveNoSellPrice() {
        assertEquals(0, Shop.sellPrice(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 3)));
    }

    // ---- selling ----

    @Test
    void sellingAStackPaysForAllOfItAndPutsItInTheStock() {
        Potion potions = new Potion(Potion.Kind.HEALING, 3);
        player.inventory().add(potions);
        String description = potions.describe(id);
        int stockBefore = shop.stock().size();

        String message = shop.sell(potions, player, id);

        assertEquals("You sell " + description + " for 45 gold.", message);
        assertEquals(545, player.gold());
        assertFalse(player.inventory().contains(potions));
        assertEquals(stockBefore + 1, shop.stock().size());
        assertSame(potions, shop.stock().get(stockBefore));
    }

    @Test
    void sellingSomethingNotInThePackChangesNothing() {
        int stockBefore = shop.stock().size();

        String message = shop.sell(new Potion(Potion.Kind.HEALING, 1), player, id);

        assertEquals("\"You don't seem to have that.\"", message);
        assertEquals(500, player.gold());
        assertEquals(stockBefore, shop.stock().size());
    }

    @Test
    void equippedItemsMustBeTakenOffBeforeSelling() {
        shop.buy(WEAPON, player, id);
        Weapon weapon = (Weapon) player.inventory().get(0);
        player.setWeapon(weapon);
        int gold = player.gold();

        String message = shop.sell(weapon, player, id);

        assertEquals("\"Take it off first, friend.\"", message);
        assertEquals(gold, player.gold());
        assertTrue(player.inventory().contains(weapon));
    }

    @Test
    void questItemsCannotBeSold() {
        QuestItem pages = new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 2);
        player.inventory().add(pages);

        String message = shop.sell(pages, player, id);

        assertEquals("\"I couldn't put a price on that.\"", message);
        assertEquals(500, player.gold());
        assertTrue(player.inventory().contains(pages));
    }

    // ---- labels ----

    @Test
    void potionsAndScrollsAreLabelledByTheirTrueNames() {
        assertEquals("potion of healing", Shop.label(new Potion(Potion.Kind.HEALING, 1)));
        assertEquals("scroll of introspection", Shop.label(new Scroll(Scroll.Kind.INTROSPECTION, 1)));
    }

    @Test
    void otherItemsAreLabelledByTheirDescription() {
        assertEquals("2 trail rations", Shop.label(new Food(Food.Kind.TRAIL_RATION, 2)));
        assertEquals("10 darts", Shop.label(new ThrownWeapon(ThrownWeapon.Kind.DART, 10)));
    }

    @Test
    void labellingEquipmentRevealsIt() {
        EquippableItem weapon = new ItemGenerator().randomWeapon(3, new SplitMixRng(5L));
        assertFalse(weapon.isKnown());

        Shop.label(weapon);

        assertTrue(weapon.isKnown());
    }

    /** Fills every free pack slot with wands, which never stack. */
    private void fillPack() {
        while (player.inventory().size() < Inventory.DEFAULT_CAPACITY) {
            assertTrue(player.inventory().add(new Wand(Wand.Kind.THROTTLING, 1)));
        }
    }
}
