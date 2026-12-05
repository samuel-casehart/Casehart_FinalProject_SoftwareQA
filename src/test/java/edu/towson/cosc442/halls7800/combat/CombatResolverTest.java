package edu.towson.cosc442.halls7800.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CombatResolverTest {

    /**
     * A bite that always deals exactly 3 physical damage, never crits, and poisons on a roll
     * below 50.
     */
    private static final AttackProfile POISON_BITE = new AttackProfile(10, 3, 3, DamageType.PHYSICAL, 0,
            EffectType.POISONED, 50, 4, 1, "bite");

    private final Player player = new Player("Tester", new Position(1, 1));
    private final Monster goblin = new Monster(MonsterType.OFF_BY_ONE_GOBLIN, new Position(2, 1), false);

    @Test
    void hitDealsRolledDamageMinusArmor() {
        // hit roll 10, no crit (50), damage roll index 3 -> 4, armor roll 1
        ScriptedRng rng = new ScriptedRng(10, 50, 3, 1);

        AttackResult result = CombatResolver.resolve(player, goblin, player.meleeAttack(), rng);

        assertTrue(result.hit());
        assertEquals(3, result.damage());
        assertEquals(MonsterType.OFF_BY_ONE_GOBLIN.maxHp() - 3, goblin.hp());
    }

    /** Bug 1 in BUGS.md (Issue #5): a hit the shield soaks up completely must not poison. */
    @Test
    void fullyAbsorbedHitDoesNotPoison() {
        player.applyEffect(EffectType.SHIELDED, 10, 5);
        // hit roll 0, no crit (50), damage roll 0 -> 3, then a poison roll of 0 that must not be used
        ScriptedRng rng = new ScriptedRng(0, 50, 0, 0);

        AttackResult result = CombatResolver.resolve(goblin, player, POISON_BITE, rng);

        assertTrue(result.hit());
        assertEquals(0, result.damage());
        assertEquals(3, result.absorbed());
        assertNull(result.inflicted());
        assertFalse(player.effects().has(EffectType.POISONED));
        assertEquals(1, rng.remaining(), "no poison roll should be made when no damage got through");
        assertEquals(2, player.effects().magnitude(EffectType.SHIELDED));
    }

    @Test
    void partlyAbsorbedHitCanStillPoison() {
        player.applyEffect(EffectType.SHIELDED, 10, 2);
        // hit roll 0, no crit (50), damage roll 0 -> 3, poison roll 0 (below 50)
        ScriptedRng rng = new ScriptedRng(0, 50, 0, 0);

        AttackResult result = CombatResolver.resolve(goblin, player, POISON_BITE, rng);

        assertEquals(1, result.damage());
        assertEquals(2, result.absorbed());
        assertEquals(EffectType.POISONED, result.inflicted());
        assertTrue(player.effects().has(EffectType.POISONED));
        assertFalse(player.effects().has(EffectType.SHIELDED), "a shield with no points left breaks");
    }

    @Test
    void unshieldedHitPoisonsBelowTheEffectChance() {
        // hit roll 0, no crit (50), damage roll 0 -> 3, poison roll 49 (just below 50)
        ScriptedRng rng = new ScriptedRng(0, 50, 0, 49);

        AttackResult result = CombatResolver.resolve(goblin, player, POISON_BITE, rng);

        assertEquals(3, result.damage());
        assertEquals(EffectType.POISONED, result.inflicted());
        assertEquals(Player.STARTING_HP - 3, player.hp());
    }

    @Test
    void unshieldedHitDoesNotPoisonAtTheEffectChance() {
        // hit roll 0, no crit (50), damage roll 0 -> 3, poison roll 50 (not below 50)
        ScriptedRng rng = new ScriptedRng(0, 50, 0, 50);

        AttackResult result = CombatResolver.resolve(goblin, player, POISON_BITE, rng);

        assertEquals(3, result.damage());
        assertNull(result.inflicted());
        assertFalse(player.effects().has(EffectType.POISONED));
    }

    @Test
    void aSecondPoisoningStacksAndIsReported() {
        player.applyEffect(EffectType.POISONED, 4, 1);
        // hit roll 0, no crit (50), damage roll 0 -> 3, poison roll 0
        ScriptedRng rng = new ScriptedRng(0, 50, 0, 0);

        AttackResult result = CombatResolver.resolve(goblin, player, POISON_BITE, rng);

        assertEquals(EffectType.POISONED, result.inflicted());
        assertEquals(2, player.effects().magnitude(EffectType.POISONED));
    }

    @Test
    void aResistedEffectIsNotReported() {
        player.applyEffect(EffectType.STUNNED, 2, 0);
        AttackProfile stunningBlow = new AttackProfile(3, 3, 3, DamageType.PHYSICAL, 0,
                EffectType.STUNNED, 100, 2, 0, "clubs");
        // a stunned defender is always hit (no hit roll): no crit (50), damage roll 0 -> 3, stun roll 0
        ScriptedRng rng = new ScriptedRng(50, 0, 0);

        AttackResult result = CombatResolver.resolve(goblin, player, stunningBlow, rng);

        assertEquals(3, result.damage());
        assertNull(result.inflicted(), "an already-stunned defender resists a second stun");
    }

    @Test
    void immuneDefenderTakesNoDamage() {
        Monster construct = new Monster(MonsterType.STACK_OVERFLOW_CONSTRUCT, new Position(2, 1), true);
        AttackProfile venom = new AttackProfile(3, 3, 3, DamageType.POISON, 0, null, 0, 0, 0, "spits");
        // asleep: always hit and always critical (no hit or crit roll); damage roll 0 -> 3
        ScriptedRng rng = new ScriptedRng(0);

        AttackResult result = CombatResolver.resolve(goblin, construct, venom, rng);

        assertTrue(result.immune());
        assertEquals(0, result.damage());
        assertEquals(MonsterType.STACK_OVERFLOW_CONSTRUCT.maxHp(), construct.hp());
    }

    @ParameterizedTest(name = "accuracy {0} vs evasion {1} -> {2}%")
    @CsvSource({"3, 3, 70", "5, 3, 80", "1, 3, 60", "16, 3, 95", "20, 3, 95", "0, 10, 20", "0, 30, 5"})
    void hitChanceIsSeventyPlusFivePerPointWithinLimits(int accuracy, int evasion, int expected) {
        assertEquals(expected, CombatResolver.hitChance(accuracy, evasion));
    }

    /** Accuracy 3 against the player's evasion 3: a 70% chance, so rolls 0-69 hit. */
    @ParameterizedTest(name = "hit roll {0} -> hit {1}")
    @CsvSource({"69, true", "70, false"})
    void hitRollIsComparedWithTheHitChance(int roll, boolean hits) {
        AttackProfile plain = new AttackProfile(3, 3, 3, DamageType.PHYSICAL, 0, null, 0, 0, 0, "hits");
        // hit roll, then (only on a hit) no crit (50) and damage roll 0 -> 3
        ScriptedRng rng = new ScriptedRng(roll, 50, 0);

        AttackResult result = CombatResolver.resolve(goblin, player, plain, rng);

        assertEquals(hits, result.hit());
        assertEquals(hits ? Player.STARTING_HP - 3 : Player.STARTING_HP, player.hp());
    }

    @ParameterizedTest(name = "defender at {0} hp -> killed {1}")
    @CsvSource({"3, true", "4, false"})
    void aHitThatDropsTheDefenderToZeroKillsIt(int hpBefore, boolean killed) {
        player.takeDamage(Player.STARTING_HP - hpBefore);
        AttackProfile plain = new AttackProfile(3, 3, 3, DamageType.PHYSICAL, 0, null, 0, 0, 0, "hits");
        // hit roll 0, no crit (50), damage roll 0 -> 3
        ScriptedRng rng = new ScriptedRng(0, 50, 0);

        AttackResult result = CombatResolver.resolve(goblin, player, plain, rng);

        assertEquals(killed, result.killed());
        assertEquals(hpBefore - 3, player.hp());
    }

    /** Blindness costs 4 accuracy: 3 - 4 = -1 against evasion 3 is a 50% chance, so roll 50 misses. */
    @Test
    void blindedAttackerIsLessAccurate() {
        goblin.applyEffect(EffectType.BLINDED, 5, 0);
        AttackProfile plain = new AttackProfile(3, 3, 3, DamageType.PHYSICAL, 0, null, 0, 0, 0, "hits");
        ScriptedRng rng = new ScriptedRng(50);

        AttackResult result = CombatResolver.resolve(goblin, player, plain, rng);

        assertFalse(result.hit());
    }

    /** With a 20% crit chance, rolls 0-19 crit. A crit deals 1.5x damage, rounded up: 3 -> 5. */
    @ParameterizedTest(name = "crit roll {0} -> damage {1}")
    @CsvSource({"19, 5", "20, 3"})
    void critRollIsComparedWithTheCritChance(int critRoll, int expectedDamage) {
        AttackProfile sharp = new AttackProfile(3, 3, 3, DamageType.PHYSICAL, 20, null, 0, 0, 0, "slashes");
        // hit roll 0, crit roll, damage roll 0 -> 3
        ScriptedRng rng = new ScriptedRng(0, critRoll, 0);

        AttackResult result = CombatResolver.resolve(goblin, player, sharp, rng);

        assertEquals(critRoll < 20, result.critical());
        assertEquals(expectedDamage, result.damage());
    }
}
