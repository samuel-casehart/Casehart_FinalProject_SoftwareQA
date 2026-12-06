package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.entity.Creature;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.progression.Perk;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;

/**
 * What happens when a monster dies: it leaves the floor, drops stolen gold, the Registrar leaves
 * the Diploma, a guardian breaks its seal, and the player (or Doc) gets the credit, experience and
 * any loot. Extracted from {@link GameSession#killMonster} (#13) without changing behavior: the
 * messages, events and random rolls happen in the same order as before.
 */
final class MonsterDeaths {

    private MonsterDeaths() {
    }

    /**
     * Removes a defeated monster and applies the consequences.
     *
     * @param session the game
     * @param monster the monster
     * @param killer who defeated it, or {@code null} (e.g. it died of poison)
     */
    static void handle(GameSession session, Monster monster, Creature killer) {
        session.contents().removeMonster(monster);
        session.scheduler().remove(monster);
        session.signal(monster.isBoss() ? GameEvent.Type.BOSS_DEFEATED : GameEvent.Type.CREATURE_DIED,
                monster.position());
        dropStolenGold(session, monster);
        announceBoss(session, monster);
        if (monster.isBoss()) {
            session.stats().recordBoss();
            session.achievements().onBossDefeated(session);
        }
        boolean byCompanion = killer instanceof Companion;
        if (byCompanion) {
            session.companion().recordKill();
        }
        if (killer != null && (killer.isPlayer() || byCompanion)) {
            creditThePlayer(session, monster, byCompanion);
        } else {
            session.messageIfVisible(monster.position(), monster.subject() + " " + monster.verb("collapse") + ".");
        }
    }

    private static void dropStolenGold(GameSession session, Monster monster) {
        if (monster.stolenGold() > 0) {
            session.contents().addItem(monster.position(), new Gold(monster.stolenGold()));
            session.messageIfVisible(monster.position(), "Your stolen gold spills onto the floor.");
        }
    }

    private static void announceBoss(GameSession session, Monster monster) {
        if (monster.type() == MonsterType.HOLLOW_REGISTRAR) {
            Position altar = session.floor().positionsOf(Terrain.ALTAR).stream().findFirst()
                    .orElse(monster.position());
            session.contents().addItem(altar, new QuestItem(QuestItem.Kind.DIPLOMA, 1));
            session.message("The Hollow Registrar dissolves into a drift of blank forms. On the altar, the Diploma "
                    + "of Ascendance shines in black and gold.");
        } else if (monster.isBoss()) {
            session.message(monster.subject() + " falls! The seal on the stairs below is broken.");
        }
    }

    /** The player gets the kill (Doc's kills count as the player's): experience, quests and loot. */
    private static void creditThePlayer(GameSession session, Monster monster, boolean byCompanion) {
        Player player = session.player();
        session.message((byCompanion ? Companion.NAME + " defeats " : "You defeat ") + monster.object() + ".");
        player.recordKill();
        session.stats().recordKill(monster.type());
        session.quests().onMonsterKilled(monster.type());
        for (String text : player.gainExperience(monster.type().experience(), session.rng(RandomStream.EFFECTS))) {
            session.message(text);
            if (text.startsWith("Welcome to level")) {
                session.signal(GameEvent.Type.LEVEL_UP, player.position());
            }
        }
        dropLoot(session, monster, player);
    }

    private static void dropLoot(GameSession session, Monster monster, Player player) {
        int depth = session.depth();
        Item drop = session.itemGenerator().monsterDrop(depth, session.rng(RandomStream.LOOT));
        if (drop == null && player.hasPerk(Perk.SCAVENGER)) {
            drop = session.itemGenerator().monsterDrop(depth, session.rng(RandomStream.LOOT));
        }
        if (drop != null) {
            session.contents().addItem(monster.position(), drop);
            session.messageIfVisible(monster.position(), monster.subject() + " " + monster.verb("drop") + " "
                    + session.describe(drop) + ".");
        }
    }
}
