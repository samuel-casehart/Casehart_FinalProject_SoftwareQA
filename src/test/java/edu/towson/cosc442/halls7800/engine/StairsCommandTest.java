package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.quest.Quest;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Characterization tests for {@link StairsCommand} (Issue #7). A three-floor tower: the Atrium
 * (depth 0) has the way out ({@code <}) west of the start and stairs down ({@code >}) east of it.
 * A row of open floor runs below each staircase row. The floors below have stairs up and down in the same places, and the bottom floor has no stairs
 * down. Rules from {@code HOW_TO_PLAY.md}: a living guardian seals the stairs below it, and the run
 * is won by carrying the Diploma out through the Atrium.
 */
class StairsCommandTest {

    private static final Position UP = new Position(1, 1);
    private static final Position MIDDLE = new Position(2, 1);
    private static final Position DOWN = new Position(3, 1);
    private static final Position BELOW_MIDDLE = new Position(2, 2);

    private GameSession game;

    private static FixedFloorSource tower(FixedFloorSource source) {
        return source
                .add("Atrium",
                        "#####",
                        "#<@>#",
                        "#...#",
                        "#####")
                .add("Middle",
                        "#####",
                        "#<.>#",
                        "#...#",
                        "#####")
                .add("Bottom",
                        "#####",
                        "#<.>#",
                        "#...#",
                        "#####");
    }

    @BeforeEach
    void setUp() {
        game = new GameSession(1L, tower(new FixedFloorSource()), "Tester");
    }

    private CommandResult standOnAndTake(Position stairs, StairsCommand command) {
        game.player().setPosition(stairs);
        return command.execute(game);
    }

    /** The end-of-run message is followed by any achievement messages, so look for it in the log. */
    private boolean endedWith(String text) {
        return game.messages().all().stream().anyMatch(e -> e.text().equals(text));
    }

    // ---- encoding ----

    @Test
    void theTwoDirectionsEncodeDifferently() {
        assertEquals("S:D", StairsCommand.descend().encode());
        assertEquals("S:U", StairsCommand.ascend().encode());
        assertTrue(StairsCommand.descend().isDown());
        assertFalse(StairsCommand.ascend().isDown());
    }

    // ---- going down ----

    @Test
    void goingDownTakesThePlayerToTheNextFloorsEntrance() {
        CommandResult result = standOnAndTake(DOWN, StairsCommand.descend());

        assertEquals(CommandResult.acted(game.player().actionCost()), result);
        assertEquals(1, game.depth());
        assertEquals(UP, game.player().position());
    }

    @Test
    void goingDownNeedsAStaircaseDown() {
        CommandResult result = standOnAndTake(MIDDLE, StairsCommand.descend());

        assertEquals(CommandResult.rejected("There is no staircase leading down here."), result);
        assertEquals(0, game.depth());
    }

    @Test
    void anUpStaircaseDoesNotLeadDown() {
        CommandResult result = standOnAndTake(UP, StairsCommand.descend());

        assertEquals(CommandResult.rejected("There is no staircase leading down here."), result);
    }

    @Test
    void theDeepestFloorsStairsEndInRubble() {
        game.changeFloor(2);

        CommandResult result = standOnAndTake(DOWN, StairsCommand.descend());

        assertEquals(CommandResult.rejected("The stairs end in a wall of rubble."), result);
        assertEquals(2, game.depth());
    }

    @Test
    void aLivingGuardianSealsTheStairsDown() {
        Monster boss = new Monster(MonsterType.SPAGHETTI_HYDRA, BELOW_MIDDLE, true);
        game.addMonster(boss);

        CommandResult result = standOnAndTake(DOWN, StairsCommand.descend());

        assertEquals(CommandResult.rejected("A shimmering seal blocks the stairs. " + boss.subject()
                + " must be defeated first."), result);
        assertEquals(0, game.depth());
    }

    @Test
    void anOrdinaryMonsterDoesNotSealTheStairs() {
        game.addMonster(new Monster(MonsterType.GIANT_RAT, BELOW_MIDDLE, true));

        standOnAndTake(DOWN, StairsCommand.descend());

        assertEquals(1, game.depth());
    }

    @Test
    void goingDownTheTutorialsStairsCompletesOrientation() {
        game = new GameSession(1L, tower(new FixedFloorSource() {
            @Override
            public boolean isTutorial() {
                return true;
            }
        }), "Tester");

        CommandResult result = standOnAndTake(DOWN, StairsCommand.descend());

        assertEquals(CommandResult.acted(game.player().actionCost()), result);
        assertEquals(GamePhase.VICTORY, game.phase());
        assertEquals(0, game.depth());
        assertTrue(endedWith("Orientation complete! You are ready for the Halls of 7800."));
    }

    // ---- going up ----

    @Test
    void goingUpArrivesOnTheStairsDownOfTheFloorAbove() {
        game.changeFloor(2);

        CommandResult result = standOnAndTake(UP, StairsCommand.ascend());

        assertEquals(CommandResult.acted(game.player().actionCost()), result);
        assertEquals(1, game.depth());
        assertEquals(DOWN, game.player().position());
    }

    @Test
    void goingUpNeedsAStaircaseUp() {
        game.changeFloor(1);

        CommandResult result = standOnAndTake(DOWN, StairsCommand.ascend());

        assertEquals(CommandResult.rejected("There is no staircase leading up here."), result);
        assertEquals(1, game.depth());
    }

    @Test
    void aGuardianDoesNotSealTheWayUp() {
        game.changeFloor(1);
        game.addMonster(new Monster(MonsterType.SPAGHETTI_HYDRA, BELOW_MIDDLE, true));

        standOnAndTake(UP, StairsCommand.ascend());

        assertEquals(0, game.depth());
    }

    @Test
    void thePlayerCannotLeaveTheAtriumWithoutTheDiploma() {
        CommandResult result = standOnAndTake(UP, StairsCommand.ascend());

        assertEquals(CommandResult.rejected("You will not leave the Halls without the Diploma."), result);
        assertEquals(GamePhase.PLAYING, game.phase());
    }

    @Test
    void leavingTheAtriumWithTheDiplomaWinsTheRun() {
        game.player().inventory().add(new QuestItem(QuestItem.Kind.DIPLOMA, 1));

        CommandResult result = standOnAndTake(UP, StairsCommand.ascend());

        assertEquals(CommandResult.acted(game.player().actionCost()), result);
        assertEquals(GamePhase.VICTORY, game.phase());
        assertEquals(Quest.State.COMPLETED, game.quests().get(Quest.Id.DIPLOMA).state());
        assertTrue(endedWith("You climb into the daylight with the Diploma of Ascendance. Somewhere above, a crowd in "
                + "black and gold begins to cheer. Congratulations, graduate!"));
    }

    @Test
    void otherQuestItemsAreNotTheDiploma() {
        game.player().inventory().add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 3));

        CommandResult result = standOnAndTake(UP, StairsCommand.ascend());

        assertEquals(CommandResult.rejected("You will not leave the Halls without the Diploma."), result);
    }

    // ---- through the session ----

    @Test
    void takingTheStairsIsRecordedForReplay() {
        game.player().setPosition(DOWN);

        game.submit(StairsCommand.descend());

        assertEquals(1, game.depth());
        assertEquals("S:D", game.recording().get(game.recording().size() - 1));
    }
}
