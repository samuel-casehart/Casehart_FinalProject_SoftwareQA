package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Golden master for the hand-drawn floors (#12): the Atrium, the Sanctum and Orientation must stay
 * exactly as drawn. Each floor is checked through the source that builds it, by size, stairs and a
 * fingerprint of every tile. If one of these fails, a layout changed.
 */
class FixedLayoutsTest {

    @Test
    void theAtriumIsUnchanged() {
        Floor atrium = new ProceduralFloorSource(1L).createFloor(0);

        assertEquals(41, atrium.width());
        assertEquals(16, atrium.height());
        assertEquals(new Position(26, 14), atrium.entrance());
        assertEquals(new Position(38, 7), atrium.exit());
        assertEquals(Terrain.STAIRS_UP, atrium.terrainAt(new Position(22, 15)));
        assertEquals("357083007063df16", DungeonGeneratorTest.fingerprint(atrium));
    }

    @Test
    void theSanctumIsUnchanged() {
        Floor sanctum = new ProceduralFloorSource(1L).createFloor(10);

        assertEquals(39, sanctum.width());
        assertEquals(18, sanctum.height());
        assertEquals(new Position(19, 16), sanctum.entrance());
        assertNull(sanctum.exit());
        assertEquals(1, sanctum.count(Terrain.ALTAR));
        assertEquals("26f775408d1820c4", DungeonGeneratorTest.fingerprint(sanctum));
    }

    @Test
    void orientationIsUnchanged() {
        Floor orientation = new TutorialFloorSource().createFloor(0);

        assertEquals(52, orientation.width());
        assertEquals(9, orientation.height());
        assertEquals(new Position(3, 4), orientation.entrance());
        assertEquals(new Position(42, 4), orientation.exit());
        assertEquals(1, orientation.count(Terrain.SECRET_DOOR));
        assertEquals("233993e0c276c744", DungeonGeneratorTest.fingerprint(orientation));
    }

    /** No code can redraw a layout: a change would carry over to every later game in the process. */
    @Test
    void theLayoutsCannotBeChanged() {
        for (List<String> layout : List.of(FixedLayouts.ATRIUM, FixedLayouts.SANCTUM, FixedLayouts.ORIENTATION)) {
            assertThrows(UnsupportedOperationException.class, () -> layout.set(0, "#"));
            assertThrows(UnsupportedOperationException.class, () -> layout.add("#"));
        }
    }
}
