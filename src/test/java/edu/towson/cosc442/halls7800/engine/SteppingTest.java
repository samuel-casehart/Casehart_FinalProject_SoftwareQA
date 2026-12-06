package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Trap;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What happens when a creature steps onto a tile, through {@link GameSession#moveCreature} (Issue
 * #13: written to protect the extraction of this code, and checked against the code before the
 * extraction). The player starts at (1,1) and steps east onto (2,1).
 */
class SteppingTest {

    private static final Position EAST = new Position(2, 1);

    private GameSession game;
    private final List<GameEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        game = new GameSession(1L, new FixedFloorSource().add("Room",
                "########",
                "#@.....#",
                "#......#",
                "########"), "Tester");
        game.events().subscribe(events::add);
        // a step with no trap underfoot makes one passive search roll per hidden adjacent trap: none here
        game.setRng(RandomStream.EFFECTS, new ScriptedRng());
    }

    private List<GameEvent.Type> eventTypes() {
        return events.stream().map(GameEvent::type).filter(t -> t != GameEvent.Type.MESSAGE).toList();
    }

    /** Gold dropped on the same tile merges into one pile. */
    @Test
    void thePlayerPicksUpGoldOnTheWay() {
        int gold = game.player().gold();
        game.placeItem(EAST, new Gold(12));
        game.placeItem(EAST, new Gold(3));

        game.moveCreature(game.player(), EAST);

        assertEquals(gold + 15, game.player().gold());
        assertEquals(15, game.stats().goldCollected());
        assertEquals(List.of(), game.itemsAt(EAST));
        assertEquals("You pick up 15 gold.", game.messages().lastText());
        assertEquals(List.of(GameEvent.Type.GOLD_PICKED_UP, GameEvent.Type.PLAYER_MOVED), eventTypes());
    }

    @Test
    void oneItemUnderfootIsMentioned() {
        game.placeItem(EAST, new Potion(Potion.Kind.HEALING, 1));

        game.moveCreature(game.player(), EAST);

        assertEquals("You see a potion of healing here.", game.messages().lastText());
        assertEquals(1, game.itemsAt(EAST).size());
    }

    @Test
    void severalItemsUnderfootAreMentionedTogether() {
        game.placeItem(EAST, new Potion(Potion.Kind.HEALING, 1));
        game.placeItem(EAST, new Scroll(Scroll.Kind.DEBUGGING, 1));
        game.placeItem(EAST, new Gold(5));

        game.moveCreature(game.player(), EAST);

        assertEquals("You pick up 5 gold.", game.messages().recent(2).get(0).text());
        assertEquals("Several items lie here.", game.messages().lastText());
    }

    @Test
    void anEmptyTileSaysNothing() {
        int messages = game.messages().all().size();

        game.moveCreature(game.player(), EAST);

        assertEquals(EAST, game.player().position());
        assertEquals(messages, game.messages().all().size());
        assertEquals(List.of(GameEvent.Type.PLAYER_MOVED), eventTypes());
    }

    @Test
    void steppingOnATrapSetsItOff() {
        game.contents().addTrap(EAST, new Trap(Trap.Type.SNARE, true));

        game.moveCreature(game.player(), EAST);

        assertTrue(game.player().effects().has(EffectType.STUNNED));
        assertEquals(List.of(GameEvent.Type.PLAYER_MOVED, GameEvent.Type.TRAP_TRIGGERED), eventTypes());
    }

    @Test
    void walkingPastAHiddenTrapMayReveal() {
        Trap hidden = new Trap(Trap.Type.SPIKE, true);
        game.contents().addTrap(new Position(3, 1), hidden);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng(0));

        game.moveCreature(game.player(), EAST);

        assertFalse(hidden.isHidden());
    }

    @Test
    void wadingIntoWaterSoaksAndPutsOutFlames() {
        game.floor().setTerrain(EAST, Terrain.WATER);
        game.player().applyEffect(EffectType.BURNING, 4, 2);

        game.moveCreature(game.player(), EAST);

        assertTrue(game.player().effects().has(EffectType.WET));
        assertFalse(game.player().effects().has(EffectType.BURNING));
        assertEquals("You douse the flames.", game.messages().lastText());
    }

    @Test
    void monstersDoNotPickUpGoldOrSetOffTraps() {
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(3, 2), false);
        game.addMonster(rat);
        game.placeItem(EAST, new Gold(7));
        game.contents().addTrap(EAST, new Trap(Trap.Type.SNARE, true));
        events.clear();

        game.moveCreature(rat, EAST);

        assertEquals(EAST, rat.position());
        assertEquals(1, game.itemsAt(EAST).size());
        assertTrue(game.contents().trapAt(EAST).isHidden());
        assertEquals(List.of(), eventTypes());
    }
}
