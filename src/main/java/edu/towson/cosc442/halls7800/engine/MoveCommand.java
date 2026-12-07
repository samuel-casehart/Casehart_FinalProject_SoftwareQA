package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.combat.Combat;
import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterAi;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.quest.Conversations;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.Objects;

/**
 * Moves the player one tile. Walking into a monster attacks it, walking into a friendly character
 * talks to it, walking into a closed door opens it, and walking into a locked vault door with the
 * floor's key unlocks it. A confused player sometimes stumbles in a random direction instead.
 *
 * @param direction the direction the player intends to step
 */
public record MoveCommand(Direction direction) implements Command {

    /**
     * @param direction the direction to step; must not be {@code null}
     */
    public MoveCommand {
        Objects.requireNonNull(direction, "direction");
    }

    @Override
    public String encode() {
        return "M:" + direction.name();
    }

    @Override
    public CommandResult execute(GameSession session) {
        Direction actual = chooseDirection(session);
        boolean stumbled = actual != direction;
        Position target = session.player().position().step(actual);
        CommandResult bumped = bumpInto(session, target, actual, stumbled);
        return bumped != null ? bumped : enter(session, target, actual, stumbled);
    }

    /** The direction actually taken: a confused player sometimes stumbles a random way. */
    private Direction chooseDirection(GameSession session) {
        if (session.player().effects().has(EffectType.CONFUSED)
                && session.rng(RandomStream.EFFECTS).percent(MonsterAi.CONFUSED_PERCENT)) {
            return Direction.values()[session.rng(RandomStream.EFFECTS).nextInt(Direction.values().length)];
        }
        return direction;
    }

    /**
     * Walking into someone: swapping places with Doc, talking to a character or attacking a
     * monster.
     *
     * @return the result, or {@code null} if nobody the player can bump into stands there
     */
    private static CommandResult bumpInto(GameSession session, Position target, Direction actual, boolean stumbled) {
        Player player = session.player();
        Floor floor = session.floor();
        Position from = player.position();
        int cost = player.actionCost();
        Companion doc = session.companion();
        if (doc != null && doc.position().equals(target) && floor.canStep(from, actual, false)) {
            doc.setPosition(from);
            session.moveCreature(player, target);
            return CommandResult.acted(cost, "You swap places with " + Companion.NAME + ".");
        }
        Npc npc = session.npcAt(target);
        if (npc != null && stumbled) {
            return CommandResult.acted(cost, "You stumble into " + npc.object() + ".");
        }
        if (npc != null) {
            session.publish(new GameEvent(GameEvent.Type.TALKED, npc.name(), target, floor.depth()));
            return CommandResult.acted(cost, Conversations.talk(session, npc));
        }
        Monster monster = session.monsterAt(target);
        return monster == null ? null : attack(session, monster, actual, stumbled);
    }

    private static CommandResult attack(GameSession session, Monster monster, Direction actual, boolean stumbled) {
        Player player = session.player();
        if (!session.floor().canStep(player.position(), actual, false)) {
            return stumbled ? CommandResult.acted(player.actionCost(), "You stumble about in confusion.")
                    : CommandResult.rejected("You can't reach " + monster.object() + " from here.");
        }
        Combat.attack(session, player, monster, false);
        return CommandResult.acted(player.attackCost());
    }

    /** Stepping onto the target tile, or opening, unlocking or bumping into what is there. */
    private static CommandResult enter(GameSession session, Position target, Direction actual, boolean stumbled) {
        Floor floor = session.floor();
        int cost = session.player().actionCost();
        if (!floor.isInBounds(target)) {
            return CommandResult.rejected("You can't go that way.");
        }
        Terrain terrain = floor.terrainAt(target);
        if (terrain == Terrain.DOOR_CLOSED) {
            return openDoor(session, floor, target, actual, cost);
        }
        if (terrain == Terrain.DOOR_LOCKED) {
            return stumbled ? CommandResult.acted(cost, "You stumble into a locked door.")
                    : unlock(session, session.player(), floor, target, cost);
        }
        if (!floor.canStep(session.player().position(), actual, false)) {
            return blocked(terrain, stumbled, cost);
        }
        return arrive(session, target, terrain, stumbled, cost);
    }

    private static CommandResult blocked(Terrain terrain, boolean stumbled, int cost) {
        if (stumbled) {
            return CommandResult.acted(cost, "You stumble into the " + terrain.description() + ".");
        }
        if (terrain.isPassable()) {
            return CommandResult.rejected("You can't squeeze through diagonally there.");
        }
        return CommandResult.rejected("There is a " + terrain.description() + " in the way.");
    }

    private static CommandResult arrive(GameSession session, Position target, Terrain terrain, boolean stumbled,
                                        int cost) {
        session.moveCreature(session.player(), target);
        int total = terrain == Terrain.WATER ? cost + GameRules.WATER_EXTRA_COST : cost;
        return CommandResult.acted(total, stumbled ? "You stumble in confusion." : arrivalMessage(terrain));
    }

    private static CommandResult unlock(GameSession session, Player player, Floor floor, Position door, int cost) {
        for (KeyItem key : player.inventory().ofType(KeyItem.class)) {
            if (key.opens(floor.depth()) && !key.isMaster()) {
                player.inventory().removeOne(key);
                return openVault(session, floor, door, cost, "You unlock the vault door. The key stays stuck in the lock.");
            }
        }
        for (KeyItem key : player.inventory().ofType(KeyItem.class)) {
            if (key.isMaster()) {
                return openVault(session, floor, door, cost, "Your master key turns smoothly in the lock.");
            }
        }
        if (!player.inventory().ofType(KeyItem.class).isEmpty()) {
            return CommandResult.rejected("The door is locked, and none of your keys fit.");
        }
        return CommandResult.rejected("The door is locked. Somewhere on this floor there must be a key.");
    }

    private static CommandResult openVault(GameSession session, Floor floor, Position door, int cost, String text) {
        floor.setTerrain(door, Terrain.DOOR_OPEN);
        session.quests().onVaultUnlocked();
        session.publish(new GameEvent(GameEvent.Type.DOOR_CHANGED, null, door, floor.depth()));
        return CommandResult.acted(cost, text);
    }

    private static CommandResult openDoor(GameSession session, Floor floor, Position door, Direction dir, int cost) {
        if (dir.isDiagonal()) {
            return CommandResult.rejected("You can't reach the door from that angle.");
        }
        floor.setTerrain(door, Terrain.DOOR_OPEN);
        session.publish(new GameEvent(GameEvent.Type.DOOR_CHANGED, null, door, floor.depth()));
        return CommandResult.acted(cost, "You open the door.");
    }

    private static String arrivalMessage(Terrain terrain) {
        switch (terrain) {
            case STAIRS_DOWN:
                return "A staircase leads down from here.";
            case STAIRS_UP:
                return "A staircase leads up from here.";
            case ALTAR:
                return "You stand before an old stone altar.";
            default:
                return null;
        }
    }
}
