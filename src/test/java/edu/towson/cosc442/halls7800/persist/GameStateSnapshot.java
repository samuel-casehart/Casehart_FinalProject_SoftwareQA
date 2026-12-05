package edu.towson.cosc442.halls7800.persist;

import edu.towson.cosc442.halls7800.effect.StatusEffect;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MessageLog;
import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.quest.Quest;
import java.util.stream.Collectors;

/**
 * Test helper that captures everything observable about a game as text, so two games can be
 * compared with {@code assertEquals} and any difference shows up as a readable diff.
 *
 * <p>Two games that produce the same snapshot are indistinguishable to the player: same turn,
 * floor, map, player state, inventory, monsters, companion, quests, statistics and messages.
 */
final class GameStateSnapshot {

    private GameStateSnapshot() {
    }

    /**
     * @param session the game to capture
     * @return a multi-line description of the game's full observable state
     */
    static String of(GameSession session) {
        StringBuilder sb = new StringBuilder();
        line(sb, "phase", session.phase());
        line(sb, "turn", session.turn());
        line(sb, "depth", session.depth() + " (deepest " + session.deepestReached()
                + ", visited " + session.visitedDepths() + ")");

        Player p = session.player();
        line(sb, "player", p.name() + " at " + p.position() + " hp " + p.hp() + "/" + p.maxHp()
                + " gold " + p.gold() + " level " + p.level() + " xp " + p.experience()
                + " satiety " + p.satiety() + " kills " + p.kills());
        line(sb, "player effects", effects(p.effects().active()));
        line(sb, "equipped", "weapon=" + describe(session, p.weapon())
                + " armor=" + describe(session, p.wornArmor()));
        line(sb, "perks", p.perks());
        for (int i = 0; i < p.inventory().size(); i++) {
            Item item = p.inventory().get(i);
            line(sb, "pack[" + i + "]", describe(session, item) + " x" + item.quantity());
        }

        for (Monster m : session.monsters()) {
            line(sb, "monster", m.type() + " at " + m.position() + " hp " + m.hp() + "/" + m.maxHp()
                    + " state " + m.state() + " asleep " + m.isAsleep()
                    + " effects " + effects(m.effects().active()));
        }
        Companion companion = session.companion();
        if (companion != null) {
            line(sb, "companion", companion.name() + " at " + companion.position()
                    + " hp " + companion.hp() + "/" + companion.maxHp()
                    + " resting " + session.isCompanionResting());
        }

        for (Quest quest : session.quests().started()) {
            line(sb, "quest", quest.id() + " " + quest.state() + " " + quest.progress());
        }
        line(sb, "stats", "kills " + session.stats().totalKills()
                + " dealt " + session.stats().damageDealt()
                + " taken " + session.stats().damageTaken()
                + " traps " + session.stats().trapsTriggered()
                + " potions " + session.stats().potionsDrunk()
                + " scrolls " + session.stats().scrollsRead()
                + " gold " + session.stats().goldCollected()
                + " bosses " + session.stats().bossesDefeated());
        line(sb, "shop open", session.isShopOpen());

        for (MessageLog.Entry entry : session.messages().all()) {
            line(sb, "message", entry.turn() + ": " + entry.display());
        }
        sb.append("map:\n").append(session.render());
        return sb.toString();
    }

    private static String describe(GameSession session, Item item) {
        return item == null ? "none" : session.describe(item);
    }

    private static String effects(java.util.List<StatusEffect> effects) {
        return effects.stream().map(StatusEffect::toString).collect(Collectors.joining(", ", "[", "]"));
    }

    private static void line(StringBuilder sb, String key, Object value) {
        sb.append(key).append(": ").append(value).append('\n');
    }
}
