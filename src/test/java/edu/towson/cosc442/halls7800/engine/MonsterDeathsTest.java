package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What happens when a monster dies, through {@link GameSession#killMonster} (Issue #13: PIT showed
 * that the death handling moved into {@code MonsterDeaths} had few tests, before and after the move).
 * The player stands at (1,1) and the monster at (3,1), in plain view.
 */
class MonsterDeathsTest {

    private static final Position SPOT = new Position(3, 1);

    private GameSession game;
    private final List<GameEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        game = new GameSession(1L, new FixedFloorSource().add("Room",
                "#######",
                "#@....#",
                "#.....#",
                "#######"), "Tester");
        game.events().subscribe(events::add);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng());
        // the loot roll: 99 is no item (22% chance), then 99 is no gold (20% chance)
        game.setRng(RandomStream.LOOT, new ScriptedRng(99, 99));
    }

    private Monster monster(MonsterType type) {
        Monster monster = new Monster(type, SPOT, false);
        game.addMonster(monster);
        events.clear();
        return monster;
    }

    private List<GameEvent.Type> eventTypes() {
        return events.stream().map(GameEvent::type).filter(t -> t != GameEvent.Type.MESSAGE).toList();
    }

    private List<String> texts() {
        return game.messages().all().stream().map(m -> m.text()).toList();
    }

    private List<Item> loot() {
        return game.itemsAt(SPOT);
    }

    @Test
    void thePlayersKillIsCreditedAndReported() {
        Monster rat = monster(MonsterType.GIANT_RAT);

        game.killMonster(rat, game.player());

        assertNull(game.monsterAt(SPOT));
        assertEquals("You defeat " + rat.object() + ".", game.messages().lastText());
        assertEquals(1, game.player().kills());
        assertEquals(1, game.stats().totalKills());
        assertEquals(MonsterType.GIANT_RAT.experience(), game.player().experience());
        assertEquals(List.of(GameEvent.Type.CREATURE_DIED), eventTypes());
        assertEquals(List.of(), loot());
    }

    @Test
    void aKillCanDropGold() {
        Monster rat = monster(MonsterType.GIANT_RAT);
        // 99: no item; 0: gold; 0: the smallest amount, 3 plus twice the depth
        game.setRng(RandomStream.LOOT, new ScriptedRng(99, 0, 0));

        game.killMonster(rat, game.player());

        assertEquals(1, loot().size());
        assertEquals(3 + 2 * game.depth(), ((Gold) loot().get(0)).quantity());
        assertEquals(rat.subject() + " " + rat.verb("drop") + " " + game.describe(loot().get(0)) + ".",
                game.messages().lastText());
    }

    @Test
    void enoughExperienceIsALevelUp() {
        Monster rat = monster(MonsterType.GIANT_RAT);
        game.player().addExperience(8 - MonsterType.GIANT_RAT.experience());

        game.killMonster(rat, game.player());

        assertEquals(2, game.player().level());
        assertTrue(texts().contains("Welcome to level 2! You feel more capable."));
        assertEquals(List.of(GameEvent.Type.CREATURE_DIED, GameEvent.Type.LEVEL_UP), eventTypes());
    }

    /** No killer (it died of poison, say): no credit, no loot roll (the LOOT script would be consumed). */
    @Test
    void aMonsterThatDiesOnItsOwnJustCollapses() {
        Monster rat = monster(MonsterType.GIANT_RAT);
        game.setRng(RandomStream.LOOT, new ScriptedRng());

        game.killMonster(rat, null);

        assertNull(game.monsterAt(SPOT));
        assertEquals(rat.subject() + " " + rat.verb("collapse") + ".", game.messages().lastText());
        assertEquals(0, game.player().kills());
        assertEquals(0, game.stats().totalKills());
        assertEquals(0, game.player().experience());
        assertEquals(List.of(GameEvent.Type.CREATURE_DIED), eventTypes());
    }

    @Test
    void aMonsterKilledByAnotherMonsterGivesNoCredit() {
        Monster rat = monster(MonsterType.GIANT_RAT);
        Monster other = new Monster(MonsterType.GIANT_RAT, new Position(5, 2), false);
        game.setRng(RandomStream.LOOT, new ScriptedRng());

        game.killMonster(rat, other);

        assertEquals(0, game.player().kills());
        assertEquals(rat.subject() + " " + rat.verb("collapse") + ".", game.messages().lastText());
    }

    @Test
    void docsKillCountsForBothOfThem() {
        Monster rat = monster(MonsterType.GIANT_RAT);
        game.recruitCompanion();

        game.killMonster(rat, game.companion());

        assertEquals(1, game.companion().kills());
        assertEquals(1, game.player().kills());
        assertEquals(1, game.stats().totalKills());
        assertEquals("Doc defeats " + rat.object() + ".", game.messages().lastText());
    }

    @Test
    void stolenGoldSpillsWhereTheThiefDies() {
        Monster rat = monster(MonsterType.GIANT_RAT);
        rat.setStolenGold(40);
        game.setRng(RandomStream.LOOT, new ScriptedRng());

        game.killMonster(rat, null);

        assertEquals(1, loot().size());
        assertEquals(40, ((Gold) loot().get(0)).quantity());
        assertEquals("Your stolen gold spills onto the floor.", game.messages().recent(2).get(0).text());
    }

    @Test
    void aBossBreaksTheSealOnTheStairs() {
        Monster hydra = monster(MonsterType.SPAGHETTI_HYDRA);
        game.setRng(RandomStream.LOOT, new ScriptedRng());

        game.killMonster(hydra, null);

        assertEquals(1, game.stats().bossesDefeated());
        assertEquals(List.of(GameEvent.Type.BOSS_DEFEATED, GameEvent.Type.ACHIEVEMENT), eventTypes()); // first boss
        assertTrue(texts().contains(hydra.subject() + " falls! The seal on the stairs below is broken."));
    }

    /** With no altar on the floor, the Diploma lands where the Registrar fell. */
    @Test
    void theRegistrarLeavesTheDiploma() {
        Monster registrar = monster(MonsterType.HOLLOW_REGISTRAR);
        game.setRng(RandomStream.LOOT, new ScriptedRng());

        game.killMonster(registrar, null);

        assertEquals(1, game.stats().bossesDefeated());
        assertEquals(1, loot().size());
        assertTrue(loot().get(0) instanceof QuestItem q && q.kind() == QuestItem.Kind.DIPLOMA);
        assertTrue(texts().stream().anyMatch(t -> t.startsWith("The Hollow Registrar dissolves")));
    }

    @Test
    void theDiplomaAppearsOnTheAltar() {
        game = new GameSession(1L, new FixedFloorSource().add("Room",
                "#######",
                "#@..._#",
                "#######"), "Tester");
        game.setRng(RandomStream.LOOT, new ScriptedRng());
        Monster registrar = monster(MonsterType.HOLLOW_REGISTRAR);

        game.killMonster(registrar, null);

        assertEquals(List.of(), loot());
        assertEquals(1, game.itemsAt(new Position(5, 1)).size());
    }
}
