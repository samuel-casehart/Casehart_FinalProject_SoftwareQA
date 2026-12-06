package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.ItemGenerator;
import edu.towson.cosc442.halls7800.quest.Shop;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.SeedDeriver;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Shopping through {@link GameSession} (Issue #13: written to protect the extraction of the shop
 * session, and checked against the code before the extraction). Shopping takes no game time, and
 * every purchase, sale and closing of the shop is recorded so that a saved game replays it.
 * The player starts with the five-item kit; slot 4 is a potion of healing.
 */
class ShoppingTest {

    private GameSession game;

    @BeforeEach
    void setUp() {
        game = new GameSession(7800L, new FixedFloorSource().add("Atrium", "#####", "#@..#", "#####"), "Tester");
        game.player().addGold(500);
    }

    @Test
    void theShopIsStockedFromTheRunsShopStream() {
        Shop expected = new Shop(new ItemGenerator(), SeedDeriver.rngFor(7800L, SeedDeriver.RUN_WIDE, RandomStream.SHOP));

        List<Item> stock = game.shop().stock();

        assertEquals(expected.stock().size(), stock.size());
        for (int i = 0; i < stock.size(); i++) {
            assertEquals(Shop.label(expected.stock().get(i)), Shop.label(stock.get(i)));
        }
        assertSame(game.shop(), game.shop());
    }

    @Test
    void aClosedShopSellsAndBuysNothingAndRecordsNothing() {
        assertFalse(game.isShopOpen());

        assertEquals("The shop is closed.", game.buy(0));
        assertEquals("The shop is closed.", game.sell(4));

        assertEquals(List.of(), game.recording());
        assertEquals(500 + startingGold(), game.player().gold());
    }

    @Test
    void buyingIsRecordedAndReported() {
        game.openShop();

        String text = game.buy(0);

        assertEquals("You buy a potion of healing for 45 gold.", text);
        assertEquals(text, game.messages().lastText());
        assertEquals(List.of("BUY:0"), game.recording());
        assertEquals(0, game.turn());
    }

    @Test
    void sellingIsRecordedAndReported() {
        game.openShop();
        int gold = game.player().gold();

        String text = game.sell(4);

        assertEquals("You sell a potion of healing for 15 gold.", text);
        assertEquals(text, game.messages().lastText());
        assertEquals(gold + 15, game.player().gold());
        assertEquals(List.of("SELL:4"), game.recording());
    }

    @Test
    void sellingAnEmptySlotIsRecordedButSellsNothing() {
        game.openShop();

        assertEquals("You don't have that item.", game.sell(20));

        assertEquals(List.of("SELL:20"), game.recording());
        assertEquals("You don't have that item.", game.messages().lastText());
    }

    @Test
    void closingAnOpenShopIsRecordedOnce() {
        game.openShop();
        assertTrue(game.isShopOpen());

        game.closeShop();
        game.closeShop();

        assertFalse(game.isShopOpen());
        assertEquals(List.of("SHOP:CLOSE"), game.recording());
    }

    @Test
    void recordedShoppingReplaysToTheSameResult() {
        game.openShop();
        game.buy(0);
        game.sell(2);
        game.closeShop();

        GameSession replay = new GameSession(7800L, new FixedFloorSource().add("Atrium", "#####", "#@..#", "#####"),
                "Tester");
        replay.player().addGold(500);
        replay.openShop();
        for (String token : game.recording()) {
            CommandCodec.apply(replay, token);
        }

        assertEquals(game.player().gold(), replay.player().gold());
        assertEquals(game.player().inventory().size(), replay.player().inventory().size());
        assertEquals(game.shop().stock().size(), replay.shop().stock().size());
        assertEquals(game.recording(), replay.recording());
    }

    private int startingGold() {
        return new GameSession(7800L, new FixedFloorSource().add("Atrium", "#####", "#@..#", "#####"), "Tester")
                .player().gold();
    }
}
