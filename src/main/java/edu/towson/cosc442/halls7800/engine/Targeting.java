package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.world.LineOfSight;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;

/**
 * Aiming from the player's position, shared by throwing and zapping: which monster is aimed at,
 * and where something thrown at it lands.
 */
final class Targeting {

    private Targeting() {
    }

    /**
     * @param session the game
     * @param range the farthest distance that can be aimed at
     * @return the nearest monster within range that the player can see with a clear line to it,
     *     the first one on the floor's list if several are equally near, or {@code null}
     */
    static Monster nearestVisible(GameSession session, int range) {
        Position from = session.player().position();
        Monster best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Monster m : session.monsters()) {
            int d = from.distanceTo(m.position());
            if (d <= range && d < bestDistance && session.currentFloor().isVisible(m.position())
                    && LineOfSight.isClear(session.floor(), from, m.position())) {
                best = m;
                bestDistance = d;
            }
        }
        return best;
    }

    /**
     * @param session the game
     * @param target where the throw is aimed
     * @param range how far it can fly
     * @return where it comes down: the end of its flight, or the player's own tile if it cannot
     *     leave it
     */
    static Position landing(GameSession session, Position target, int range) {
        Position from = session.player().position();
        List<Position> flight = LineOfSight.trajectory(session.floor(), from, target, range);
        return flight.isEmpty() ? from : flight.get(flight.size() - 1);
    }
}
