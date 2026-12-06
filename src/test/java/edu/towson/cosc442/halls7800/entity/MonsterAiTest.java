package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameEvent;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.util.SplitMixRng;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Monster decisions, one {@link MonsterAi#takeTurn} at a time (Issue #10). Each test builds a small
 * floor, places one monster in a known state and scripts the AI stream; an empty script means the
 * turn must make no AI roll at all. Attacks use a seeded combat stream, and the tests check that an
 * attack happened (a hit or miss event involving the player), not its outcome, which is
 * {@code CombatTest}'s job.
 *
 * <p>The player always stands at (1,1). Distance is counted in king moves.
 */
class MonsterAiTest {

    /** An open room, wider than the perception range of 8. */
    private static final String[] OPEN = {
        "############",
        "#@.........#",
        "#..........#",
        "############",
    };

    /** A wall at x = 4 cuts the room in two: nothing on the right can see the player. */
    private static final String[] SPLIT = {
        "###########",
        "#@..#.....#",
        "#...#.....#",
        "###########",
    };

    private GameSession game;
    private ScriptedRng ai;
    private final List<GameEvent> events = new ArrayList<>();

    private void floor(String... rows) {
        game = new GameSession(1L, new FixedFloorSource().add("Test", rows), "Tester");
        game.setRng(RandomStream.COMBAT, new SplitMixRng(42));
        game.events().subscribe(events::add);
        script();
    }

    /** Scripts the AI stream. {@link #place} clears the script, so script after placing. */
    private void script(int... rolls) {
        ai = new ScriptedRng(rolls);
        game.setRng(RandomStream.AI, ai);
    }

    private Monster place(MonsterType type, int x, int y, Monster.State state) {
        Monster monster = new Monster(type, new Position(x, y), state == Monster.State.SLEEPING);
        monster.setState(state);
        game.setRng(RandomStream.AI, new SplitMixRng(7)); // adding a monster rolls its first turn
        game.addMonster(monster);
        events.clear();
        script();
        return monster;
    }

    private void act(Monster monster) {
        MonsterAi.takeTurn(monster, game);
    }

    private long attacks() {
        return events.stream()
                .filter(e -> e.type() == GameEvent.Type.PLAYER_HURT || e.type() == GameEvent.Type.ATTACK_HIT
                        || e.type() == GameEvent.Type.ATTACK_MISSED)
                .count();
    }

    private int distanceToPlayer(Monster monster) {
        return monster.position().distanceTo(game.player().position());
    }

    // --- seeing the player ---

    @ParameterizedTest
    @CsvSource({"9, true", "10, false"})
    void monstersNoticeThePlayerUpToEightTilesAway(int x, boolean sees) {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, x, 1, Monster.State.WANDERING);

        assertEquals(sees, MonsterAi.canSee(rat, game.player(), game.floor()));
    }

    @Test
    void wallsBlockTheView() {
        floor(SPLIT);
        Monster rat = place(MonsterType.GIANT_RAT, 5, 1, Monster.State.WANDERING);

        assertFalse(MonsterAi.canSee(rat, game.player(), game.floor()));
    }

    // --- sleeping ---

    /**
     * Within two tiles a sleeper wakes on a roll under 60; farther away, under 25. The boundary
     * between the two is a distance of 2.
     */
    @ParameterizedTest
    @CsvSource({
        "3, 59, true",
        "3, 60, false",
        "4, 24, true",
        "4, 25, false",
        "6, 24, true",
    })
    void aSleeperMayNoticeThePlayer(int x, int roll, boolean wakes) {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, x, 1, Monster.State.SLEEPING);
        script(roll);

        act(rat);

        assertEquals(wakes ? Monster.State.HUNTING : Monster.State.SLEEPING, rat.state());
        assertEquals(List.of(100), ai.bounds());
        assertEquals(new Position(x, 1), rat.position()); // waking takes the turn
        if (wakes) {
            assertEquals(game.player().position(), rat.lastKnownPlayerPosition());
            assertEquals(rat.subject() + " " + rat.verb("notice") + " you!", game.messages().lastText());
        }
    }

    @Test
    void aSleeperThatCannotSeeThePlayerSleepsOn() {
        floor(SPLIT);
        Monster rat = place(MonsterType.GIANT_RAT, 5, 1, Monster.State.SLEEPING);

        act(rat);

        assertEquals(Monster.State.SLEEPING, rat.state());
        assertEquals(List.of(), ai.bounds());
    }

    /** Ambushers start asleep and wake, without a roll, only when the player is next to them. */
    @ParameterizedTest
    @CsvSource({"2, HUNTING", "3, SLEEPING"})
    void anAmbusherWakesOnlyWhenThePlayerIsAdjacent(int x, Monster.State after) {
        floor(OPEN);
        Monster lurker = place(MonsterType.ROOTKIT_LURKER, x, 1, Monster.State.SLEEPING);

        act(lurker);

        assertEquals(after, lurker.state());
        assertEquals(List.of(), ai.bounds());
    }

    @Test
    void aBossAlwaysWakesAndAnnouncesIt() {
        floor(OPEN);
        Monster hydra = place(MonsterType.SPAGHETTI_HYDRA, 6, 1, Monster.State.SLEEPING);

        act(hydra);

        assertEquals(Monster.State.HUNTING, hydra.state());
        assertTrue(events.stream().anyMatch(e -> e.type() == GameEvent.Type.BOSS_AWAKENED));
        assertEquals(List.of(), ai.bounds());
    }

    /** Bosses check their phase thresholds every turn, even asleep: the Colossus hastes at 50%. */
    @Test
    void aBossEntersItsNextPhaseWhenHurtEnough() {
        floor(SPLIT);
        Monster colossus = place(MonsterType.DEADLOCK_COLOSSUS, 6, 1, Monster.State.SLEEPING);
        colossus.takeDamage(colossus.maxHp() / 2);

        act(colossus);

        assertEquals(1, colossus.bossPhase());
        assertTrue(colossus.effects().has(EffectType.HASTED));
    }

    // --- wandering ---

    @Test
    void aWandererThatSeesThePlayerStartsTheHuntAtOnce() {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 5, 1, Monster.State.WANDERING);

        act(rat);

        assertEquals(Monster.State.HUNTING, rat.state());
        assertEquals(game.player().position(), rat.lastKnownPlayerPosition());
        assertEquals(3, distanceToPlayer(rat));
    }

    /** With no rooms on the floor, a wanderer picks any open tile as its goal and walks toward it. */
    @Test
    void aWandererPicksAGoalAndWalksTowardIt() {
        floor(SPLIT);
        Position goal = new Position(9, 2);
        List<Position> open = game.floor().passablePositions();
        Monster rat = place(MonsterType.GIANT_RAT, 6, 1, Monster.State.WANDERING);
        script(open.indexOf(goal));

        act(rat);

        assertEquals(goal, rat.wanderTarget());
        assertEquals(List.of(open.size()), ai.bounds());
        assertEquals(2, rat.position().distanceTo(goal));
        assertEquals(Monster.State.WANDERING, rat.state());
    }

    @Test
    void aWandererKeepsItsGoalUntilItArrives() {
        floor(SPLIT);
        Position goal = new Position(9, 1);
        Monster rat = place(MonsterType.GIANT_RAT, 6, 1, Monster.State.WANDERING);
        rat.setWanderTarget(goal);

        act(rat);

        assertEquals(new Position(7, 1), rat.position());
        assertEquals(goal, rat.wanderTarget());
        assertEquals(List.of(), ai.bounds());
    }

    @Test
    void aWandererGivesUpOnAGoalItCannotReach() {
        floor(SPLIT);
        Monster rat = place(MonsterType.GIANT_RAT, 6, 1, Monster.State.WANDERING);
        rat.setWanderTarget(new Position(2, 2)); // behind the wall

        act(rat);

        assertNull(rat.wanderTarget());
        assertEquals(new Position(6, 1), rat.position());
    }

    // --- hunting ---

    @Test
    void anAdjacentHunterAttacks() {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 2, 1, Monster.State.HUNTING);

        act(rat);

        assertEquals(1, attacks());
        assertEquals(new Position(2, 1), rat.position());
    }

    @Test
    void aHunterClosesIn() {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 5, 1, Monster.State.HUNTING);

        act(rat);

        assertEquals(0, attacks());
        assertEquals(3, distanceToPlayer(rat));
        assertEquals(game.player().position(), rat.lastKnownPlayerPosition());
    }

    /** The recursive bolter shoots from up to five tiles away, and walks closer when farther. */
    @ParameterizedTest
    @CsvSource({"6, 1, 5", "7, 0, 5"})
    void aRangedHunterShootsFromWithinItsRange(int x, long shots, int distanceAfter) {
        floor(OPEN);
        Monster bolter = place(MonsterType.RECURSIVE_BOLTER, x, 1, Monster.State.HUNTING);

        act(bolter);

        assertEquals(shots, attacks());
        assertEquals(distanceAfter, distanceToPlayer(bolter));
    }

    /** A monster's attack on Doc publishes no event, but the combat message names Doc. */
    @Test
    void aHunterAttacksDocWhenThePlayerIsOutOfReach() {
        floor(OPEN);
        game.recruitCompanion(); // Doc joins east of the player, at (2,1)
        Monster rat = place(MonsterType.GIANT_RAT, 3, 1, Monster.State.HUNTING);

        act(rat);

        assertEquals(new Position(3, 1), rat.position());
        assertTrue(game.messages().lastText().contains(Companion.NAME), game.messages().lastText());
        assertEquals(game.player().maxHp(), game.player().hp());
    }

    @Test
    void aHunterThatLostSightGoesToWhereItLastSawThePlayer() {
        floor(SPLIT);
        Monster rat = place(MonsterType.GIANT_RAT, 7, 1, Monster.State.HUNTING);
        rat.setLastKnownPlayerPosition(new Position(5, 1));

        act(rat);

        assertEquals(1, rat.position().distanceTo(new Position(5, 1)));
        assertEquals(6, rat.position().x());
        assertEquals(Monster.State.HUNTING, rat.state());
    }

    @Test
    void aHunterThatFindsNobodyThereGivesUp() {
        floor(SPLIT);
        Monster rat = place(MonsterType.GIANT_RAT, 5, 1, Monster.State.HUNTING);
        rat.setLastKnownPlayerPosition(new Position(5, 1));

        act(rat);

        assertEquals(Monster.State.WANDERING, rat.state());
        assertNull(rat.lastKnownPlayerPosition());
        assertEquals(new Position(5, 1), rat.position());
    }

    @Test
    void aHunterWithNoTrailToFollowStartsWandering() {
        floor(SPLIT);
        Monster rat = place(MonsterType.GIANT_RAT, 5, 1, Monster.State.HUNTING);

        act(rat);

        assertEquals(Monster.State.WANDERING, rat.state());
        assertEquals(new Position(5, 1), rat.position());
    }

    /** Opening a door takes the monster's whole turn. */
    @Test
    void aHunterOpensAClosedDoorInItsWay() {
        floor("#######", "#@.+..#", "#######");
        Monster rat = place(MonsterType.GIANT_RAT, 4, 1, Monster.State.HUNTING);
        rat.setLastKnownPlayerPosition(new Position(1, 1));

        act(rat);

        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(new Position(3, 1)));
        assertEquals(new Position(4, 1), rat.position());
        assertEquals("A door swings open.", game.messages().lastText());
    }

    @Test
    void aWandererKeepsItsGoalWhileOpeningADoor() {
        floor("#######", "#@.+..#", "#######");
        Monster rat = place(MonsterType.GIANT_RAT, 4, 1, Monster.State.WANDERING);
        rat.setWanderTarget(new Position(2, 1));

        act(rat);

        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(new Position(3, 1)));
        assertEquals(new Position(2, 1), rat.wanderTarget());
    }

    @Test
    void aMonsterThatCannotOpenDoorsWaitsBehindOne() {
        floor("#######", "#@.+..#", "#######");
        Monster construct = place(MonsterType.STACK_OVERFLOW_CONSTRUCT, 4, 1, Monster.State.HUNTING);
        construct.setLastKnownPlayerPosition(new Position(1, 1));

        act(construct);

        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(new Position(3, 1)));
        assertEquals(new Position(4, 1), construct.position());
    }

    // --- stumbling ---

    /** Erratic monsters stumble on a roll under 35, then pick a random open direction. */
    @Test
    void anErraticMonsterSometimesStumbles() {
        floor(OPEN);
        Monster imp = place(MonsterType.NULL_POINTER_IMP, 5, 1, Monster.State.HUNTING);
        script(34, 0);

        act(imp);

        assertEquals(100, ai.bounds().get(0));
        assertEquals(2, ai.bounds().size());
        assertEquals(1, imp.position().distanceTo(new Position(5, 1)));
        assertTrue(game.floor().isPassable(imp.position()));
    }

    @Test
    void anErraticMonsterUsuallyHuntsNormally() {
        floor(OPEN);
        Monster imp = place(MonsterType.NULL_POINTER_IMP, 5, 1, Monster.State.HUNTING);
        script(35);

        act(imp);

        assertEquals(List.of(100), ai.bounds());
        assertEquals(3, distanceToPlayer(imp));
    }

    /** Confused monsters stumble on a roll under 50. */
    @ParameterizedTest
    @CsvSource({"49, 2", "50, 1"})
    void aConfusedMonsterMayStumble(int roll, int rolls) {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 5, 1, Monster.State.HUNTING);
        rat.applyEffect(EffectType.CONFUSED, 5, 0);
        script(roll, 0);

        act(rat);

        assertEquals(rolls, ai.bounds().size());
        assertEquals(1, rat.position().distanceTo(new Position(5, 1)));
    }

    // --- fleeing ---

    /** The syntax-error sprite (7 HP) flees at 30% health or less: 2 HP, not 3. */
    @ParameterizedTest
    @CsvSource({"5, FLEEING", "4, HUNTING"})
    void aBadlyHurtFleeingTypeTurnsToRun(int damage, Monster.State after) {
        floor(OPEN);
        Monster sprite = place(MonsterType.SYNTAX_ERROR_SPRITE, 3, 1, Monster.State.HUNTING);
        sprite.takeDamage(damage);

        act(sprite);

        assertEquals(after, sprite.state());
        if (after == Monster.State.FLEEING) {
            assertEquals(3, distanceToPlayer(sprite));
            assertEquals(sprite.subject() + " " + sprite.verb("turn") + " to flee!", game.messages().lastText());
        }
    }

    /** Exactly at the thresholds, with the sprite's maximum set to 10 HP: 30% flees, 60% recovers. */
    @Test
    void theFleeAndRecoverThresholdsAreInclusive() {
        floor(OPEN);
        Monster hunter = place(MonsterType.SYNTAX_ERROR_SPRITE, 3, 1, Monster.State.HUNTING);
        hunter.setMaxHp(10);
        hunter.heal(10);
        hunter.takeDamage(7);
        Monster runner = place(MonsterType.SYNTAX_ERROR_SPRITE, 3, 2, Monster.State.FLEEING);
        runner.setLastKnownPlayerPosition(game.player().position());
        runner.setMaxHp(10);
        runner.heal(10);
        runner.takeDamage(4);

        act(hunter);
        act(runner);

        assertEquals(Monster.State.FLEEING, hunter.state());
        assertEquals(Monster.State.HUNTING, runner.state());
    }

    @Test
    void monstersWithoutTheFleeTraitFightToTheEnd() {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 3, 1, Monster.State.HUNTING);
        rat.takeDamage(rat.maxHp() - 1);

        act(rat);

        assertEquals(Monster.State.HUNTING, rat.state());
        assertEquals(1, distanceToPlayer(rat));
    }

    /** A fleeing sprite turns back at 60% health or more: 5 of 7 HP, not 4. */
    @ParameterizedTest
    @CsvSource({"2, HUNTING, 1, 1", "3, FLEEING, 0, 2"})
    void aFleeingMonsterTurnsBackOnceRecovered(int damage, Monster.State after, long attacks, int distanceAfter) {
        floor(OPEN);
        Monster sprite = place(MonsterType.SYNTAX_ERROR_SPRITE, 2, 1, Monster.State.FLEEING);
        sprite.takeDamage(damage);

        act(sprite);

        assertEquals(after, sprite.state());
        assertEquals(attacks, attacks());
        assertEquals(distanceAfter, distanceToPlayer(sprite));
    }

    /** After more than 12 turns of running, a monster gives up and fights. */
    @ParameterizedTest
    @CsvSource({"12, HUNTING", "11, FLEEING"})
    void aMonsterStopsRunningEventually(int turnsAlready, Monster.State after) {
        floor(OPEN);
        Monster sprite = place(MonsterType.SYNTAX_ERROR_SPRITE, 3, 1, Monster.State.FLEEING);
        sprite.setLastKnownPlayerPosition(game.player().position()); // it was hunting before it ran
        sprite.takeDamage(5);
        for (int i = 0; i < turnsAlready; i++) {
            sprite.countFleeingTurn();
        }

        act(sprite);

        assertEquals(after, sprite.state());
    }

    /**
     * A monster that stops running while it can see the player hunts the player where they are now
     * (#31): with no trail at all (it was frightened before it ever hunted), or with an old one.
     */
    @ParameterizedTest
    @CsvSource({"-1, -1", "9, 2"})
    void aRecoveredMonsterHuntsThePlayerItCanSee(int trailX, int trailY) {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 5, 1, Monster.State.FLEEING);
        rat.setLastKnownPlayerPosition(trailX < 0 ? null : new Position(trailX, trailY));

        act(rat);

        assertEquals(Monster.State.HUNTING, rat.state());
        assertEquals(game.player().position(), rat.lastKnownPlayerPosition());
        assertEquals(3, distanceToPlayer(rat));
    }

    @Test
    void aFrightenedMonsterRunsEvenAtFullHealth() {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 3, 1, Monster.State.HUNTING);
        rat.frighten(3);

        act(rat);

        assertEquals(Monster.State.FLEEING, rat.state());
        assertEquals(2, rat.fearTurns());
        assertEquals(3, distanceToPlayer(rat));
    }

    @Test
    void aCorneredMonsterFightsBack() {
        floor("####", "#@.#", "####");
        Monster sprite = place(MonsterType.SYNTAX_ERROR_SPRITE, 2, 1, Monster.State.FLEEING);
        sprite.takeDamage(5);

        act(sprite);

        assertEquals(1, attacks());
        assertEquals(new Position(2, 1), sprite.position());
    }

    // --- conditions and traits ---

    @Test
    void aStunnedMonsterLosesItsTurn() {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 2, 1, Monster.State.HUNTING);
        rat.applyEffect(EffectType.STUNNED, 2, 0);

        assertEquals(rat.actionCost(), MonsterAi.takeTurn(rat, game));

        assertEquals(0, attacks());
        assertEquals(List.of(), ai.bounds());
    }

    @Test
    void aStationaryMonsterNeverActs() {
        floor(OPEN);
        Monster dummy = place(MonsterType.TRAINING_DUMMY, 2, 1, Monster.State.HUNTING);

        assertEquals(dummy.actionCost(), MonsterAi.takeTurn(dummy, game));

        assertEquals(0, attacks());
        assertEquals(new Position(2, 1), dummy.position());
    }

    /** A hurt regenerating monster heals 1 HP on a roll under 35 (it sleeps, so nothing else rolls). */
    @ParameterizedTest
    @CsvSource({"34, 1", "35, 0"})
    void aRegeneratingMonsterSometimesHeals(int roll, int healed) {
        floor(SPLIT);
        Monster ooze = place(MonsterType.MEMORY_LEAK_OOZE, 6, 1, Monster.State.SLEEPING);
        ooze.takeDamage(5);
        script(roll);

        act(ooze);

        assertEquals(ooze.maxHp() - 5 + healed, ooze.hp());
        assertEquals(List.of(100), ai.bounds());
    }

    @Test
    void aMonsterAtFullHealthDoesNotRollToRegenerate() {
        floor(SPLIT);
        Monster ooze = place(MonsterType.MEMORY_LEAK_OOZE, 6, 1, Monster.State.SLEEPING);

        act(ooze);

        assertEquals(List.of(), ai.bounds());
    }

    @Test
    void aMonsterThatSuccumbsToPoisonDiesBeforeActing() {
        floor(OPEN);
        Monster rat = place(MonsterType.GIANT_RAT, 2, 1, Monster.State.HUNTING);
        rat.takeDamage(rat.maxHp() - 1);
        rat.applyEffect(EffectType.POISONED, 3, 2);

        assertEquals(rat.actionCost(), MonsterAi.takeTurn(rat, game));

        assertFalse(rat.isAlive());
        assertNull(game.monsterAt(new Position(2, 1)));
        assertEquals(0, attacks());
        assertTrue(events.stream().anyMatch(e -> e.type() == GameEvent.Type.CREATURE_DIED));
        assertTrue(game.messages().all().stream().anyMatch(m -> m.text().endsWith("1 poison damage.")));
    }

    @Test
    void aTurnCostsTheMonstersActionCost() {
        floor(OPEN);
        Monster ooze = place(MonsterType.MEMORY_LEAK_OOZE, 6, 1, Monster.State.WANDERING);
        script(0, 0);

        assertEquals(ooze.actionCost(), MonsterAi.takeTurn(ooze, game));
    }
}
