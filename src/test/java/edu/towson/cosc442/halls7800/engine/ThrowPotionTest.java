package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.effect.StatusEffect;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Throwable Potions (Issue #8, {@code FEATURES.md} Option A). Each test names the acceptance
 * criterion it checks.
 *
 * <p>The player stands at the west end of a corridor with a sleeping monster three tiles east.
 * Effects tick at the start of a monster's own turn, and a giant rat moves at the player's speed, so
 * after a throw the rat takes one turn: every effect it received shows one turn fewer than was
 * applied, and poison has already hurt it once.
 */
class ThrowPotionTest {

    private static final Position TARGET = new Position(4, 1);

    private GameSession game;

    @BeforeEach
    void setUp() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Corridor",
                        "############",
                        "#@.........#",
                        "############");
        game = new GameSession(1L, source, "Tester");
    }

    // ----- criterion 1: throwing like a dart -----

    @Test
    void c1_aPotionIsThrownWithTheThrowCommandAndTakesOneTurn() {
        int slot = give(new Potion(Potion.Kind.POISON, 3));
        addMonster(MonsterType.GIANT_RAT, TARGET);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertTrue(result.performed());
        assertEquals(1, game.turn());
        assertEquals(2, game.player().inventory().get(slot).quantity(), "exactly one potion leaves the stack");
    }

    @Test
    void c1_theLastPotionOfAStackLeavesThePack() {
        int slot = give(new Potion(Potion.Kind.POISON, 1));
        int packSize = game.player().inventory().size();
        addMonster(MonsterType.GIANT_RAT, TARGET);

        game.submit(new ThrowCommand(slot));

        assertEquals(packSize - 1, game.player().inventory().size());
    }

    @Test
    void c1_aPotionIsRefusedWhenNothingIsInRange() {
        int slot = give(new Potion(Potion.Kind.POISON, 1));
        addMonster(MonsterType.GIANT_RAT, new Position(1 + ThrownWeapon.RANGE + 1, 1));

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertFalse(result.performed());
        assertEquals("There is nothing in range to throw at.", result.message());
        assertEquals(0, game.turn());
        assertEquals(1, game.player().inventory().get(slot).quantity());
    }

    @Test
    void c1_aPotionReachesATargetAtExactlyTheThrowingRange() {
        int slot = give(new Potion(Potion.Kind.POISON, 1));
        Monster rat = addMonster(MonsterType.GIANT_RAT, new Position(1 + ThrownWeapon.RANGE, 1));

        game.submit(new ThrowCommand(slot));

        assertTrue(rat.effects().has(EffectType.POISONED));
    }

    // ----- criterion 2: never misses, always shatters -----

    @Test
    void c2_aThrownPotionDoesNotStayOnTheFloor() {
        int slot = give(new Potion(Potion.Kind.HEALING, 1));
        addMonster(MonsterType.GIANT_RAT, TARGET);

        game.submit(new ThrowCommand(slot));

        assertTrue(game.itemsAt(TARGET).isEmpty());
    }

    /** A chasm blocks the flight but not the view, so the potion falls short. */
    @Test
    void c2_aBlockedPotionShattersWhereItStopsAndAffectsNoCreature() {
        game.floor().setTerrain(new Position(3, 1), Terrain.CHASM);
        int slot = give(new Potion(Potion.Kind.POISON, 1));
        Monster rat = addMonster(MonsterType.GIANT_RAT, TARGET);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertTrue(result.performed());
        assertFalse(rat.effects().has(EffectType.POISONED));
        assertTrue(game.itemsAt(new Position(2, 1)).isEmpty(), "the potion shatters, it is not left lying");
        assertTrue(result.message().contains("falls short"), result.message());
    }

    // ----- criterion 3: effects on the monster hit -----

    @Test
    void c3_poisonPoisonsTheMonsterForSixTurnsAtStrengthTwo() {
        Monster rat = throwAtRat(Potion.Kind.POISON);

        StatusEffect poison = effect(rat, EffectType.POISONED);
        assertEquals(6 - 1, poison.remaining());
        assertEquals(2, poison.magnitude());
        assertEquals(MonsterType.GIANT_RAT.maxHp() - 2, rat.hp(), "poison at strength 2 has hurt it once");
    }

    @Test
    void c3_confusionConfusesTheMonsterForEightTurns() {
        Monster rat = throwAtRat(Potion.Kind.CONFUSION);

        assertEquals(8 - 1, effect(rat, EffectType.CONFUSED).remaining());
    }

    @Test
    void c3_blindnessBlindsTheMonsterForTenTurns() {
        Monster rat = throwAtRat(Potion.Kind.BLINDNESS);

        assertEquals(10 - 1, effect(rat, EffectType.BLINDED).remaining());
    }

    @Test
    void c3_liquidFireSetsTheMonsterOnFire() {
        Monster rat = throwAtRat(Potion.Kind.LIQUID_FIRE);

        assertTrue(rat.effects().has(EffectType.BURNING));
    }

    @ParameterizedTest
    @EnumSource(value = Potion.Kind.class, names = {"HEALING", "VITALITY", "HASTE", "SHIELDING", "CLEANSING",
        "REGENERATION"})
    void c3_anyOtherPotionIsWastedAndHasNoEffect(Potion.Kind kind) {
        int slot = give(new Potion(kind, 1));
        Monster rat = addMonster(MonsterType.GIANT_RAT, TARGET);
        rat.takeDamage(2);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertTrue(rat.effects().active().isEmpty());
        assertEquals(MonsterType.GIANT_RAT.maxHp() - 2, rat.hp(), "a wasted healing potion does not heal");
        assertTrue(result.message().contains("wasted"), result.message());
    }

    // ----- criterion 4: existing effect rules -----

    @Test
    void c4_aPoisonImmuneMonsterIsNotPoisoned() {
        Monster construct = throwAt(Potion.Kind.POISON, MonsterType.STACK_OVERFLOW_CONSTRUCT);

        assertFalse(construct.effects().has(EffectType.POISONED));
    }

    @Test
    void c4_aFireImmuneMonsterIsNotSetOnFire() {
        Monster elemental = throwAt(Potion.Kind.LIQUID_FIRE, MonsterType.FIREWALL_ELEMENTAL);

        assertFalse(elemental.effects().has(EffectType.BURNING));
    }

    @Test
    void c4_aWetMonsterCannotBeSetOnFire() {
        int slot = give(new Potion(Potion.Kind.LIQUID_FIRE, 1));
        Monster rat = addMonster(MonsterType.GIANT_RAT, TARGET);
        rat.applyEffect(EffectType.WET, 20, 0);

        game.submit(new ThrowCommand(slot));

        assertFalse(rat.effects().has(EffectType.BURNING));
    }

    @Test
    void c4_aSecondPoisoningStacksAsItDoesToday() {
        int slot = give(new Potion(Potion.Kind.POISON, 2));
        Monster rat = addMonster(MonsterType.GIANT_RAT, TARGET);

        game.submit(new ThrowCommand(slot));
        game.submit(new ThrowCommand(slot));

        assertEquals(4, effect(rat, EffectType.POISONED).magnitude(), "poison intensifies: 2 + 2");
    }

    // ----- criterion 5: liquid fire ignites tall grass -----

    @Test
    void c5_liquidFireIgnitesTallGrassUnderTheMonsterItHits() {
        game.floor().setTerrain(TARGET, Terrain.TALL_GRASS);

        throwAtRat(Potion.Kind.LIQUID_FIRE);

        assertTrue(game.contents().fireAt(TARGET) > 0, "the grass under the rat should be burning");
    }

    /** The chasm is next to the player, so the flight stops at once and the potion shatters at the player's feet. */
    @Test
    void c5_liquidFireIgnitesTallGrassWhereItFallsShort() {
        Position feet = game.player().position();
        game.floor().setTerrain(feet, Terrain.TALL_GRASS);
        game.floor().setTerrain(new Position(2, 1), Terrain.CHASM);
        int slot = give(new Potion(Potion.Kind.LIQUID_FIRE, 1));
        addMonster(MonsterType.GIANT_RAT, new Position(3, 1));

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertTrue(result.message().contains("falls short"), result.message());
        assertTrue(game.contents().fireAt(feet) > 0, "the grass where the potion shattered should be burning");
    }

    // ----- criterion 6: identification -----

    @Test
    void c6_aHarmfulPotionThatTakesEffectIsIdentified() {
        assertFalse(game.identification().isKnown(Potion.Kind.CONFUSION));

        throwAtRat(Potion.Kind.CONFUSION);

        assertTrue(game.identification().isKnown(Potion.Kind.CONFUSION));
    }

    @Test
    void c6_aBeneficialPotionIsNotIdentified() {
        throwAtRat(Potion.Kind.HASTE);

        assertFalse(game.identification().isKnown(Potion.Kind.HASTE));
    }

    @Test
    void c6_aHarmfulPotionWithNoEffectIsNotIdentified() {
        throwAt(Potion.Kind.POISON, MonsterType.STACK_OVERFLOW_CONSTRUCT);

        assertFalse(game.identification().isKnown(Potion.Kind.POISON));
    }

    @Test
    void c6_aPotionThatFallsShortIsNotIdentified() {
        game.floor().setTerrain(new Position(3, 1), Terrain.CHASM);
        int slot = give(new Potion(Potion.Kind.BLINDNESS, 1));
        addMonster(MonsterType.GIANT_RAT, TARGET);

        game.submit(new ThrowCommand(slot));

        assertFalse(game.identification().isKnown(Potion.Kind.BLINDNESS));
    }

    // ----- criterion 7: the target wakes up -----

    @Test
    void c7_aMonsterHitByAPotionWakesAndHunts() {
        Monster rat = throwAtRat(Potion.Kind.POISON);

        assertEquals(Monster.State.HUNTING, rat.state());
    }

    @Test
    void c7_aMonsterHitByAWastedPotionStillWakesAndHunts() {
        Monster rat = throwAtRat(Potion.Kind.HEALING);

        assertEquals(Monster.State.HUNTING, rat.state());
    }

    // ----- messages -----

    @Test
    void anUnknownHarmfulPotionThatTakesEffectIsNamedAfterwards() {
        String color = game.identification().colorOf(Potion.Kind.POISON);
        int slot = give(new Potion(Potion.Kind.POISON, 1));
        addMonster(MonsterType.GIANT_RAT, TARGET);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertEquals("The " + color + " potion shatters on the giant rat! The giant rat is poisoned. "
                + "It was a potion of poison!", result.message());
    }

    @Test
    void aKnownPotionIsNotAnnouncedAgain() {
        game.identification().learn(Potion.Kind.CONFUSION);
        int slot = give(new Potion(Potion.Kind.CONFUSION, 1));
        addMonster(MonsterType.GIANT_RAT, TARGET);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertEquals("The potion of confusion shatters on the giant rat! The giant rat is confused.",
                result.message());
    }

    @Test
    void aWastedPotionSaysSo() {
        String color = game.identification().colorOf(Potion.Kind.HASTE);
        int slot = give(new Potion(Potion.Kind.HASTE, 1));
        addMonster(MonsterType.GIANT_RAT, TARGET);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertEquals("The " + color + " potion shatters on the giant rat! The potion is wasted.", result.message());
    }

    @Test
    void anImmuneMonsterIsUnaffected() {
        String color = game.identification().colorOf(Potion.Kind.POISON);
        int slot = give(new Potion(Potion.Kind.POISON, 1));
        addMonster(MonsterType.STACK_OVERFLOW_CONSTRUCT, TARGET);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertEquals("The " + color + " potion shatters on the stack-overflow construct! "
                + "The stack-overflow construct is unaffected.", result.message());
    }

    @Test
    void liquidFireSaysTheMonsterBurstsIntoFlame() {
        game.identification().learn(Potion.Kind.LIQUID_FIRE);
        int slot = give(new Potion(Potion.Kind.LIQUID_FIRE, 1));
        addMonster(MonsterType.GIANT_RAT, TARGET);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertEquals("The potion of liquid fire shatters on the giant rat! The giant rat bursts into flame!",
                result.message());
    }

    @Test
    void blindnessSaysTheMonsterIsBlinded() {
        game.identification().learn(Potion.Kind.BLINDNESS);
        int slot = give(new Potion(Potion.Kind.BLINDNESS, 1));
        addMonster(MonsterType.GIANT_RAT, TARGET);

        CommandResult result = game.submit(new ThrowCommand(slot));

        assertEquals("The potion of blindness shatters on the giant rat! The giant rat is blinded.",
                result.message());
    }

    /**
     * Like a dart, the potion tells the monster where the player is at once. This calls
     * {@link PotionThrow} directly, because within a full turn the monster's own turn would also
     * record the position (its perception range is longer than throwing range).
     */
    @Test
    void c7_theMonsterHitKnowsAtOnceWhereThePotionCameFrom() {
        int slot = give(new Potion(Potion.Kind.HEALING, 1));
        Monster rat = addMonster(MonsterType.GIANT_RAT, TARGET);

        PotionThrow.execute(game, (Potion) game.player().inventory().get(slot), rat);

        assertEquals(new Position(1, 1), rat.lastKnownPlayerPosition());
        assertEquals(Monster.State.HUNTING, rat.state());
    }

    // ----- helpers -----

    private Monster throwAtRat(Potion.Kind kind) {
        return throwAt(kind, MonsterType.GIANT_RAT);
    }

    private Monster throwAt(Potion.Kind kind, MonsterType type) {
        int slot = give(new Potion(kind, 1));
        Monster monster = addMonster(type, TARGET);
        CommandResult result = game.submit(new ThrowCommand(slot));
        assertTrue(result.performed(), result.message());
        return monster;
    }

    private static StatusEffect effect(Monster monster, EffectType type) {
        StatusEffect found = monster.effects().active().stream().filter(e -> e.type() == type).findFirst()
                .orElse(null);
        assertTrue(found != null, monster.type() + " should be " + type);
        return found;
    }

    /**
     * Adds an item to the pack and returns its slot. A healing potion joins the starting kit's
     * healing potion, so the slot is that of the stack the item ended up in.
     */
    private int give(Item item) {
        game.player().inventory().add(item);
        java.util.List<Item> items = game.player().inventory().items();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == item || items.get(i).canStackWith(item)) {
                return i;
            }
        }
        throw new AssertionError("item not in the pack");
    }

    private Monster addMonster(MonsterType type, Position at) {
        Monster monster = new Monster(type, at, true);
        game.addMonster(monster);
        game.refreshVisibility();
        return monster;
    }
}
