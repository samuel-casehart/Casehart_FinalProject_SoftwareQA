package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.world.Position;

/**
 * Doc the tiger cub: whether Doc is with the player, resting in the Atrium after being knocked
 * out, or has not joined yet. Extracted from {@link GameSession} (#13) without changing behavior.
 */
final class Party {

    private Companion companion;
    private boolean resting;

    /** @return Doc, or {@code null} if Doc has not joined or is resting */
    Companion companion() {
        return companion;
    }

    /** @return {@code true} if Doc was knocked out and is resting in the Atrium */
    boolean isResting() {
        return resting;
    }

    /**
     * Brings Doc in beside the player, unless Doc is already here or resting.
     *
     * @return {@code true} if Doc joined
     */
    boolean recruit(GameSession session) {
        if (companion != null || resting) {
            return false;
        }
        companion = new Companion(session.player().position());
        companion.syncLevel(session.player().level());
        placeNear(session, session.player().position());
        return true;
    }

    /** Doc leaves the floor and waits in the Atrium. */
    void knockedOut(GameSession session) {
        if (companion == null) {
            return;
        }
        session.scheduler().remove(companion);
        companion = null;
        resting = true;
        session.message(Companion.NAME + " yelps and scampers back up to the Atrium to rest.");
    }

    /**
     * Brings Doc along to a new floor. A resting Doc rejoins, fully rested, on arriving in the Atrium.
     *
     * @param arrival where the player arrived
     * @param depth the new depth
     */
    void followTo(GameSession session, Position arrival, int depth) {
        if (resting && depth == GameRules.HUB_DEPTH) {
            resting = false;
            companion = new Companion(arrival);
            companion.syncLevel(session.player().level());
            session.message(Companion.NAME + " bounds over from the tiger statue, fully rested!");
        }
        if (companion != null) {
            placeNear(session, arrival);
        }
    }

    private void placeNear(GameSession session, Position center) {
        session.scheduler().remove(companion);
        Position spot = null;
        for (Position p : center.neighbors()) {
            if (session.floor().isPassable(p) && session.monsterAt(p) == null && session.npcAt(p) == null
                    && !p.equals(center)) {
                spot = p;
                break;
            }
        }
        if (spot == null) {
            companion = null;
            resting = true;
            session.message(Companion.NAME + " can't squeeze in beside you and heads back to the Atrium.");
            return;
        }
        companion.setPosition(spot);
        session.scheduler().add(companion, GameRules.NORMAL_ACTION_COST / 2);
    }
}
