package edu.towson.cosc442.halls7800.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Characterization tests for {@link EffectManager} (Issue #7): how effects are applied and
 * combined, how they tick, and how they change actions, accuracy, damage and incoming hits.
 *
 * <p>Not pinned here: whether haste applied while slowed (or the reverse) is itself added. The
 * code removes the opposite effect and then adds the new one ({@code APPLIED}), but
 * {@link EffectManager.Outcome#CANCELED} is documented as "canceled its opposite and was not
 * itself added" and is never returned. That mismatch needs a decision before it is pinned.
 */
class EffectManagerTest {

    private final EffectManager effects = new EffectManager();
    private final Player player = new Player("Tester", new Position(1, 1));

    // ---- applying ----

    @Test
    void aNewEffectIsApplied() {
        assertEquals(EffectManager.Outcome.APPLIED, effects.apply(EffectType.POISONED, 4, 2));

        assertTrue(effects.has(EffectType.POISONED));
        assertEquals(4, effects.remaining(EffectType.POISONED));
        assertEquals(2, effects.magnitude(EffectType.POISONED));
    }

    @Test
    void anEffectLastsAtLeastOneTurn() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> effects.apply(EffectType.POISONED, 0, 1));

        assertEquals("duration must be at least 1", e.getMessage());
        assertEquals(EffectManager.Outcome.APPLIED, effects.apply(EffectType.POISONED, 1, 1));
    }

    @Test
    void repeatedPoisonIntensifies() {
        effects.apply(EffectType.POISONED, 4, 1);

        assertEquals(EffectManager.Outcome.STACKED, effects.apply(EffectType.POISONED, 2, 1));

        assertEquals(2, effects.magnitude(EffectType.POISONED));
        assertEquals(4, effects.remaining(EffectType.POISONED));
    }

    @Test
    void intensifyingKeepsTheLongerDuration() {
        effects.apply(EffectType.POISONED, 2, 1);

        effects.apply(EffectType.POISONED, 6, 3);

        assertEquals(6, effects.remaining(EffectType.POISONED));
        assertEquals(4, effects.magnitude(EffectType.POISONED));
    }

    /** REFRESH (burning, weakened, blinded, confused, wet): the longer duration and the larger magnitude. */
    @ParameterizedTest
    @CsvSource({
        "4, 1, 2, 3, 4, 3",
        "2, 3, 6, 1, 6, 3",
    })
    void refreshingKeepsTheLongerDurationAndTheStrongerMagnitude(int firstTurns, int firstStrength,
            int secondTurns, int secondStrength, int turns, int strength) {
        effects.apply(EffectType.BURNING, firstTurns, firstStrength);

        assertEquals(EffectManager.Outcome.STACKED, effects.apply(EffectType.BURNING, secondTurns, secondStrength));

        assertEquals(turns, effects.remaining(EffectType.BURNING));
        assertEquals(strength, effects.magnitude(EffectType.BURNING));
    }

    @Test
    void extendingAddsTheDurationsAndKeepsTheStrongerMagnitude() {
        effects.apply(EffectType.SLOWED, 4, 1);

        assertEquals(EffectManager.Outcome.STACKED, effects.apply(EffectType.SLOWED, 3, 2));
        effects.apply(EffectType.SLOWED, 1, 1);

        assertEquals(8, effects.remaining(EffectType.SLOWED));
        assertEquals(2, effects.magnitude(EffectType.SLOWED));
    }

    @Test
    void noEffectLastsLongerThanTheMaximum() {
        effects.apply(EffectType.SLOWED, 40, 0);
        effects.apply(EffectType.SLOWED, 40, 0);

        assertEquals(EffectType.MAX_DURATION, effects.remaining(EffectType.SLOWED));
    }

    @Test
    void aStunCannotBeRenewedWhileItLasts() {
        effects.apply(EffectType.STUNNED, 2, 0);

        assertEquals(EffectManager.Outcome.RESISTED, effects.apply(EffectType.STUNNED, 5, 0));

        assertEquals(2, effects.remaining(EffectType.STUNNED));
    }

    @Test
    void aWetCreatureCannotCatchFire() {
        effects.apply(EffectType.WET, 3, 0);

        assertEquals(EffectManager.Outcome.RESISTED, effects.apply(EffectType.BURNING, 4, 2));

        assertFalse(effects.has(EffectType.BURNING));
    }

    @Test
    void gettingWetPutsOutFire() {
        effects.apply(EffectType.BURNING, 4, 2);

        effects.apply(EffectType.WET, 3, 0);

        assertFalse(effects.has(EffectType.BURNING));
        assertTrue(effects.has(EffectType.WET));
    }

    @Test
    void hasteEndsASlow() {
        effects.apply(EffectType.SLOWED, 4, 0);

        effects.apply(EffectType.HASTED, 4, 0);

        assertFalse(effects.has(EffectType.SLOWED));
    }

    @Test
    void aSlowEndsHaste() {
        effects.apply(EffectType.HASTED, 4, 0);

        effects.apply(EffectType.SLOWED, 4, 0);

        assertFalse(effects.has(EffectType.HASTED));
    }

    // ---- ticking ----

    @Test
    void poisonHurtsEachTurn() {
        effects.apply(EffectType.POISONED, 3, 2);

        List<String> messages = effects.tick(player, Terrain.FLOOR);

        assertEquals(List.of("You suffer 2 poison damage."), messages);
        assertEquals(Player.STARTING_HP - 2, player.hp());
        assertEquals(2, effects.remaining(EffectType.POISONED));
    }

    @Test
    void fireBurnsEachTurn() {
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(2, 1), false);
        rat.effects().apply(EffectType.BURNING, 3, 2);

        List<String> messages = rat.effects().tick(rat, Terrain.FLOOR);

        assertEquals(List.of("The giant rat burns for 2."), messages);
        assertEquals(MonsterType.GIANT_RAT.maxHp() - 2, rat.hp());
    }

    @Test
    void waterPutsOutFireBeforeItBurns() {
        effects.apply(EffectType.BURNING, 3, 2);

        List<String> messages = effects.tick(player, Terrain.WATER);

        assertEquals(List.of("You douse the flames in the water."), messages);
        assertEquals(Player.STARTING_HP, player.hp());
        assertFalse(effects.has(EffectType.BURNING));
    }

    @Test
    void waterDoesNothingWithoutFire() {
        effects.apply(EffectType.HASTED, 3, 0);

        assertEquals(List.of(), effects.tick(player, Terrain.WATER));
    }

    @Test
    void regenerationHealsEachTurn() {
        player.takeDamage(5);
        effects.apply(EffectType.REGENERATING, 3, 2);

        assertEquals(List.of(), effects.tick(player, Terrain.FLOOR));

        assertEquals(Player.STARTING_HP - 3, player.hp());
    }

    @Test
    void anEffectEndsWhenItsTurnsRunOut() {
        effects.apply(EffectType.CONFUSED, 2, 0);

        assertEquals(List.of(), effects.tick(player, Terrain.FLOOR));
        List<String> messages = effects.tick(player, Terrain.FLOOR);

        assertEquals(List.of("You are thinking clearly again."), messages);
        assertFalse(effects.has(EffectType.CONFUSED));
    }

    @Test
    void nothingMoreHappensAfterTheOwnerDies() {
        player.takeDamage(Player.STARTING_HP - 1);
        effects.apply(EffectType.POISONED, 3, 1);
        effects.apply(EffectType.BURNING, 3, 1);

        List<String> messages = effects.tick(player, Terrain.FLOOR);

        assertEquals(List.of("You suffer 1 poison damage."), messages);
        assertEquals(3, effects.remaining(EffectType.BURNING));
    }

    // ---- what effects change ----

    @ParameterizedTest
    @CsvSource({
        "100, , 100",
        "100, HASTED, 50",
        "100, SLOWED, 200",
        "1, HASTED, 1",
    })
    void hasteAndSlowChangeHowLongActionsTake(int base, EffectType effect, int cost) {
        if (effect != null) {
            effects.apply(effect, 5, 0);
        }

        assertEquals(cost, effects.modifyActionCost(base));
    }

    @Test
    void blindnessLowersAccuracy() {
        assertEquals(0, effects.accuracyModifier());

        effects.apply(EffectType.BLINDED, 5, 0);

        assertEquals(-4, effects.accuracyModifier());
    }

    @Test
    void weaknessCutsDamageByAThird() {
        assertEquals(100, effects.damagePercent());

        effects.apply(EffectType.WEAKENED, 5, 0);

        assertEquals(67, effects.damagePercent());
    }

    // ---- shields ----

    @ParameterizedTest
    @CsvSource({
        "3, 5, 0, 2",   // the shield soaks it all and holds
        "5, 5, 0, 0",   // exactly used up: the shield breaks
        "7, 5, 2, 0",   // the rest gets through
    })
    void aShieldSoaksUpDamageUntilItBreaks(int damage, int shield, int through, int left) {
        effects.apply(EffectType.SHIELDED, 10, shield);

        assertEquals(through, effects.absorb(damage));

        assertEquals(left, effects.magnitude(EffectType.SHIELDED));
        assertEquals(left > 0, effects.has(EffectType.SHIELDED));
    }

    @Test
    void withoutAShieldDamageGoesThrough() {
        assertEquals(4, effects.absorb(4));
    }

    @Test
    void noDamageLeavesAnEmptyShieldInPlace() {
        effects.apply(EffectType.SHIELDED, 10, 0);

        assertEquals(0, effects.absorb(0));

        assertTrue(effects.has(EffectType.SHIELDED));
    }

    // ---- reading and removing ----

    @Test
    void anInactiveEffectHasNoStrengthOrTurns() {
        assertFalse(effects.has(EffectType.POISONED));
        assertEquals(0, effects.magnitude(EffectType.POISONED));
        assertEquals(0, effects.remaining(EffectType.POISONED));
    }

    @Test
    void removingSaysWhetherTheEffectWasActive() {
        effects.apply(EffectType.POISONED, 3, 1);

        assertTrue(effects.remove(EffectType.POISONED));
        assertFalse(effects.remove(EffectType.POISONED));
        assertFalse(effects.has(EffectType.POISONED));
    }

    @Test
    void curingRemovesOnlyHarmfulEffectsAndCountsThem() {
        effects.apply(EffectType.POISONED, 3, 1);
        effects.apply(EffectType.CONFUSED, 3, 0);
        effects.apply(EffectType.HASTED, 3, 0);

        assertEquals(2, effects.cureHarmful());

        assertFalse(effects.has(EffectType.POISONED));
        assertFalse(effects.has(EffectType.CONFUSED));
        assertTrue(effects.has(EffectType.HASTED));
    }

    @Test
    void clearingRemovesEverything() {
        effects.apply(EffectType.POISONED, 3, 1);
        effects.apply(EffectType.HASTED, 3, 0);
        assertFalse(effects.isEmpty());

        effects.clear();

        assertTrue(effects.isEmpty());
    }

    @Test
    void activeEffectsAreListedInTypeOrderAsCopies() {
        effects.apply(EffectType.HASTED, 3, 0);
        effects.apply(EffectType.POISONED, 4, 2);

        List<StatusEffect> active = effects.active();
        active.get(0).setRemaining(1);

        assertEquals(List.of(EffectType.POISONED, EffectType.HASTED), active.stream().map(StatusEffect::type).toList());
        assertEquals(2, active.get(0).magnitude());
        assertEquals(4, effects.remaining(EffectType.POISONED));
    }
}
