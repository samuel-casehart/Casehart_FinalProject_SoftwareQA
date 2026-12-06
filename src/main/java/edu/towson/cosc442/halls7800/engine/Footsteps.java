package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Creature;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Trap;
import java.util.List;

/**
 * What happens when a creature steps onto a tile: hazards there, water soaking it (and putting out
 * flames), and, for the player only, picking up gold, noticing items, and setting off or spotting
 * traps. Extracted from {@link GameSession#moveCreature} (#13) without changing behavior.
 */
final class Footsteps {

    private Footsteps() {
    }

    static void enter(GameSession session, Creature creature, Position to) {
        creature.setPosition(to);
        Hazards.enter(session, creature, to);
        if (session.floor().terrainAt(to) == Terrain.WATER) {
            boolean wasBurning = creature.effects().has(EffectType.BURNING);
            creature.applyEffect(EffectType.WET, 5, 0);
            if (wasBurning) {
                session.messageIfVisible(to, creature.subject() + " " + creature.verb("douse") + " the flames.");
            }
        }
        if (creature.isPlayer()) {
            playerArrives(session, to);
        }
    }

    private static void playerArrives(GameSession session, Position to) {
        collectGoldAndLook(session, to);
        session.publish(new GameEvent(GameEvent.Type.PLAYER_MOVED, null, to, session.depth()));
        Trap trap = session.contents().trapAt(to);
        if (trap != null) {
            Traps.trigger(session, trap);
        } else {
            Traps.passiveSearch(session);
        }
    }

    /** Scoops up any gold at the player's feet and mentions what else lies there. */
    private static void collectGoldAndLook(GameSession session, Position at) {
        for (Item item : List.copyOf(session.itemsAt(at))) {
            if (item instanceof Gold gold) {
                session.contents().removeItem(at, gold);
                session.player().addGold(gold.quantity());
                session.signal(GameEvent.Type.GOLD_PICKED_UP, at);
                session.stats().addGoldCollected(gold.quantity());
                session.message("You pick up " + gold.quantity() + " gold.");
            }
        }
        List<Item> rest = session.itemsAt(at);
        if (rest.size() == 1) {
            session.message("You see " + session.describe(rest.get(0)) + " here.");
        } else if (rest.size() > 1) {
            session.message("Several items lie here.");
        }
    }
}
