package edu.towson.cosc442.halls7800.persist;

import edu.towson.cosc442.halls7800.engine.Command;
import edu.towson.cosc442.halls7800.engine.DropCommand;
import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MoveCommand;
import edu.towson.cosc442.halls7800.engine.PickUpCommand;
import edu.towson.cosc442.halls7800.engine.SearchCommand;
import edu.towson.cosc442.halls7800.engine.StairsCommand;
import edu.towson.cosc442.halls7800.engine.ThrowCommand;
import edu.towson.cosc442.halls7800.engine.UseItemCommand;
import edu.towson.cosc442.halls7800.engine.WaitCommand;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.progression.Perk;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Pathfinder;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Test helper that plays a game automatically, the way a (rather erratic) human might through the
 * UI: it heads for the stairs down, wanders, fights whatever is in the way, picks things up, drinks,
 * reads, throws and drops items, shops, and chooses perks when offered.
 *
 * <p>Its decisions come from its own {@link Random} with a fixed seed, never from the game's
 * {@code Rng}, so it does not disturb the game's randomness. The same bot seed playing the same game
 * always makes the same choices, which makes every run reproducible.
 *
 * <p>Like the real UI, it chooses a pending perk before anything else, and while the shop is open it
 * only buys or closes the shop.
 */
final class ScriptedPlayer {

    private static final List<Direction> DIRECTIONS = List.of(Direction.values());

    private final Random choices;
    private final Set<String> talkedTo = new HashSet<>();

    /**
     * @param botSeed seed for this bot's own decisions
     */
    ScriptedPlayer(long botSeed) {
        this.choices = new Random(botSeed);
    }

    /**
     * Plays up to {@code maxActions} player actions, stopping early if the run ends.
     *
     * @param session the game to play
     * @param maxActions the most actions to take
     * @param afterEachAction called after every action, for example to take snapshots
     */
    void play(GameSession session, int maxActions, Runnable afterEachAction) {
        for (int i = 0; i < maxActions && session.phase() == GamePhase.PLAYING; i++) {
            act(session);
            afterEachAction.run();
        }
    }

    /**
     * Takes one action, exactly as the UI would perform it.
     *
     * @param session the game
     */
    void act(GameSession session) {
        List<Perk> offered = session.player().perkChoices();
        if (!offered.isEmpty()) {
            session.choosePerk(offered.get(choices.nextInt(offered.size())));
            return;
        }
        if (session.isShopOpen()) {
            int stock = session.shop().stock().size();
            if (stock > 0 && choices.nextInt(100) < 60) {
                session.buy(choices.nextInt(stock));
            } else {
                session.closeShop();
            }
            return;
        }
        session.submit(nextCommand(session));
    }

    private Command nextCommand(GameSession session) {
        Position here = session.player().position();
        int packSize = session.player().inventory().size();
        int roll = choices.nextInt(100);

        if (here.equals(session.floor().exit()) && roll < 90) {
            return StairsCommand.descend();
        }
        if (!session.itemsAt(here).isEmpty() && roll < 80) {
            return new PickUpCommand();
        }
        if (roll < 6 && packSize > 0) {
            return new UseItemCommand(choices.nextInt(packSize));
        }
        if (roll < 9 && packSize > 0) {
            return new ThrowCommand(choices.nextInt(packSize));
        }
        if (roll < 10 && packSize > 0) {
            return new DropCommand(choices.nextInt(packSize));
        }
        if (roll < 14) {
            return new SearchCommand();
        }
        if (roll < 17) {
            return new WaitCommand();
        }
        if (roll < 65) {
            Direction step = firstStepToResident(session);
            if (step == null) {
                step = firstStepToward(session, session.floor().exit());
            }
            if (step != null) {
                return new MoveCommand(step);
            }
        }
        return new MoveCommand(DIRECTIONS.get(choices.nextInt(DIRECTIONS.size())));
    }

    /**
     * Heads for the nearest resident on this floor that the bot has not talked to yet. Walking into
     * a resident talks to them (which, for Conover, opens the shop).
     */
    private Direction firstStepToResident(GameSession session) {
        Position here = session.player().position();
        Npc target = null;
        for (Npc npc : session.contents().npcs()) {
            String key = session.depth() + ":" + npc.role() + ":" + npc.position();
            if (talkedTo.contains(key)) {
                continue;
            }
            if (here.distanceTo(npc.position()) <= 1) {
                talkedTo.add(key);
                return Direction.toward(here, npc.position()).orElse(null);
            }
            if (target == null || here.distanceTo(npc.position()) < here.distanceTo(target.position())) {
                target = npc;
            }
        }
        return target == null ? null : firstStepToward(session, target.position());
    }

    private static Direction firstStepToward(GameSession session, Position goal) {
        Position here = session.player().position();
        if (goal == null) {
            return null;
        }
        List<Position> path = Pathfinder.findPath(session.currentFloor(), here, goal);
        if (path.isEmpty()) {
            return null;
        }
        return Direction.toward(here, path.get(0)).orElse(null);
    }
}
