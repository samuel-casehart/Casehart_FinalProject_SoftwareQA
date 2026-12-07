package edu.towson.cosc442.halls7800.entity;

import java.util.Locale;

/**
 * The Easter egg (#9): an adventurer named Dehlinger is the professor. Everywhere the name is
 * shown they are Professor Dehlinger, the Atrium greets them, and a few residents react.
 *
 * <p>It is cosmetic only: it changes what is said and shown, never the dungeon, the rules or any
 * random roll, so a professor's run plays out exactly like anyone else's on the same seed.
 */
public final class Professor {

    /** The name as it is always shown. */
    public static final String DISPLAY_NAME = "Professor Dehlinger";

    /** The extra greeting at the start of the professor's run. */
    public static final String GREETING = "Welcome back, Professor Dehlinger. The Halls have gone untested for far "
            + "too long. Word in the Atrium is that the Tiger who built this place is hoping for an A.";

    private static final String NAME = "dehlinger";

    private Professor() {
    }

    /**
     * @param name a name as typed, or as saved
     * @return {@code true} for "Dehlinger" or "Professor Dehlinger", in any capitals, with or
     *     without surrounding spaces
     */
    public static boolean isProfessor(String name) {
        String plain = name.strip().toLowerCase(Locale.ROOT);
        return plain.equals(NAME) || plain.equals(DISPLAY_NAME.toLowerCase(Locale.ROOT));
    }

    /**
     * @param name a name as typed
     * @return {@link #DISPLAY_NAME} for the professor; any other name unchanged
     */
    public static String displayName(String name) {
        return isProfessor(name) ? DISPLAY_NAME : name;
    }
}
