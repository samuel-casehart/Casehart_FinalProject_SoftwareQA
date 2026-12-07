package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.item.Item;

/**
 * A command that acts on one stack in the player's pack, chosen by its slot: dropping, throwing or
 * using it. An empty slot is refused the same way for all of them.
 */
interface ItemCommand extends Command {

    /** @return the pack slot index (0 = 'a') */
    int slot();

    @Override
    default CommandResult execute(GameSession session) {
        Item item = session.player().inventory().get(slot());
        if (item == null) {
            return CommandResult.rejected("You don't have that item.");
        }
        return executeOn(session, item);
    }

    /**
     * Acts on the stack in the slot.
     *
     * @param session the game
     * @param item the stack in {@link #slot()}, never {@code null}
     * @return the result
     */
    CommandResult executeOn(GameSession session, Item item);
}
