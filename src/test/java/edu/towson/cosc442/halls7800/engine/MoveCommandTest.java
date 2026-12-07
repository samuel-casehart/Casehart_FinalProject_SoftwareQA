package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.util.ConstantRng;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Characterization tests for {@link MoveCommand} (Issue #14: written before simplifying
 * {@code execute}, and checked against the code before the change). The player stands at (3,2)
 * in a walled 5x3 room on depth 0; the tile east of them is (4,2).
 */
class MoveCommandTest {

    private static final Position START = new Position(3, 2);
    private static final Position EAST = new Position(4, 2);
    private static final Position NORTH_EAST = new Position(4, 1);

    private GameSession game;
    private final List<GameEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        game = new GameSession(1L, new FixedFloorSource().add("Room",
                "#######",
                "#.....#",
                "#..@..#",
                "#.....#",
                "#######"), "Tester");
        game.events().subscribe(events::add);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng());
    }

    private CommandResult move(Direction direction) {
        return new MoveCommand(direction).execute(game);
    }

    private List<GameEvent.Type> eventTypes() {
        return events.stream().map(GameEvent::type).filter(t -> t != GameEvent.Type.MESSAGE).toList();
    }

    /** Confuses the player and scripts the stumble: 0 = stumble, 99 = keep the intended way. */
    private void confuse(int... rolls) {
        game.player().effects().apply(EffectType.CONFUSED, 10, 0);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng(rolls));
    }

    @Test
    void aMoveIsSavedAsItsDirection() {
        assertEquals("M:NORTH_WEST", new MoveCommand(Direction.NORTH_WEST).encode());
        assertThrows(NullPointerException.class, () -> new MoveCommand(null));
    }

    // ----- plain steps -----

    @Test
    void aStepOntoOpenFloorMovesThePlayerSilently() {
        CommandResult result = move(Direction.EAST);

        assertEquals(new CommandResult(true, 100, null), result);
        assertEquals(EAST, game.player().position());
    }

    @Test
    void wadingThroughWaterTakesLonger() {
        game.floor().setTerrain(EAST, Terrain.WATER);

        CommandResult result = move(Direction.EAST);

        assertEquals(150, result.timeCost());
        assertEquals(EAST, game.player().position());
    }

    @ParameterizedTest
    @CsvSource({
        "STAIRS_DOWN, A staircase leads down from here.",
        "STAIRS_UP, A staircase leads up from here.",
        "ALTAR, You stand before an old stone altar.",
        "RUBBLE, ",
    })
    void someTilesAreDescribedOnArrival(Terrain terrain, String message) {
        game.floor().setTerrain(EAST, terrain);

        CommandResult result = move(Direction.EAST);

        assertEquals(message, result.message());
        assertEquals(EAST, game.player().position());
    }

    @Test
    void theEdgeOfTheMapCannotBeCrossed() {
        game = new GameSession(1L, new FixedFloorSource().add("Edge", "@..", "...", "..."), "Tester");

        assertEquals(CommandResult.rejected("You can't go that way."), move(Direction.NORTH));
        assertEquals(new Position(0, 0), game.player().position());
    }

    @Test
    void aWallBlocksTheWay() {
        game.floor().setTerrain(EAST, Terrain.WALL);

        assertEquals(CommandResult.rejected("There is a wall in the way."), move(Direction.EAST));
        assertEquals(START, game.player().position());
    }

    /** Open floor diagonally, but a pillar on the corner: no cutting corners. */
    @Test
    void cornersCannotBeCut() {
        game.floor().setTerrain(EAST, Terrain.PILLAR);

        assertEquals(CommandResult.rejected("You can't squeeze through diagonally there."), move(Direction.NORTH_EAST));
        assertEquals(START, game.player().position());
    }

    // ----- doors -----

    @Test
    void walkingIntoAClosedDoorOpensIt() {
        game.floor().setTerrain(EAST, Terrain.DOOR_CLOSED);

        CommandResult result = move(Direction.EAST);

        assertEquals(new CommandResult(true, 100, "You open the door."), result);
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(EAST));
        assertEquals(START, game.player().position());
        assertEquals(List.of(GameEvent.Type.DOOR_CHANGED), eventTypes());
    }

    @Test
    void aDoorCannotBeOpenedDiagonally() {
        game.floor().setTerrain(NORTH_EAST, Terrain.DOOR_CLOSED);

        assertEquals(CommandResult.rejected("You can't reach the door from that angle."), move(Direction.NORTH_EAST));
        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(NORTH_EAST));
    }

    @Test
    void aLockedDoorNeedsAKey() {
        game.floor().setTerrain(EAST, Terrain.DOOR_LOCKED);

        assertEquals(CommandResult.rejected("The door is locked. Somewhere on this floor there must be a key."),
                move(Direction.EAST));
        assertEquals(Terrain.DOOR_LOCKED, game.floor().terrainAt(EAST));
    }

    @Test
    void anotherFloorsKeyDoesNotFit() {
        game.floor().setTerrain(EAST, Terrain.DOOR_LOCKED);
        KeyItem key = new KeyItem(3);
        game.player().inventory().add(key);

        assertEquals(CommandResult.rejected("The door is locked, and none of your keys fit."), move(Direction.EAST));
        assertTrue(game.player().inventory().ofType(KeyItem.class).contains(key));
    }

    @Test
    void thisFloorsKeyUnlocksTheVaultAndIsUsedUp() {
        game.floor().setTerrain(EAST, Terrain.DOOR_LOCKED);
        game.player().inventory().add(new KeyItem(0));

        CommandResult result = move(Direction.EAST);

        assertEquals(new CommandResult(true, 100, "You unlock the vault door. The key stays stuck in the lock."), result);
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(EAST));
        assertEquals(List.of(), game.player().inventory().ofType(KeyItem.class));
        assertEquals(1, game.quests().vaultsUnlocked());
        assertEquals(List.of(GameEvent.Type.DOOR_CHANGED), eventTypes());
        assertEquals(START, game.player().position());
    }

    @Test
    void aMasterKeyOpensTheVaultAndIsKept() {
        game.floor().setTerrain(EAST, Terrain.DOOR_LOCKED);
        game.player().inventory().add(new KeyItem(KeyItem.MASTER));

        CommandResult result = move(Direction.EAST);

        assertEquals("Your master key turns smoothly in the lock.", result.message());
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(EAST));
        assertEquals(1, game.player().inventory().ofType(KeyItem.class).size());
        assertEquals(1, game.quests().vaultsUnlocked());
    }

    /** With both, the floor's own key is used up and the master key saved. */
    @Test
    void theFloorsKeyIsUsedBeforeTheMasterKey() {
        game.floor().setTerrain(EAST, Terrain.DOOR_LOCKED);
        game.player().inventory().add(new KeyItem(KeyItem.MASTER));
        game.player().inventory().add(new KeyItem(0));

        CommandResult result = move(Direction.EAST);

        assertEquals("You unlock the vault door. The key stays stuck in the lock.", result.message());
        List<KeyItem> keys = game.player().inventory().ofType(KeyItem.class);
        assertEquals(1, keys.size());
        assertTrue(keys.get(0).isMaster());
    }

    // ----- monsters, characters and Doc -----

    @Test
    void walkingIntoAMonsterAttacksIt() {
        Monster rat = new Monster(MonsterType.GIANT_RAT, EAST, false);
        game.addMonster(rat);
        game.setRng(RandomStream.COMBAT, ConstantRng.lowest());

        CommandResult result = move(Direction.EAST);

        assertEquals(new CommandResult(true, game.player().attackCost(), null), result);
        assertEquals(START, game.player().position());
        assertEquals(3, rat.hp()); // the lowest rolls: a critical hit for 3 of the rat's 6
        assertEquals("Critical! You stab the giant rat for 3!", game.messages().lastText());
    }

    @Test
    void aMonsterAcrossACornerCannotBeReached() {
        game.floor().setTerrain(EAST, Terrain.PILLAR);
        Monster rat = new Monster(MonsterType.GIANT_RAT, NORTH_EAST, false);
        game.addMonster(rat);

        assertEquals(CommandResult.rejected("You can't reach the giant rat from here."), move(Direction.NORTH_EAST));
        assertEquals(rat.maxHp(), rat.hp());
    }

    @Test
    void walkingIntoACharacterTalksToThem() {
        game.contents().addNpc(new Npc(Npc.Role.SIGN, EAST, "Mind the gap."));

        CommandResult result = move(Direction.EAST);

        assertEquals(new CommandResult(true, 100, "Mind the gap."), result);
        assertEquals(START, game.player().position());
        assertEquals(List.of(GameEvent.Type.TALKED), eventTypes());
    }

    @Test
    void walkingIntoDocSwapsPlaces() {
        game.recruitCompanion();
        Companion doc = game.companion();
        doc.setPosition(EAST);

        CommandResult result = move(Direction.EAST);

        assertEquals(new CommandResult(true, 100, "You swap places with Doc."), result);
        assertEquals(EAST, game.player().position());
        assertEquals(START, doc.position());
    }

    /** Doc across a cut corner is not swapped with; the move is refused like any corner. */
    @Test
    void docAcrossACornerStaysPut() {
        game.recruitCompanion();
        Companion doc = game.companion();
        doc.setPosition(NORTH_EAST);
        game.floor().setTerrain(EAST, Terrain.PILLAR);

        assertEquals(CommandResult.rejected("You can't squeeze through diagonally there."), move(Direction.NORTH_EAST));
        assertEquals(NORTH_EAST, doc.position());
        assertEquals(START, game.player().position());
    }

    // ----- confusion -----

    @Test
    void aConfusedPlayerWhoKeepsTheirFootingMovesAsIntended() {
        confuse(99);

        CommandResult result = move(Direction.EAST);

        assertNull(result.message());
        assertEquals(EAST, game.player().position());
    }

    /** Roll 0: stumble; roll 6: the direction is WEST. */
    @Test
    void aConfusedPlayerMayStumbleAnotherWay() {
        confuse(0, 6);

        CommandResult result = move(Direction.EAST);

        assertEquals(new CommandResult(true, 100, "You stumble in confusion."), result);
        assertEquals(new Position(2, 2), game.player().position());
    }

    /** A stumble that happens to go the intended way is not a stumble (roll 2 is EAST). */
    @Test
    void aStumbleTheIntendedWayIsAnOrdinaryStep() {
        confuse(0, 2);

        CommandResult result = move(Direction.EAST);

        assertNull(result.message());
        assertEquals(EAST, game.player().position());
    }

    /** Stumbling into something takes the turn, where walking into it on purpose would be refused. */
    @Test
    void stumblingIntoAWallTakesTheTurn() {
        game.floor().setTerrain(new Position(2, 2), Terrain.WALL);
        confuse(0, 6);

        assertEquals(new CommandResult(true, 100, "You stumble into the wall."), move(Direction.EAST));
        assertEquals(START, game.player().position());
    }

    @Test
    void stumblingIntoALockedDoorTakesTheTurnAndUsesNoKey() {
        game.floor().setTerrain(new Position(2, 2), Terrain.DOOR_LOCKED);
        game.player().inventory().add(new KeyItem(0));
        confuse(0, 6);

        assertEquals(new CommandResult(true, 100, "You stumble into a locked door."), move(Direction.EAST));
        assertEquals(Terrain.DOOR_LOCKED, game.floor().terrainAt(new Position(2, 2)));
        assertEquals(1, game.player().inventory().ofType(KeyItem.class).size());
    }

    @Test
    void stumblingIntoAClosedDoorOpensIt() {
        game.floor().setTerrain(new Position(2, 2), Terrain.DOOR_CLOSED);
        confuse(0, 6);

        assertEquals(new CommandResult(true, 100, "You open the door."), move(Direction.EAST));
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(new Position(2, 2)));
    }

    /** Roll 7 is NORTH_WEST, past a pillar at (2,2) to a rat at (2,1). */
    @Test
    void stumblingTowardAMonsterAcrossACornerTakesTheTurn() {
        game.floor().setTerrain(new Position(2, 2), Terrain.PILLAR);
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(2, 1), false);
        game.addMonster(rat);
        confuse(0, 7);

        assertEquals(new CommandResult(true, 100, "You stumble about in confusion."), move(Direction.EAST));
        assertEquals(rat.maxHp(), rat.hp());
    }

    /**
     * Stumbling into a character is like stumbling into anything else in the way: the turn is
     * used, nobody is talked to, and the player stays put rather than sharing the tile (#39).
     */
    @ParameterizedTest
    @CsvSource({"SIGN, the signpost", "LOCKSMITH, Locksmith Taylor"})
    void stumblingIntoACharacterTakesTheTurnWithoutMoving(Npc.Role role, String object) {
        Position west = new Position(2, 2);
        game.contents().addNpc(new Npc(role, west, "Mind the gap."));
        confuse(0, 6);

        CommandResult result = move(Direction.EAST);

        assertEquals(new CommandResult(true, 100, "You stumble into " + object + "."), result);
        assertEquals(START, game.player().position());
        assertEquals(List.of(), eventTypes());
    }

    @Test
    void stumblingIntoAMonsterAttacksIt() {
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(2, 2), false);
        game.addMonster(rat);
        game.setRng(RandomStream.COMBAT, ConstantRng.lowest());
        confuse(0, 6);

        CommandResult result = move(Direction.EAST);

        assertEquals(game.player().attackCost(), result.timeCost());
        assertEquals(3, rat.hp()); // the lowest rolls: a critical hit for 3 of the rat's 6
        assertEquals("Critical! You stab the giant rat for 3!", game.messages().lastText());
        assertEquals(START, game.player().position());
    }
}
