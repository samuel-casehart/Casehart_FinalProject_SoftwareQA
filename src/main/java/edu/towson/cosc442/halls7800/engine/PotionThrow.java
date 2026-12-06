package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.effect.EffectManager;
import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.world.LineOfSight;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;

/**
 * Throwing a potion at a monster (Throwable Potions, {@code FEATURES.md} Option A).
 *
 * <p>A thrown potion flies like a dart but never misses and always shatters: it is never left on
 * the floor. If its flight reaches the target it shatters on that monster; a harmful potion affects
 * only that monster, and any other potion is wasted. If something blocks the flight first, it
 * shatters where it stopped and affects no creature. Liquid fire also ignites tall grass where it
 * shatters. A harmful potion that takes effect is identified. The monster hit wakes up and hunts the
 * player, as it would after being hit by a dart.
 *
 * <p>Throwing a potion uses no randomness, so it cannot change any other roll in the game.
 */
final class PotionThrow {

    /** How long a thrown potion of poison poisons, and how strongly. */
    static final int POISON_TURNS = 6;
    static final int POISON_STRENGTH = 2;
    /** How long a thrown potion of confusion confuses. */
    static final int CONFUSION_TURNS = 8;
    /** How long a thrown potion of blindness blinds. */
    static final int BLINDNESS_TURNS = 10;
    /** How long liquid fire burns, and for how much per turn (as when drunk). */
    static final int FIRE_TURNS = 4;
    static final int FIRE_DAMAGE = 2;

    private PotionThrow() {
    }

    /**
     * Throws one potion from the stack at the target. The caller has already checked that the
     * target is in range and in sight.
     *
     * @param session the game
     * @param stack the potion stack in the player's pack
     * @param target the monster aimed at
     * @return the result: always one normal turn
     */
    static CommandResult execute(GameSession session, Potion stack, Monster target) {
        Player player = session.player();
        Potion potion = (Potion) player.inventory().removeOne(stack);
        String name = potion.name(session.identification());
        List<Position> flight = LineOfSight.trajectory(session.floor(), player.position(), target.position(),
                ThrownWeapon.RANGE);
        Position landing = flight.isEmpty() ? player.position() : flight.get(flight.size() - 1);
        if (potion.kind() == Potion.Kind.LIQUID_FIRE) {
            Hazards.ignite(session, landing);
        }
        String text;
        if (landing.equals(target.position())) {
            text = "The " + name + " shatters on " + target.object() + "! " + affect(session, potion.kind(), target);
            target.alert();
            target.setLastKnownPlayerPosition(player.position());
        } else {
            text = "The " + name + " falls short and shatters.";
        }
        return CommandResult.acted(player.actionCost(), text);
    }

    /**
     * Applies a shattered potion to the monster it hit, and identifies a harmful potion that took
     * effect.
     *
     * @return what happened, as a sentence or two
     */
    private static String affect(GameSession session, Potion.Kind kind, Monster target) {
        EffectManager.Outcome outcome = switch (kind) {
            case POISON -> target.applyEffect(EffectType.POISONED, POISON_TURNS, POISON_STRENGTH);
            case CONFUSION -> target.applyEffect(EffectType.CONFUSED, CONFUSION_TURNS, 0);
            case BLINDNESS -> target.applyEffect(EffectType.BLINDED, BLINDNESS_TURNS, 0);
            case LIQUID_FIRE -> target.applyEffect(EffectType.BURNING, FIRE_TURNS, FIRE_DAMAGE);
            default -> null;
        };
        if (outcome == null) {
            return "The potion is wasted.";
        }
        if (outcome != EffectManager.Outcome.APPLIED && outcome != EffectManager.Outcome.STACKED) {
            return target.subject() + " is unaffected.";
        }
        String effect = switch (kind) {
            case POISON -> target.subject() + " is poisoned.";
            case CONFUSION -> target.subject() + " is confused.";
            case BLINDNESS -> target.subject() + " is blinded.";
            default -> target.subject() + " bursts into flame!";
        };
        if (session.identification().learn(kind)) {
            effect += " It was a potion of " + kind.displayName() + "!";
        }
        return effect;
    }
}
