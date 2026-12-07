package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GameSessionTest {

    private GameSession game;

    @BeforeEach
    void setUp() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Hub",
                        "#######",
                        "#@.+.>#",
                        "#######")
                .add("Below",
                        "#####",
                        "#<..#",
                        "#####");
        game = new GameSession(1L, source, "Tester");
    }

    @Test
    void movingIntoOpenFloorTakesATurn() {
        CommandResult result = game.submit(new MoveCommand(Direction.EAST));

        assertTrue(result.performed());
        assertEquals(new Position(2, 1), game.player().position());
        assertEquals(1, game.turn());
    }

    @Test
    void walkingIntoAClosedDoorOpensIt() {
        game.submit(new MoveCommand(Direction.EAST));
        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(new Position(3, 1)));
        assertEquals(new Position(2, 1), game.player().position());
    }

    // ---- the professor (#9) ----

    private static List<String> openingMessages(String name) {
        GameSession session = new GameSession(1L, new FixedFloorSource().add("Room", "#####", "#@..#", "#####"), name);
        return session.messages().all().stream().map(MessageLog.Entry::text).toList();
    }

    @Test
    void theProfessorIsWelcomedBack() {
        assertEquals(List.of(
                "You stand in the Atrium of the Halls of 7800, deep beneath Towson University. Somewhere far below "
                        + "lies the Diploma.",
                "Welcome back, Professor Dehlinger. The Halls have gone untested for far too long. Word in the "
                        + "Atrium is that the Tiger who built this place is hoping for an A."),
                openingMessages("dehlinger"));
    }

    @Test
    void anyoneElseGetsTheUsualWelcomeOnly() {
        assertEquals(List.of("You stand in the Atrium of the Halls of 7800, deep beneath Towson University. "
                + "Somewhere far below lies the Diploma."), openingMessages("Ada"));
    }
}
