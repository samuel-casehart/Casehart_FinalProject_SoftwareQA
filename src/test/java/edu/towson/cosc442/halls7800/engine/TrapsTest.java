package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Trap;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Trapdoors and guardians (Issue #4, bug 5 in {@code BUGS.md}), and characterization tests for
 * every other trap and for searching (Issue #7).
 *
 * <p>{@code HOW_TO_PLAY.md}: "While [a guardian] lives, the stairs below it are sealed." A trapdoor
 * must not be a way around that seal. The player starts on a three-floor tower and steps east onto a
 * hidden trapdoor. A trapdoor always deals 3 damage.
 */
class TrapsTest {

    private static final Position TRAPDOOR = new Position(2, 1);
    private static final Position FAR_CORNER = new Position(10, 3);

    private GameSession game;
    private int startHp;

    @BeforeEach
    void setUp() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Guardian floor",
                        "############",
                        "#@.........#",
                        "#..........#",
                        "#.........>#",
                        "############")
                .add("Below",
                        "#####",
                        "#<..#",
                        "#..>#",
                        "#####")
                .add("Bottom",
                        "#####",
                        "#<..#",
                        "#####");
        game = new GameSession(1L, source, "Tester");
        game.contents().addTrap(TRAPDOOR, new Trap(Trap.Type.TRAPDOOR, false));
        startHp = game.player().hp();
    }

    @Test
    void trapdoorDropsThePlayerToTheNextFloor() {
        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
        assertEquals(startHp - 3, game.player().hp());
        assertTrue(game.messages().all().stream().anyMatch(e -> e.text().equals(
                "The floor gives way beneath you! You fall, taking 3 damage.")));
    }

    @Test
    void aTrapdoorThatKillsThePlayerEndsTheRunInsteadOfDropping() {
        game.player().takeDamage(startHp - 3);

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(GamePhase.DEAD, game.phase());
        assertEquals(0, game.depth());
        assertEquals("killed by a trapdoor", game.stats().causeOfDeath());
    }

    @Test
    void trapdoorIsSealedWhileAGuardianLives() {
        game.addMonster(new Monster(MonsterType.SPAGHETTI_HYDRA, FAR_CORNER, true));

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(0, game.depth(), "the trapdoor let the player skip the guardian");
        assertEquals(TRAPDOOR, game.player().position());
        assertEquals(startHp - 3, game.player().hp());
        assertEquals("A trapdoor creaks open beneath you, but a shimmering seal holds it shut. "
                + "You take 3 damage.", game.messages().lastText());
    }

    @Test
    void trapdoorOpensOnceTheGuardianIsDefeated() {
        Monster guardian = new Monster(MonsterType.SPAGHETTI_HYDRA, FAR_CORNER, true);
        game.addMonster(guardian);
        guardian.takeDamage(guardian.hp());
        assertFalse(guardian.isAlive());

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
    }

    @Test
    void anOrdinaryMonsterDoesNotSealTheTrapdoor() {
        game.addMonster(new Monster(MonsterType.GIANT_RAT, FAR_CORNER, true));

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
    }

    @Test
    void trapdoorAboveTheDeepestFloorIsJammed() {
        game.submit(new MoveCommand(Direction.EAST));
        game.contents().addTrap(new Position(2, 1), new Trap(Trap.Type.TRAPDOOR, false));
        int hpOnFloorOne = game.player().hp();

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
        assertEquals(hpOnFloorOne - 3, game.player().hp());
        assertEquals("A trapdoor creaks open beneath you, but it is jammed. You take 3 damage.",
                game.messages().lastText());
    }

    // ---- the other traps (Issue #7). Traps are set off directly, with each roll scripted. ----

    private static final Position WEST_WALL = new Position(0, 1);
    private static final Position SOUTH_EAST = new Position(2, 2);

    private ScriptedRng script(int... rolls) {
        ScriptedRng rng = new ScriptedRng(rolls);
        game.setRng(RandomStream.EFFECTS, rng);
        return rng;
    }

    private Trap trigger(Trap.Type type) {
        Trap trap = new Trap(type, true);
        Traps.trigger(game, trap);
        return trap;
    }

    @Test
    void aTriggeredTrapIsRevealedAndCounted() {
        script();

        Trap trap = trigger(Trap.Type.SNARE);

        assertFalse(trap.isHidden());
        assertEquals(1, game.stats().trapsTriggered());
    }

    /** Five open floors, so trap strength can be checked down to depth 4. */
    private void useDeepTower() {
        FixedFloorSource source = new FixedFloorSource();
        for (int depth = 0; depth < 5; depth++) {
            source.add("Floor " + depth,
                    "#####",
                    "#<..#",
                    "#...#",
                    "#####");
        }
        game = new GameSession(1L, source, "Tester");
    }

    /**
     * Spikes deal 2 to 4 + depth/2 damage. The roll is the offset from 2, so its bound is the size
     * of the range.
     */
    @ParameterizedTest
    @CsvSource({
        "0, 0, 3, 2",   // depth 0: 2..4, lowest
        "0, 2, 3, 4",   // depth 0: highest
        "1, 2, 3, 4",   // depth 1: still 2..4
        "2, 3, 4, 5",   // depth 2: 2..5
        "4, 4, 5, 6",   // depth 4: 2..6
    })
    void spikesDealDamageThatGrowsWithDepth(int depth, int roll, int bound, int damage) {
        useDeepTower();
        game.changeFloor(depth);
        int hp = game.player().hp();
        ScriptedRng rng = script(roll);

        trigger(Trap.Type.SPIKE);

        assertEquals(List.of(bound), rng.bounds());
        assertEquals(hp - damage, game.player().hp());
        assertEquals("Spikes shoot up from the floor! You take " + damage + " damage.", game.messages().lastText());
    }

    /** A poison needle poisons for 5 turns at strength 1 + depth/4. */
    @ParameterizedTest
    @CsvSource({
        "0, 1",
        "3, 1",
        "4, 2",
    })
    void aPoisonNeedlePoisonsForFiveTurns(int depth, int strength) {
        useDeepTower();
        game.changeFloor(depth);
        script();

        trigger(Trap.Type.POISON_NEEDLE);

        assertEquals(5, game.player().effects().remaining(EffectType.POISONED));
        assertEquals(strength, game.player().effects().magnitude(EffectType.POISONED));
        assertEquals("A tiny needle pricks your foot. You are poisoned.", game.messages().lastText());
    }

    @Test
    void aTriggeredTrapIsAnnouncedToListeners() {
        List<GameEvent> events = new ArrayList<>();
        game.events().subscribe(events::add);
        script();

        trigger(Trap.Type.SNARE);

        GameEvent first = events.get(0);
        assertEquals(GameEvent.Type.TRAP_TRIGGERED, first.type());
        assertEquals(game.player().position(), first.position());
    }

    @Test
    void aFlameVentSetsThePlayerAndTheGrassAroundThemAlight() {
        game.floor().setTerrain(new Position(2, 2), Terrain.TALL_GRASS);
        script();

        trigger(Trap.Type.FLAME_VENT);

        assertEquals(3, game.player().effects().remaining(EffectType.BURNING));
        assertEquals(2, game.player().effects().magnitude(EffectType.BURNING));
        assertTrue(game.contents().fireAt(new Position(2, 2)) > 0);
        assertEquals("A vent roars and engulfs you in flame!", game.messages().lastText());
    }

    @Test
    void aFlameVentCannotLightAWetPlayer() {
        game.player().applyEffect(EffectType.WET, 5, 0);
        script();

        trigger(Trap.Type.FLAME_VENT);

        assertFalse(game.player().effects().has(EffectType.BURNING));
        assertEquals("A jet of flame hisses harmlessly off your wet clothes.", game.messages().lastText());
    }

    @Test
    void anAlarmSendsEveryMonsterOnTheFloorAfterThePlayer() {
        Monster sleeper = new Monster(MonsterType.GIANT_RAT, FAR_CORNER, true);
        game.addMonster(sleeper);
        script();

        trigger(Trap.Type.ALARM);

        assertEquals(Monster.State.HUNTING, sleeper.state());
        assertEquals(game.player().position(), sleeper.lastKnownPlayerPosition());
        assertEquals("A klaxon blares: \"BUILD FAILED! BUILD FAILED!\" Everything on this floor heard that.",
                game.messages().lastText());
    }

    /**
     * A teleporter picks among free tiles more than 6 away. From (1,1) on the 10 x 3 open area
     * those are columns 8 to 10 of each row, in row order: (8,1), (9,1), (10,1), (8,2), ...
     * The trapdoor's own tile and an occupied tile are left out, so neither shifts this list.
     */
    @Test
    void aTeleporterMovesThePlayerMoreThanSixTilesAway() {
        game.addMonster(new Monster(MonsterType.GIANT_RAT, new Position(7, 1), true));
        script(1);

        trigger(Trap.Type.TELEPORTER);

        assertEquals(new Position(9, 1), game.player().position());
        assertEquals("The floor glows and the room shifts around you!", game.messages().lastText());
    }

    @Test
    void aTeleporterSkipsOccupiedTilesAndTraps() {
        game.addMonster(new Monster(MonsterType.GIANT_RAT, new Position(8, 1), true));
        game.contents().addTrap(new Position(9, 1), new Trap(Trap.Type.SPIKE, true));
        script(0);

        trigger(Trap.Type.TELEPORTER);

        assertEquals(new Position(10, 1), game.player().position());
    }

    @Test
    void aTeleporterWithNowhereToGoLeavesThePlayerInPlace() {
        game.changeFloor(2);
        Position before = game.player().position();
        ScriptedRng rng = script();

        trigger(Trap.Type.TELEPORTER);

        assertEquals(before, game.player().position());
        assertEquals(0, rng.remaining());
    }

    @Test
    void aSnareStunsForTwoTurns() {
        script();

        trigger(Trap.Type.SNARE);

        assertEquals(2, game.player().effects().remaining(EffectType.STUNNED));
        assertEquals("A snare snaps shut around your ankle. You're deadlocked!", game.messages().lastText());
    }

    @Test
    void aTrapThatKillsNamesItselfAsTheCause() {
        game.player().takeDamage(game.player().hp() - 2);
        script(0);

        trigger(Trap.Type.SPIKE);

        assertEquals(GamePhase.DEAD, game.phase());
        assertEquals("killed by a spike trap", game.stats().causeOfDeath());
    }

    // ---- searching (Issue #7) ----

    /**
     * A secret door to the west and a hidden spike trap to the south-east. (The trapdoor to the east
     * was placed already visible, so it needs no roll.) Directions are checked clockwise from north,
     * so the spike trap is rolled for before the door.
     */
    private Trap hideSpikeTrapAndSecretDoor() {
        Trap spikes = new Trap(Trap.Type.SPIKE, true);
        game.contents().addTrap(SOUTH_EAST, spikes);
        game.floor().setTerrain(WEST_WALL, Terrain.SECRET_DOOR);
        return spikes;
    }

    @ParameterizedTest
    @CsvSource({
        "49, 34, 2",   // just under both chances: both found
        "50, 35, 0",   // exactly at both chances: neither found
    })
    void searchingFindsDoorsAndTrapsAtTheirChances(int trapRoll, int doorRoll, int found) {
        Trap spikes = hideSpikeTrapAndSecretDoor();
        ScriptedRng rng = script(trapRoll, doorRoll);

        int result = Traps.search(game);

        assertEquals(found, result);
        assertEquals(found > 0, !spikes.isHidden());
        assertEquals(found > 0 ? Terrain.DOOR_CLOSED : Terrain.SECRET_DOOR, game.floor().terrainAt(WEST_WALL));
        assertEquals(0, rng.remaining());
    }

    @Test
    void searchingAnnouncesWhatItFinds() {
        hideSpikeTrapAndSecretDoor();
        script(0, 0);

        Traps.search(game);

        assertEquals("You spot a spike trap.", game.messages().recent(2).get(0).text());
        assertEquals("You find a hidden door!", game.messages().lastText());
    }

    @Test
    void revealedTrapsAndPlainWallsNeedNoRoll() {
        ScriptedRng rng = script();

        assertEquals(0, Traps.search(game));
        assertEquals(0, rng.remaining());
    }

    /** Walking past never finds doors (0%), but still rolls for them, and finds traps 10% of the time. */
    @ParameterizedTest
    @CsvSource({
        "9, true",
        "10, false",
    })
    void walkingPastCanSpotATrapButNeverADoor(int trapRoll, boolean spotted) {
        Trap spikes = hideSpikeTrapAndSecretDoor();
        ScriptedRng rng = script(trapRoll, 0);

        Traps.passiveSearch(game);

        assertEquals(spotted, !spikes.isHidden());
        assertEquals(Terrain.SECRET_DOOR, game.floor().terrainAt(WEST_WALL));
        assertEquals(0, rng.remaining());
    }
}
