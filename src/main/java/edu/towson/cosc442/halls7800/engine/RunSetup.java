package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.quest.Quest;

/**
 * Prepares the player for a new run: the starting kit (known, with the weapon wielded and the
 * armor worn), the Diploma quest, and the difficulty's extra or reduced health and spare healing
 * potions. Extracted from the {@link GameSession} constructor (#13) without changing behavior.
 */
final class RunSetup {

    private RunSetup() {
    }

    static void prepare(GameSession session, Difficulty difficulty) {
        Player player = session.player();
        for (Item item : session.itemGenerator().startingKit()) {
            player.inventory().add(item);
            session.identification().identify(item);
            if (item instanceof Weapon w && player.weapon() == null) {
                player.setWeapon(w);
            } else if (item instanceof Armor a && player.wornArmor() == null) {
                player.setWornArmor(a);
            }
        }
        session.quests().get(Quest.Id.DIPLOMA).start();
        if (difficulty.bonusHp() != 0) {
            player.setMaxHp(player.maxHp() + difficulty.bonusHp());
            player.heal(player.maxHp());
        }
        for (int i = 0; i < difficulty.extraHealingPotions(); i++) {
            player.inventory().add(new Potion(Potion.Kind.HEALING, 1));
        }
    }
}
