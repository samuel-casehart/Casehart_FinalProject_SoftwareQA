package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.quest.Quest;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * How a new run starts, at each difficulty (Issue #13: written to protect the extraction of the
 * run setup, and checked against the code before the extraction). From {@code HOW_TO_PLAY.md}:
 * Freshman has extra health and a spare healing potion; Graduate has less health.
 */
class NewRunTest {

    private static GameSession start(Difficulty difficulty) {
        return new GameSession(7800L, new FixedFloorSource().add("Atrium", "#####", "#@..#", "#####"), "Tester",
                difficulty);
    }

    @ParameterizedTest
    @CsvSource({
        "FRESHMAN, 10, 2",
        "UNDERGRADUATE, 0, 1",
        "GRADUATE, -5, 1",
    })
    void healthAndHealingPotionsDependOnTheDifficulty(Difficulty difficulty, int bonusHp, int healingPotions) {
        GameSession game = start(difficulty);
        Player player = game.player();

        assertEquals(Player.STARTING_HP + bonusHp, player.maxHp());
        assertEquals(player.maxHp(), player.hp());
        assertEquals(healingPotions, player.inventory().get(4).quantity());
        assertTrue(player.inventory().get(4) instanceof Potion p && p.kind() == Potion.Kind.HEALING);
    }

    @ParameterizedTest
    @CsvSource({"FRESHMAN", "UNDERGRADUATE", "GRADUATE"})
    void everyRunStartsEquippedAndKnowingItsKit(Difficulty difficulty) {
        GameSession game = start(difficulty);
        Player player = game.player();

        List<String> kit = player.inventory().items().stream().map(game::describe).toList();
        assertEquals(List.of("a +0 dagger", "a +0 worn TU hoodie", "a trail ration", "an energy bar"),
                kit.subList(0, 4));
        assertEquals(player.inventory().get(0), player.weapon());
        assertEquals(player.inventory().get(1), player.wornArmor());
        for (Item item : player.inventory().items()) {
            assertTrue(game.identification().isIdentified(item), game.describe(item));
        }
        assertEquals(Quest.State.ACTIVE, game.quests().state(Quest.Id.DIPLOMA));
        assertEquals(5, player.inventory().size());
    }
}
