package edu.towson.cosc442.halls7800.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.world.Direction;
import javafx.scene.input.KeyCode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for {@link InputMapper}, which decides which command each key sends (Issue #45).
 * {@code KeyCode} is a plain enum, so no JavaFX toolkit is started. Commands are compared by
 * their save token ({@code encode()}), which is what a save and its replay record.
 */
class InputMapperTest {

    @ParameterizedTest
    @CsvSource({
        "UP, M:NORTH", "W, M:NORTH", "NUMPAD8, M:NORTH", "KP_UP, M:NORTH",
        "DOWN, M:SOUTH", "S, M:SOUTH", "NUMPAD2, M:SOUTH", "KP_DOWN, M:SOUTH",
        "LEFT, M:WEST", "A, M:WEST", "NUMPAD4, M:WEST", "KP_LEFT, M:WEST",
        "RIGHT, M:EAST", "D, M:EAST", "NUMPAD6, M:EAST", "KP_RIGHT, M:EAST",
        "Q, M:NORTH_WEST", "NUMPAD7, M:NORTH_WEST",
        "E, M:NORTH_EAST", "NUMPAD9, M:NORTH_EAST",
        "Z, M:SOUTH_WEST", "NUMPAD1, M:SOUTH_WEST",
        "C, M:SOUTH_EAST", "NUMPAD3, M:SOUTH_EAST",
        "SPACE, W", "NUMPAD5, W",
        "X, X:*",
        "G, G",
        "F, F",
        "PAGE_DOWN, S:D",
        "PAGE_UP, S:U",
    })
    void eachGameKeySendsItsCommand(KeyCode key, String token) {
        assertEquals(token, InputMapper.fromKey(key).encode());
    }

    /** Keys that the screen handles itself (items, menus, help) or that do nothing send no command. */
    @ParameterizedTest
    @EnumSource(value = KeyCode.class, names = {"U", "R", "T", "J", "L", "M", "N", "F1", "TAB", "ESCAPE",
        "ENTER", "DIGIT1", "B", "SHIFT", "NUMPAD0", "F2"})
    void otherKeysSendNoCommand(KeyCode key) {
        assertNull(InputMapper.fromKey(key));
    }

    @ParameterizedTest
    @CsvSource({"'>', S:D", "'<', S:U"})
    void typedStairSymbolsSendTheStairsCommand(String character, String token) {
        assertEquals(token, InputMapper.fromTyped(character).encode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?", "g", ".", "", ">>"})
    void otherTypedTextSendsNoCommand(String character) {
        assertNull(InputMapper.fromTyped(character));
    }

    /** Examine mode moves its cursor with the same keys as the player. */
    @ParameterizedTest
    @CsvSource({"UP, NORTH", "D, EAST", "NUMPAD1, SOUTH_WEST", "Q, NORTH_WEST", "KP_DOWN, SOUTH"})
    void movementKeysGiveTheirDirection(KeyCode key, Direction direction) {
        assertEquals(direction, InputMapper.directionFor(key));
    }

    @ParameterizedTest
    @EnumSource(value = KeyCode.class, names = {"SPACE", "X", "G", "PAGE_DOWN", "L", "ESCAPE"})
    void otherKeysGiveNoDirection(KeyCode key) {
        assertNull(InputMapper.directionFor(key));
    }

    /** The help panel names the keys above. */
    @ParameterizedTest
    @ValueSource(strings = {"W A S D", "Q E Z C", "Space", "Close a door    X", "Search          F",
        "Page Down / Page Up", "Pick up         G", "Examine         L"})
    void theHelpTextDescribesTheKeys(String text) {
        assertTrue(InputMapper.CONTROLS.contains(text), text);
    }
}
