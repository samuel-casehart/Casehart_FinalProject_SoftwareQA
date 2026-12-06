package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Doc the tiger cub through {@link GameSession} (Issue #13: written to protect the extraction of the
 * companion rules, and checked against the code before the extraction). The Atrium has the player
 * at (2,1) with stairs down to the east; the floor below is a corridor.
 */
class CompanionTest {

    private GameSession game;

    @BeforeEach
    void setUp() {
        game = new GameSession(1L, new FixedFloorSource()
                .add("Atrium",
                        "######",
                        "#.@>.#",
                        "#....#",
                        "######")
                .add("Below",
                        "#####",
                        "#<..#",
                        "#####"), "Tester");
    }

    @Test
    void docJoinsOnTheFirstFreeTileAroundThePlayer() {
        assertTrue(game.recruitCompanion());

        Companion doc = game.companion();
        assertNotNull(doc);
        assertEquals(new Position(3, 1), doc.position()); // east is checked first, and the stairs are free
        assertTrue(game.isOccupied(doc.position()));
        assertEquals(game.player().level(), doc.level());
    }

    @Test
    void docJoinsAtThePlayersLevel() {
        game.player().gainExperience(8, new ScriptedRng()); // enough for level 2

        game.recruitCompanion();

        assertEquals(2, game.player().level());
        assertEquals(2, game.companion().level());
    }

    @Test
    void docCannotBeRecruitedTwice() {
        game.recruitCompanion();
        Companion doc = game.companion();

        assertFalse(game.recruitCompanion());
        assertEquals(doc, game.companion());
    }

    @Test
    void docFollowsThePlayerToANewFloor() {
        game.recruitCompanion();

        game.changeFloor(1);

        assertEquals(new Position(2, 1), game.companion().position());
    }

    /** The corridor below has one free tile beside its stairs; walling it off leaves Doc no room. */
    @Test
    void docGoesHomeWhenThereIsNoRoomOnArrival() {
        game.recruitCompanion();
        game.changeFloor(1);
        game.changeFloor(0);
        game.visitedFloor(1).setTerrain(new Position(2, 1), Terrain.WALL);

        game.changeFloor(1);

        assertNull(game.companion());
        assertTrue(game.isCompanionResting());
        assertEquals("Doc can't squeeze in beside you and heads back to the Atrium.",
                game.messages().recent(2).get(0).text());
    }

    @Test
    void aKnockedOutDocRestsAndCannotBeRecruited() {
        game.recruitCompanion();

        game.companionKnockedOut();

        assertNull(game.companion());
        assertTrue(game.isCompanionResting());
        assertFalse(game.recruitCompanion());
        assertEquals("Doc yelps and scampers back up to the Atrium to rest.", game.messages().lastText());
    }

    @Test
    void knockingOutAnAbsentDocDoesNothing() {
        game.companionKnockedOut();

        assertFalse(game.isCompanionResting());
    }

    @Test
    void aRestingDocRejoinsInTheAtrium() {
        game.recruitCompanion();
        game.changeFloor(1);
        game.companionKnockedOut();
        game.player().gainExperience(8, new ScriptedRng()); // level 2 while Doc rests

        game.changeFloor(0);

        assertEquals(2, game.companion().level());
        assertFalse(game.isCompanionResting());
        assertNotNull(game.companion());
        assertEquals(new Position(4, 1), game.companion().position()); // beside the stairs at (3,1)
        assertEquals("Doc bounds over from the tiger statue, fully rested!", game.messages().recent(2).get(0).text());
    }

    @Test
    void aRestingDocStaysHomeBelowTheAtrium() {
        game.recruitCompanion();
        game.changeFloor(1);
        game.companionKnockedOut();
        game.changeFloor(0);
        game.companionKnockedOut();

        game.changeFloor(1);

        assertNull(game.companion());
        assertTrue(game.isCompanionResting());
    }
}
