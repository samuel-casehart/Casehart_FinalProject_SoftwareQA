package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.progression.Perk;
import edu.towson.cosc442.halls7800.world.Direction;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Converts recorded tokens back into actions. A run recording is a list of tokens, one per player
 * action, in the order they happened.
 *
 * <p>Timed commands use the token from {@link Command#encode()}. Instant menu actions, which
 * are not commands, use these tokens:
 * <ul>
 *   <li>{@code BUY:n} / {@code SELL:n} — shop purchase or sale</li>
 *   <li>{@code PERK:NAME} — perk choice</li>
 *   <li>{@code SHOP:CLOSE} — leaving the shop screen</li>
 * </ul>
 */
public final class CommandCodec {

    /** Codes of instant menu actions: not commands, but performed by {@link #apply}. */
    private static final Set<String> MENU_CODES = Set.of("BUY", "SELL", "PERK", "SHOP");

    /** How each command code builds its command from the code and its argument (null if none). */
    private static final Map<String, BiFunction<String, String, Command>> COMMANDS = Map.of(
            "M", (code, arg) -> new MoveCommand(Direction.valueOf(required(code, arg))),
            "W", (code, arg) -> new WaitCommand(),
            "F", (code, arg) -> new SearchCommand(),
            "G", (code, arg) -> new PickUpCommand(),
            "S", (code, arg) -> "D".equals(arg) ? StairsCommand.descend() : StairsCommand.ascend(),
            "X", (code, arg) -> new CloseDoorCommand(
                    "*".equals(required(code, arg)) ? null : Direction.valueOf(arg)),
            "R", (code, arg) -> new DropCommand(Integer.parseInt(required(code, arg))),
            "U", (code, arg) -> new UseItemCommand(Integer.parseInt(required(code, arg))),
            "T", (code, arg) -> new ThrowCommand(Integer.parseInt(required(code, arg))));

    private CommandCodec() {
    }

    /**
     * Decodes a timed-command token.
     *
     * @param token a token such as "M:NORTH", "W" or "U:3"
     * @return the command, or {@code null} if the token is a menu action instead
     * @throws IllegalArgumentException if the token is malformed: an unknown code, or a missing or
     *     invalid argument
     */
    public static Command decode(String token) {
        String[] parts = token.trim().split(":", 2);
        String code = parts[0];
        String arg = parts.length > 1 ? parts[1] : null;
        if (MENU_CODES.contains(code)) {
            return null;
        }
        try {
            BiFunction<String, String, Command> parser = COMMANDS.get(code);
            if (parser == null) {
                throw new IllegalArgumentException("Unknown token '" + token + "'");
            }
            return parser.apply(code, arg);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Malformed token '" + token + "'", e);
        }
    }

    /**
     * @return the argument
     * @throws IllegalArgumentException if the code was given without one
     */
    private static String required(String code, String arg) {
        if (arg == null) {
            throw new IllegalArgumentException("Token '" + code + "' needs an argument");
        }
        return arg;
    }

    /**
     * Applies one recorded token to a session: submits it if it is a command, or performs the
     * menu action it names.
     *
     * @param session the game
     * @param token the recorded token
     */
    public static void apply(GameSession session, String token) {
        Command command = decode(token);
        if (command != null) {
            session.submit(command);
            return;
        }
        String[] parts = token.trim().split(":", 2);
        switch (parts[0]) {
            case "BUY" -> session.buy(Integer.parseInt(parts[1]));
            case "SELL" -> session.sell(Integer.parseInt(parts[1]));
            case "PERK" -> session.choosePerk(Perk.valueOf(parts[1]));
            case "SHOP" -> session.closeShop();
            default -> throw new IllegalArgumentException("Unknown token '" + token + "'");
        }
    }
}
