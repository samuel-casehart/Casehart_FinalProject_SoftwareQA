package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for {@link CommandCodec#decode}, which turns saved tokens back into commands (Issue #17).
 * Every token a command writes decodes to that command again; anything else is rejected with
 * "Malformed token", and a missing argument is checked for rather than caught as a
 * {@link NullPointerException}.
 */
class CommandCodecTest {

    @ParameterizedTest
    @ValueSource(strings = {"M:NORTH", "M:NORTH_WEST", "W", "F", "G", "S:D", "S:U", "X:EAST", "X:*", "R:3", "U:0",
        "T:12"})
    void everyCommandTokenDecodesToTheSameCommand(String token) {
        assertEquals(token, CommandCodec.decode(token).encode());
    }

    @ParameterizedTest
    @CsvSource({"MoveCommand, M:SOUTH", "WaitCommand, W", "SearchCommand, F", "PickUpCommand, G",
        "StairsCommand, S:D", "CloseDoorCommand, X:*", "DropCommand, R:1", "UseItemCommand, U:1",
        "ThrowCommand, T:1"})
    void eachCodeMakesItsOwnKindOfCommand(String kind, String token) {
        assertEquals(kind, CommandCodec.decode(token).getClass().getSimpleName());
    }

    @Test
    void spacesAroundATokenAreIgnored() {
        assertEquals("M:EAST", CommandCodec.decode("  M:EAST \n").encode());
    }

    /** Menu actions are not commands; {@link CommandCodec#apply} performs them. */
    @ParameterizedTest
    @ValueSource(strings = {"BUY:2", "SELL:0", "PERK:TOUGH", "SHOP:CLOSE", "SHOP"})
    void menuActionsAreNotCommands(String token) {
        assertNull(CommandCodec.decode(token));
    }

    /** Codes that take no argument ignore one; stairs without an argument go up. */
    @ParameterizedTest
    @CsvSource({"W:extra, W", "F:1, F", "G:x, G", "S, S:U", "S:sideways, S:U"})
    void extraOrMissingArgumentsThatDoNotMatter(String token, String decoded) {
        assertEquals(decoded, CommandCodec.decode(token).encode());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "M", "X", "R", "U", "T",           // a missing argument
        "M:", "R:", "U:",                  // an empty one
        "M:UP", "M:north", "X:LEFT",       // not a direction
        "R:x", "U:1.5", "T:", "T:9999999999", // not a slot number
        "Q", "", "MOVE:NORTH", "m:NORTH",  // not a code
    })
    void anythingElseIsAMalformedToken(String token) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> CommandCodec.decode(token));

        assertEquals("Malformed token '" + token + "'", e.getMessage());
    }

    /**
     * A token with its argument missing is rejected by checking for it. Catching a
     * NullPointerException instead would also hide a real one from a bug in a command (#17).
     */
    @ParameterizedTest
    @ValueSource(strings = {"M", "X", "R", "U", "T"})
    void aMissingArgumentIsCheckedNotCaught(String token) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> CommandCodec.decode(token));

        assertFalse(e.getCause() instanceof NullPointerException, () -> "caused by " + e.getCause());
        assertEquals("Token '" + token + "' needs an argument", e.getCause().getMessage());
    }

    @Test
    void anUnknownCodeSaysSo() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> CommandCodec.decode("Q:1"));

        assertEquals("Unknown token 'Q:1'", e.getCause().getMessage());
    }

    @Test
    void aBadNumberKeepsTheParsersReason() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> CommandCodec.decode("U:x"));

        assertInstanceOf(NumberFormatException.class, e.getCause());
    }
}
