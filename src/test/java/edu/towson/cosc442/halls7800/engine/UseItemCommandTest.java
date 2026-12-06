package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Food;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.item.Wand;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.progression.Achievement;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Characterization tests for {@link UseItemCommand} (Issue #7): wielding, wearing, drinking,
 * reading, eating, the Diploma's way home, and items that cannot be used.
 *
 * <p>The player starts in a 12 x 2 room at (1,1) with the starting kit: a wielded +0 dagger, a worn
 * +0 TU hoodie, a trail ration, an energy bar and a known potion of healing.
 */
class UseItemCommandTest {

    private GameSession game;
    private Player player;

    @BeforeEach
    void setUp() {
        game = new GameSession(7L, new FixedFloorSource().add("Room",
                "##############",
                "#@...........#",
                "#............#",
                "##############"), "Tester");
        player = game.player();
    }

    /** Puts an item in the pack and returns the slot of the stack it ended up in. */
    private int give(Item item) {
        player.inventory().add(item);
        for (int i = 0; i < player.inventory().size(); i++) {
            Item there = player.inventory().get(i);
            if (there == item || (there.getClass() == item.getClass() && there.canStackWith(item))) {
                return i;
            }
        }
        throw new AssertionError("item not in pack");
    }

    private CommandResult use(Item item) {
        return new UseItemCommand(give(item)).execute(game);
    }

    private CommandResult acted(String message) {
        return CommandResult.acted(player.actionCost(), message);
    }

    // ---- basics ----

    @Test
    void theCommandEncodesItsSlot() {
        assertEquals("U:3", new UseItemCommand(3).encode());
    }

    @Test
    void anEmptySlotCannotBeUsed() {
        assertEquals(CommandResult.rejected("You don't have that item."), new UseItemCommand(20).execute(game));
    }

    @Test
    void usingAnItemIsRecordedForReplay() {
        game.submit(new UseItemCommand(2));

        assertEquals("U:2", game.recording().get(game.recording().size() - 1));
    }

    // ---- weapons ----

    @Test
    void wieldingAKnownWeaponSwapsItIn() {
        Weapon sword = new Weapon(Weapon.Kind.SHORT_SWORD, 1, true);

        CommandResult result = use(sword);

        assertEquals(acted("You wield a +1 short sword."), result);
        assertSame(sword, player.weapon());
    }

    @Test
    void wieldingAnUnknownWellMadeWeaponSaysSoAndRevealsIt() {
        Weapon sword = new Weapon(Weapon.Kind.SHORT_SWORD, 2, false);

        CommandResult result = use(sword);

        assertEquals(acted("You wield a +2 short sword. It feels unusually well made."), result);
        assertTrue(sword.isKnown());
    }

    @Test
    void anUnknownPlainWeaponIsJustWielded() {
        CommandResult result = use(new Weapon(Weapon.Kind.SHORT_SWORD, 0, false));

        assertEquals(acted("You wield a +0 short sword."), result);
    }

    @Test
    void wieldingACursedWeaponRevealsTheCurseAndEarnsAnAchievement() {
        Weapon sword = new Weapon(Weapon.Kind.SHORT_SWORD, -1, false);

        CommandResult result = use(sword);

        assertEquals(acted("You wield a -1 short sword. It tightens around you with a sickly glow. It's cursed!"),
                result);
        assertTrue(game.achievements().earned().contains(Achievement.WORKS_ON_MY_MACHINE));
    }

    @Test
    void equippingIsAnnouncedToListeners() {
        List<GameEvent> events = new ArrayList<>();
        game.events().subscribe(events::add);

        use(new Weapon(Weapon.Kind.SHORT_SWORD, 0, true));

        assertEquals(GameEvent.Type.ITEM_EQUIPPED, events.get(0).type());
    }

    @Test
    void usingTheWieldedWeaponPutsItAway() {
        CommandResult result = new UseItemCommand(0).execute(game);

        assertEquals(acted("You put away your +0 dagger."), result);
        assertNull(player.weapon());
    }

    @Test
    void aCursedWeaponCannotBeSwappedOut() {
        Weapon cursed = new Weapon(Weapon.Kind.SHORT_SWORD, -1, true);
        use(cursed);

        CommandResult result = new UseItemCommand(0).execute(game);

        assertEquals(CommandResult.rejected("Your -1 short sword is cursed and welded to your hand!"), result);
        assertSame(cursed, player.weapon());
    }

    // ---- armor ----

    @Test
    void puttingOnArmorTakesTwiceAsLong() {
        Armor leather = new Armor(Armor.Kind.LEATHER, 1, true);

        CommandResult result = use(leather);

        assertEquals(CommandResult.acted(player.actionCost() * 2, "You put on a +1 leather armor."), result);
        assertSame(leather, player.wornArmor());
    }

    @Test
    void takingOffArmorTakesTwiceAsLong() {
        CommandResult result = new UseItemCommand(1).execute(game);

        assertEquals(CommandResult.acted(player.actionCost() * 2, "You take off your +0 worn TU hoodie."), result);
        assertNull(player.wornArmor());
    }

    @Test
    void cursedArmorWillNotComeOff() {
        Armor cursed = new Armor(Armor.Kind.LEATHER, -2, false);
        use(cursed);

        CommandResult result = new UseItemCommand(1).execute(game);

        assertEquals(CommandResult.rejected("Your -2 leather armor is cursed and won't come off!"), result);
        assertSame(cursed, player.wornArmor());
    }

    // ---- potions ----

    @Test
    void drinkingUsesOnePotionAndIsCounted() {
        int slot = give(new Potion(Potion.Kind.HEALING, 2));
        assertEquals(3, player.inventory().get(slot).quantity());

        new UseItemCommand(slot).execute(game);

        assertEquals(2, player.inventory().get(slot).quantity());
        assertEquals(1, game.stats().potionsDrunk());
    }

    /** Healing restores half the maximum health, but never less than 10, and cures poison. */
    @ParameterizedTest
    @CsvSource({
        "16, 10",
        "20, 10",
        "30, 15",
    })
    void healingRestoresHalfOfMaximumHealthButAtLeastTen(int maxHp, int healed) {
        player.setMaxHp(maxHp);
        player.heal(maxHp);
        player.takeDamage(maxHp - 1);
        player.applyEffect(EffectType.POISONED, 5, 1);

        CommandResult result = use(new Potion(Potion.Kind.HEALING, 1));

        assertEquals(acted("You feel much better."), result);
        assertEquals(1 + healed, player.hp());
        assertFalse(player.effects().has(EffectType.POISONED));
    }

    @Test
    void vitalityRaisesMaximumHealthByFiveAndHealsFully() {
        int maxHp = player.maxHp();
        player.takeDamage(5);

        CommandResult result = use(new Potion(Potion.Kind.VITALITY, 1));

        assertEquals(acted("It was a potion of vitality! You feel vigorous! Your maximum health rises."), result);
        assertEquals(maxHp + 5, player.maxHp());
        assertEquals(maxHp + 5, player.hp());
    }

    /** Each potion that applies an effect: its message, the effect, how long and how strong. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "HASTE        | Everything around you slows down.                     | HASTED       | 12 | 0",
        "SHIELDING    | A shimmering barrier surrounds you.                   | SHIELDED     | 25 | 12",
        "REGENERATION | Your wounds begin to knit.                            | REGENERATING | 15 | 1",
        "POISON       | Ugh! This tastes like spoiled milk. You are poisoned. | POISONED     | 6  | 2",
        "CONFUSION    | The room spins around you.                            | CONFUSED     | 8  | 0",
        "BLINDNESS    | Darkness swallows your sight!                         | BLINDED      | 10 | 0",
        "LIQUID_FIRE  | The potion bursts into flame in your mouth!           | BURNING      | 4  | 2",
    })
    void potionsWithAnEffectApplyItToTheDrinker(Potion.Kind kind, String text, EffectType effect, int turns,
            int strength) {
        CommandResult result = use(new Potion(kind, 1));

        assertEquals(acted("It was a potion of " + kind.displayName() + "! " + text), result);
        assertEquals(turns, player.effects().remaining(effect));
        assertEquals(strength, player.effects().magnitude(effect));
    }

    @Test
    void drinkingBlindnessShrinksTheViewAtOnce() {
        assertTrue(game.currentFloor().isVisible(new Position(5, 1)));

        use(new Potion(Potion.Kind.BLINDNESS, 1));

        assertFalse(game.currentFloor().isVisible(new Position(5, 1)));
    }

    @Test
    void liquidFireOnlySteamsWhenThePlayerIsWet() {
        player.applyEffect(EffectType.WET, 5, 0);

        CommandResult result = use(new Potion(Potion.Kind.LIQUID_FIRE, 1));

        assertEquals(acted("It was a potion of liquid fire! Steam hisses off your soaked clothes."), result);
        assertFalse(player.effects().has(EffectType.BURNING));
    }

    @Test
    void cleansingCuresHarmfulEffects() {
        player.applyEffect(EffectType.POISONED, 5, 1);

        CommandResult result = use(new Potion(Potion.Kind.CLEANSING, 1));

        assertEquals(acted("It was a potion of cleansing! A cool wave washes your afflictions away."), result);
        assertFalse(player.effects().has(EffectType.POISONED));
    }

    @Test
    void cleansingWithNothingToCureJustRefreshes() {
        CommandResult result = use(new Potion(Potion.Kind.CLEANSING, 1));

        assertEquals(acted("It was a potion of cleansing! You feel refreshed."), result);
    }

    // ---- scrolls ----

    @Test
    void readingUsesOneScrollIsCountedAndIdentifiesIt() {
        int slot = give(new Scroll(Scroll.Kind.DEBUGGING, 2));

        CommandResult result = new UseItemCommand(slot).execute(game);

        assertEquals(acted("It was a scroll of debugging! You feel strangely confident that nothing you carry is "
                + "broken."), result);
        assertEquals(1, player.inventory().get(slot).quantity());
        assertEquals(1, game.stats().scrollsRead());
        assertTrue(game.identification().isKnown(Scroll.Kind.DEBUGGING));
    }

    @Test
    void aKnownScrollHasNoIdentificationPrefix() {
        game.identification().learn(Scroll.Kind.DEBUGGING);

        CommandResult result = use(new Scroll(Scroll.Kind.DEBUGGING, 1));

        assertEquals(acted("You feel strangely confident that nothing you carry is broken."), result);
    }

    @Test
    void theBlindCannotRead() {
        player.applyEffect(EffectType.BLINDED, 5, 0);
        int slot = give(new Scroll(Scroll.Kind.DEBUGGING, 1));

        CommandResult result = new UseItemCommand(slot).execute(game);

        assertEquals(CommandResult.rejected("You can't read while blind."), result);
        assertEquals(1, player.inventory().get(slot).quantity());
        assertFalse(game.identification().isKnown(Scroll.Kind.DEBUGGING));
    }

    @Test
    void introspectionIdentifiesTheFirstUnknownItem() {
        game.identification().learn(Scroll.Kind.INTROSPECTION);
        Potion haste = new Potion(Potion.Kind.HASTE, 1);
        give(haste);

        CommandResult result = use(new Scroll(Scroll.Kind.INTROSPECTION, 1));

        assertEquals(acted("You study your belongings. That is a potion of haste."), result);
        assertTrue(game.identification().isKnown(Potion.Kind.HASTE));
    }

    @Test
    void introspectionWithNothingUnknownLearnsNothing() {
        game.identification().learn(Scroll.Kind.INTROSPECTION);

        CommandResult result = use(new Scroll(Scroll.Kind.INTROSPECTION, 1));

        assertEquals(acted("You study your belongings but learn nothing new."), result);
    }

    @Test
    void refactoringUpgradesTheWieldedWeapon() {
        game.identification().learn(Scroll.Kind.REFACTORING);

        CommandResult result = use(new Scroll(Scroll.Kind.REFACTORING, 1));

        assertEquals(acted("Your +1 dagger glows as its structure improves."), result);
        assertEquals(1, player.weapon().upgrade());
        assertEquals(0, player.wornArmor().upgrade());
    }

    @Test
    void refactoringACursedWeaponLiftsTheCurse() {
        game.identification().learn(Scroll.Kind.REFACTORING);
        Weapon cursed = new Weapon(Weapon.Kind.SHORT_SWORD, -3, false);
        use(cursed);

        CommandResult result = use(new Scroll(Scroll.Kind.REFACTORING, 1));

        assertEquals(acted("Your +0 short sword glows as its structure improves. The curse is lifted."), result);
        assertEquals(0, cursed.upgrade());
    }

    /** A weapon wielded without the Use command (as at the start of a run) can still be unknown. */
    @Test
    void refactoringRevealsAnUnknownWeapon() {
        game.identification().learn(Scroll.Kind.REFACTORING);
        Weapon sword = new Weapon(Weapon.Kind.SHORT_SWORD, 0, false);
        give(sword);
        player.setWeapon(sword);

        CommandResult result = use(new Scroll(Scroll.Kind.REFACTORING, 1));

        assertEquals(acted("Your +1 short sword glows as its structure improves."), result);
        assertTrue(sword.isKnown());
    }

    @Test
    void refactoringWithNoWeaponUpgradesTheArmor() {
        game.identification().learn(Scroll.Kind.REFACTORING);
        player.setWeapon(null);

        CommandResult result = use(new Scroll(Scroll.Kind.REFACTORING, 1));

        assertEquals(acted("Your +1 worn TU hoodie glows as its structure improves."), result);
        assertEquals(1, player.wornArmor().upgrade());
    }

    @Test
    void refactoringWithNothingEquippedDoesNothing() {
        game.identification().learn(Scroll.Kind.REFACTORING);
        player.setWeapon(null);
        player.setWornArmor(null);

        CommandResult result = use(new Scroll(Scroll.Kind.REFACTORING, 1));

        assertEquals(acted("The scroll glows, but finds nothing to improve."), result);
    }

    @Test
    void debuggingLiftsEveryCurseInThePack() {
        game.identification().learn(Scroll.Kind.DEBUGGING);
        Weapon sword = new Weapon(Weapon.Kind.SHORT_SWORD, -1, false);
        Armor leather = new Armor(Armor.Kind.LEATHER, -2, false);
        give(sword);
        give(leather);

        CommandResult result = use(new Scroll(Scroll.Kind.DEBUGGING, 1));

        assertEquals(acted("You feel as if someone is watching over you. The curses are lifted."), result);
        assertEquals(0, sword.upgrade());
        assertEquals(0, leather.upgrade());
        assertTrue(sword.isKnown());
        assertTrue(leather.isKnown());
    }

    @Test
    void documentationMapsTheWholeFloor() {
        game.identification().learn(Scroll.Kind.DOCUMENTATION);
        player.applyEffect(EffectType.BLINDED, 5, 0);
        game.refreshVisibility();
        player.effects().remove(EffectType.BLINDED);
        assertFalse(game.floor().isExplored(new Position(12, 2)));

        CommandResult result = use(new Scroll(Scroll.Kind.DOCUMENTATION, 1));

        assertEquals(acted("A complete map of this floor unfolds in your mind."), result);
        assertTrue(game.floor().isExplored(new Position(12, 2)));
    }

    /**
     * Context switching picks among free tiles more than 5 away: from (1,1), columns 7 to 12 of both
     * rows, 12 tiles in row order. A monster on (7,1) is left out, so 11 remain and the first is (8,1).
     */
    @Test
    void contextSwitchingMovesThePlayerMoreThanFiveTilesAway() {
        game.identification().learn(Scroll.Kind.CONTEXT_SWITCHING);
        game.addMonster(new Monster(MonsterType.GIANT_RAT, new Position(7, 1), true));
        ScriptedRng rng = new ScriptedRng(0);
        game.setRng(RandomStream.EFFECTS, rng);

        CommandResult result = use(new Scroll(Scroll.Kind.CONTEXT_SWITCHING, 1));

        assertEquals(acted("Your surroundings blur and reassemble around you."), result);
        assertEquals(List.of(11), rng.bounds());
        assertEquals(new Position(8, 1), player.position());
    }

    /** A wall splits the room; after switching to the far side, the player sees that side at once. */
    @Test
    void contextSwitchingUpdatesWhatThePlayerCanSee() {
        game = new GameSession(7L, new FixedFloorSource().add("Split",
                "##############",
                "#@.....#.....#",
                "#......#.....#",
                "##############"), "Tester");
        player = game.player();
        game.identification().learn(Scroll.Kind.CONTEXT_SWITCHING);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng(0));
        assertFalse(game.currentFloor().isVisible(new Position(12, 2)));

        use(new Scroll(Scroll.Kind.CONTEXT_SWITCHING, 1));

        assertEquals(new Position(8, 1), player.position());
        assertTrue(game.currentFloor().isVisible(new Position(12, 2)));
    }

    @Test
    void contextSwitchingWithNowhereToGoOnlyDisorients() {
        game = new GameSession(7L, new FixedFloorSource().add("Closet", "#####", "#@..#", "#####"), "Tester");
        player = game.player();
        game.identification().learn(Scroll.Kind.CONTEXT_SWITCHING);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng());

        CommandResult result = use(new Scroll(Scroll.Kind.CONTEXT_SWITCHING, 1));

        assertEquals(acted("You feel briefly disoriented."), result);
        assertEquals(new Position(1, 1), player.position());
    }

    @Test
    void codeReviewFrightensEveryMonsterInView() {
        game.identification().learn(Scroll.Kind.CODE_REVIEW);
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(4, 1), false);
        game.addMonster(rat);
        game.refreshVisibility();

        CommandResult result = use(new Scroll(Scroll.Kind.CODE_REVIEW, 1));

        assertEquals(acted("Your merciless critique sends nearby monsters fleeing!"), result);
        assertEquals(Monster.State.FLEEING, rat.state());
        assertEquals(UseItemCommand.FEAR_TURNS, rat.fearTurns());
    }

    @Test
    void codeReviewDoesNotReachMonstersOutOfView() {
        game.identification().learn(Scroll.Kind.CODE_REVIEW);
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(12, 2), false);
        game.addMonster(rat);
        player.applyEffect(EffectType.BLINDED, 5, 0);
        game.refreshVisibility();
        player.effects().remove(EffectType.BLINDED);

        CommandResult result = use(new Scroll(Scroll.Kind.CODE_REVIEW, 1));

        assertEquals(acted("You critique the empty room. It has no comment."), result);
        assertEquals(0, rat.fearTurns());
    }

    // ---- food ----

    @Test
    void eatingRestoresSatietyAndAlittleHealth() {
        int satiety = player.satiety();
        player.takeDamage(5);
        int hp = player.hp();

        CommandResult result = new UseItemCommand(2).execute(game);

        assertEquals(acted("You eat the trail ration. Delicious."), result);
        assertEquals(Math.min(Player.MAX_SATIETY, satiety + Food.Kind.TRAIL_RATION.satiety()), player.satiety());
        assertEquals(hp + 3, player.hp());
        assertEquals(1, player.inventory().ofType(Food.class).size());
    }

    @Test
    void mysteryMeatTastesOfChickenProbably() {
        CommandResult result = use(new Food(Food.Kind.MYSTERY_MEAT, 1));

        assertEquals(acted("You eat the chunk of mystery meat. It's... probably chicken."), result);
    }

    // ---- events ----

    @ParameterizedTest
    @CsvSource({
        "2, FOOD_EATEN",
        "4, POTION_DRUNK",
    })
    void eatingAndDrinkingAreAnnouncedToListeners(int slot, GameEvent.Type type) {
        List<GameEvent> events = new ArrayList<>();
        game.events().subscribe(events::add);

        new UseItemCommand(slot).execute(game);

        assertEquals(List.of(type), events.stream().map(GameEvent::type).toList());
    }

    @Test
    void readingIsAnnouncedToListeners() {
        int slot = give(new Scroll(Scroll.Kind.DEBUGGING, 1));
        List<GameEvent> events = new ArrayList<>();
        game.events().subscribe(events::add);

        new UseItemCommand(slot).execute(game);

        assertEquals(List.of(GameEvent.Type.SCROLL_READ), events.stream().map(GameEvent::type).toList());
    }

    // ---- the Diploma, wands, keys and everything else ----

    @Test
    void theDiplomaCannotBeUsedInTheAtrium() {
        CommandResult result = use(new QuestItem(QuestItem.Kind.DIPLOMA, 1));

        assertEquals(CommandResult.rejected("You are already in the Atrium. Take the south stairs out."), result);
    }

    @Test
    void theDiplomaCarriesThePlayerBackToTheAtrium() {
        game = new GameSession(7L, new FixedFloorSource()
                .add("Atrium", "#####", "#<@>#", "#####")
                .add("Below", "#####", "#<.>#", "#####"), "Tester");
        player = game.player();
        game.changeFloor(1);

        CommandResult result = use(new QuestItem(QuestItem.Kind.DIPLOMA, 1));

        assertEquals(acted("You raise the Diploma. The Halls fold around you, and you stand once more in the "
                + "Atrium."), result);
        assertEquals(0, game.depth());
    }

    @Test
    void otherQuestItemsCannotBeUsed() {
        CommandResult result = use(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 1));

        assertEquals(CommandResult.rejected("You can't use that. Try throwing it."), result);
    }

    @Test
    void aWandIsZappedAtTheNearestMonster() {
        CommandResult result = use(new Wand(Wand.Kind.THROTTLING, 3));

        assertEquals(CommandResult.rejected("There is nothing in view to zap."), result);
    }

    @Test
    void keysAreUsedByWalkingIntoTheDoor() {
        CommandResult result = use(new KeyItem(1));

        assertEquals(CommandResult.rejected("Walk into the locked door to use the key."), result);
    }

    @Test
    void dartsAreForThrowing() {
        CommandResult result = use(new ThrownWeapon(ThrownWeapon.Kind.DART, 5));

        assertEquals(CommandResult.rejected("You can't use that. Try throwing it."), result);
    }

    @Test
    void drinkingAnUnknownPotionIdentifiesIt() {
        Potion potion = new Potion(Potion.Kind.HASTE, 1);
        game.player().inventory().add(potion);
        int slot = game.player().inventory().indexOf(potion);
        assertFalse(game.identification().isKnown(Potion.Kind.HASTE));

        CommandResult result = game.submit(new UseItemCommand(slot));

        assertTrue(result.performed());
        assertTrue(game.identification().isKnown(Potion.Kind.HASTE));
    }
}
