package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.quest.Shop;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.SeedDeriver;

/**
 * The player's visit to the Atrium shop: the shop itself (stocked on first use from the run's shop
 * stream), whether its screen is open, and buying and selling. Every purchase, sale and closing is
 * recorded so that a saved game replays it. Extracted from {@link GameSession} (#13) without
 * changing behavior.
 */
final class ShopCounter {

    static final String CLOSED = "The shop is closed.";

    private Shop shop;
    private boolean open;

    Shop shop(GameSession session) {
        if (shop == null) {
            shop = new Shop(session.itemGenerator(),
                    SeedDeriver.rngFor(session.seed(), SeedDeriver.RUN_WIDE, RandomStream.SHOP));
        }
        return shop;
    }

    void open() {
        open = true;
    }

    void close(GameSession session) {
        if (open) {
            session.record("SHOP:CLOSE");
        }
        open = false;
    }

    boolean isOpen() {
        return open;
    }

    String buy(GameSession session, int index) {
        if (!open) {
            return CLOSED;
        }
        session.record("BUY:" + index);
        return report(session, shop(session).buy(index, session.player(), session.identification()));
    }

    String sell(GameSession session, int slot) {
        if (!open) {
            return CLOSED;
        }
        session.record("SELL:" + slot);
        Item item = session.player().inventory().get(slot);
        return report(session, item == null ? "You don't have that item."
                : shop(session).sell(item, session.player(), session.identification()));
    }

    private static String report(GameSession session, String text) {
        session.message(text);
        return text;
    }
}
