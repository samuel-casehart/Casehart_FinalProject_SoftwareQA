package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.combat.CombatResolver;
import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Wand;
import edu.towson.cosc442.halls7800.util.ConstantRng;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Characterization tests for {@link WandZapper} (Issue #15: written before its targeting code is
 * shared, and checked against the code before the change). The player stands at (1,1) at the west
 * end of a long corridor; combat rolls are the lowest possible.
 */
class WandZapperTest {

    private static final Position PLAYER = new Position(1, 1);

    private GameSession game;
    private final List<GameEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        game = new GameSession(1L, new FixedFloorSource().add("Corridor",
                "##############",
                "#@...........#",
                "##############"), "Tester");
        game.events().subscribe(events::add);
        game.setRng(RandomStream.COMBAT, ConstantRng.lowest());
    }

    private Monster addMonster(int x) {
        Monster monster = new Monster(MonsterType.GIANT_RAT, new Position(x, 1), true);
        game.addMonster(monster);
        game.refreshVisibility();
        return monster;
    }

    private CommandResult zap(Wand wand) {
        return WandZapper.zap(game, wand);
    }

    private List<String> texts(int count) {
        return game.messages().recent(count).stream().map(MessageLog.Entry::text).toList();
    }

    private List<GameEvent.Type> eventTypes() {
        return events.stream().map(GameEvent::type).filter(t -> t != GameEvent.Type.MESSAGE).toList();
    }

    @Test
    void withNothingInViewTheWandIsNotUsed() {
        Wand wand = new Wand(Wand.Kind.THROTTLING, 3);

        assertEquals(CommandResult.rejected("There is nothing in view to zap."), zap(wand));
        assertEquals(3, wand.charges());
    }

    @Test
    void anEmptyWandSputtersButTakesTheTurn() {
        Wand wand = new Wand(Wand.Kind.THROTTLING, 1);
        wand.useCharge();
        Monster rat = addMonster(4);

        assertEquals(CommandResult.acted(game.player().actionCost(), "The wand sputters. It has no charges left."),
                zap(wand));
        assertTrue(rat.isAsleep());
        assertEquals(List.of(), eventTypes());
    }

    /** Range 8 from (1,1): a rat at (9,1) can be zapped, one at (10,1) cannot. */
    @ParameterizedTest
    @CsvSource({"9, true", "10, false"})
    void theWandReachesEightTiles(int x, boolean reached) {
        Wand wand = new Wand(Wand.Kind.THROTTLING, 3);
        addMonster(x);

        assertEquals(reached, zap(wand).performed());
        assertEquals(reached ? 2 : 3, wand.charges());
    }

    @Test
    void aThrottlingBoltSlowsTheNearestMonsterAndWakesIt() {
        Wand wand = new Wand(Wand.Kind.THROTTLING, 3);
        Monster far = addMonster(7);
        Monster near = addMonster(4);

        CommandResult result = zap(wand);

        assertEquals(CommandResult.acted(game.player().actionCost()), result);
        assertEquals("The giant rat is throttled!", game.messages().lastText());
        assertTrue(near.effects().has(EffectType.SLOWED));
        assertEquals(Monster.State.HUNTING, near.state());
        assertEquals(PLAYER, near.lastKnownPlayerPosition());
        assertTrue(far.isAsleep());
        assertEquals(2, wand.charges());
        assertEquals(List.of(GameEvent.Type.WAND_ZAPPED), eventTypes());
        assertEquals(new Position(4, 1), events.get(0).position());
    }

    /** A monster around a corner is out of sight and is not aimed at. */
    @Test
    void aMonsterOutOfSightIsNotAimedAt() {
        game = new GameSession(1L, new FixedFloorSource().add("Bend",
                "######",
                "#@...#",
                "####.#",
                "####.#",
                "######"), "Tester");
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(4, 3), true);
        game.addMonster(rat);
        game.refreshVisibility();

        assertEquals(CommandResult.rejected("There is nothing in view to zap."), zap(new Wand(Wand.Kind.FIREBOLT, 3)));
    }

    @Test
    void aFireboltBlastsTheMonsterAndBurnsTheGrassOnTheWay() {
        game.floor().setTerrain(new Position(4, 1), Terrain.TALL_GRASS);
        game.floor().setTerrain(new Position(5, 1), Terrain.TALL_GRASS);
        Monster rat = addMonster(4);

        CommandResult result = zap(new Wand(Wand.Kind.FIREBOLT, 3));

        assertEquals(CommandResult.acted(game.player().actionCost()), result);
        assertEquals(List.of("The grass catches fire!", "Critical! You blast the giant rat for 6!",
                "You defeat the giant rat."), texts(3)); // only the grass under the rat, not beyond it
        assertEquals(0, rat.hp());
    }

    @Test
    void anInterruptsBoltJoltsAndStunsTheMonster() {
        Monster rat = addMonster(4);

        CommandResult result = zap(new Wand(Wand.Kind.INTERRUPTS, 3));

        assertEquals(CommandResult.acted(game.player().actionCost()), result);
        assertEquals(List.of("Critical! You jolt the giant rat for 2!", "The giant rat is stunned."), texts(2));
        assertEquals(4, rat.hp());
        assertTrue(rat.effects().has(EffectType.STUNNED));
    }

    /**
     * A bolt adds {@link WandZapper#BOLT_ACCURACY_BONUS} to the player's accuracy: against an awake
     * rat, the highest hit roll that the bonus still turns into a hit. Then: no critical, the
     * lowest damage, no on-hit effect.
     */
    @ParameterizedTest
    @CsvSource({"FIREBOLT", "INTERRUPTS"})
    void boltsAreMoreAccurateThanThePlayer(Wand.Kind kind) {
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(4, 1), false);
        game.addMonster(rat);
        game.refreshVisibility();
        int chance = CombatResolver.hitChance(game.player().accuracy() + WandZapper.BOLT_ACCURACY_BONUS, rat.evasion());
        game.setRng(RandomStream.COMBAT, new ScriptedRng(chance - 1, 99, 0, 99, 99));

        zap(new Wand(kind, 3));

        assertTrue(rat.hp() < rat.maxHp(), game.messages().lastText());
    }

    /** Of two monsters equally near, the first one on the floor's list is aimed at. */
    @Test
    void ofTwoEquallyNearMonstersTheFirstIsAimedAt() {
        game = new GameSession(1L, new FixedFloorSource().add("Room",
                "#######",
                "#.....#",
                "#..@..#",
                "#.....#",
                "#######"), "Tester");
        Monster first = new Monster(MonsterType.GIANT_RAT, new Position(5, 2), true);
        Monster second = new Monster(MonsterType.GIANT_RAT, new Position(1, 2), true);
        game.addMonster(first);
        game.addMonster(second);
        game.refreshVisibility();

        zap(new Wand(Wand.Kind.THROTTLING, 3));

        assertTrue(first.effects().has(EffectType.SLOWED));
        assertTrue(second.isAsleep());
    }
}
