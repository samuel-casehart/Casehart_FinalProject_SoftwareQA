package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for the Easter egg (#9): an adventurer named Dehlinger is shown as Professor Dehlinger.
 * Capitals and surrounding spaces do not matter; any other name is left exactly as typed.
 */
class ProfessorTest {

    @ParameterizedTest
    @CsvSource(value = {
        "Dehlinger | true",
        "dehlinger | true",
        "DEHLINGER | true",
        "'  Dehlinger  ' | true",
        "Professor Dehlinger | true",
        "professor dehlinger | true",
        "Adventurer | false",
        "Dehling | false",
        "Dehlingers | false",
        "Josh Dehlinger | false",
        "Prof Dehlinger | false",
        "'' | false",
    }, delimiter = '|')
    void onlyTheProfessorsNameIsRecognized(String name, boolean recognized) {
        assertEquals(recognized, Professor.isProfessor(name));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "dehlinger | Professor Dehlinger",
        "'  DEHLINGER ' | Professor Dehlinger",
        "Professor Dehlinger | Professor Dehlinger",
        "Ada | Ada",
        "'  Ada ' | '  Ada '",
    }, delimiter = '|')
    void theProfessorIsAlwaysShownWithTheirTitle(String typed, String shown) {
        assertEquals(shown, Professor.displayName(typed));
    }

    @ParameterizedTest
    @CsvSource({"dehlinger, Professor Dehlinger", "Ada, Ada"})
    void thePlayerCarriesTheNameAsShown(String typed, String shown) {
        Player player = new Player(typed, new Position(1, 1));

        assertEquals(shown, player.name());
        assertEquals(Professor.isProfessor(typed), player.isProfessor());
    }
}
