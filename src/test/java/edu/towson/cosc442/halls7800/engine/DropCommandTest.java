package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Characterization tests for {@link DropCommand} (Issue #15: written before its item-selection
 * code is shared, and checked against the code before the change). The player starts at (1,1)
 * with the starting dagger wielded (slot a) and the TU hoodie worn (slot b).
 */
class DropCommandTest {

    private static final Position HERE = new Position(1, 1);

    private GameSession game;
    private Player player;

    @BeforeEach
    void setUp() {
        game = new GameSession(1L, new FixedFloorSource().add("Room",
                "#####",
                "#@..#",
                "#####"), "Tester");
        player = game.player();
    }

    private int give(Item item) {
        player.inventory().add(item);
        return player.inventory().items().indexOf(item);
    }

    private CommandResult drop(int slot) {
        return new DropCommand(slot).execute(game);
    }

    @Test
    void aDropIsSavedAsItsSlot() {
        assertEquals("R:4", new DropCommand(4).encode());
    }

    @Test
    void anEmptySlotHasNothingToDrop() {
        assertEquals(CommandResult.rejected("You don't have that item."), drop(17));
    }

    @Test
    void theWholeStackIsDroppedUnderThePlayer() {
        ThrownWeapon darts = new ThrownWeapon(ThrownWeapon.Kind.DART, 5);
        int slot = give(darts);

        CommandResult result = drop(slot);

        assertEquals(CommandResult.acted(player.actionCost(), "You drop 5 darts."), result);
        assertEquals(List.of(darts), game.itemsAt(HERE));
        assertEquals(-1, player.inventory().items().indexOf(darts));
    }

    @Test
    void theWieldedWeaponIsPutAwayFirst() {
        Weapon dagger = player.weapon();

        CommandResult result = drop(0);

        assertEquals("You drop a +0 dagger.", result.message());
        assertNull(player.weapon());
        assertSame(dagger, game.itemsAt(HERE).get(0));
        assertEquals(Armor.Kind.TU_HOODIE, player.wornArmor().kind());
    }

    @Test
    void theWornArmorIsTakenOffFirst() {
        Weapon dagger = player.weapon();

        CommandResult result = drop(1);

        assertEquals("You drop a +0 worn TU hoodie.", result.message());
        assertNull(player.wornArmor());
        assertSame(dagger, player.weapon());
    }

    /** A spare weapon in the pack is dropped without touching the one in hand. */
    @Test
    void aSpareWeaponLeavesTheWieldedOneInHand() {
        Weapon dagger = player.weapon();
        int slot = give(new Weapon(Weapon.Kind.MACE, 0, true));

        drop(slot);

        assertSame(dagger, player.weapon());
        assertEquals(Armor.Kind.TU_HOODIE, player.wornArmor().kind());
    }

    @Test
    void aCursedWeaponWillNotComeOff() {
        Weapon cursed = new Weapon(Weapon.Kind.MACE, -2, true);
        int slot = give(cursed);
        player.setWeapon(cursed);

        CommandResult result = drop(slot);

        assertEquals(CommandResult.rejected("The cursed -2 mace won't come off!"), result);
        assertSame(cursed, player.weapon());
        assertEquals(List.of(), game.itemsAt(HERE));
    }

    /** A cursed item that is not equipped can be dropped like any other. */
    @Test
    void aCursedItemInThePackCanBeDropped() {
        Weapon cursed = new Weapon(Weapon.Kind.MACE, -2, true);
        int slot = give(cursed);

        CommandResult result = drop(slot);

        assertEquals("You drop a -2 mace.", result.message());
        assertEquals(List.of(cursed), game.itemsAt(HERE));
    }
}
