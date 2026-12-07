package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.Difficulty;
import edu.towson.cosc442.halls7800.engine.FloorContents;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.SeedDeriver;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Trap;
import edu.towson.cosc442.halls7800.world.Zone;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for {@link ProceduralFloorSource}, the standard dungeon: which floor each depth gets, and
 * what each floor starts with.
 *
 * <ul>
 *   <li><b>Golden master:</b> fixed run seeds must keep producing exactly the same monsters, loot
 *       and traps. Saves are replayed from the seed, so a change here breaks them.</li>
 *   <li><b>Properties:</b> the contents of every floor from many seeds follow the placement rules.</li>
 * </ul>
 */
class ProceduralFloorSourceTest {

    /** Run seeds for the property tests: 25 runs of 9 generated floors. */
    private static final int RUNS = 25;

    /** Everything a floor starts with, hashed: monsters, NPCs, item piles and traps, in order. */
    static String fingerprint(FloorContents contents) {
        StringBuilder text = new StringBuilder();
        for (Monster m : contents.monsters()) {
            text.append(m.type()).append(m.position()).append(m.isAsleep()).append(m.maxHp()).append(';');
        }
        for (Npc npc : contents.npcs()) {
            text.append(npc.role()).append(npc.position()).append(';');
        }
        for (Map.Entry<Position, List<Item>> pile : contents.piles().entrySet()) {
            text.append(pile.getKey());
            for (Item item : pile.getValue()) {
                text.append(item.getClass().getSimpleName()).append('x').append(item.quantity())
                        .append('v').append(item.value()).append(',');
            }
            text.append(';');
        }
        contents.traps().forEach((p, trap) -> text.append(p).append(trap.type()).append(trap.isHidden()).append(';'));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // --- which floor each depth gets ---

    @Test
    void theAtriumAndTheSanctumAreHandDrawn() {
        ProceduralFloorSource source = new ProceduralFloorSource(42L);

        Floor atrium = source.createFloor(0);
        Floor sanctum = source.createFloor(10);

        assertEquals(Zone.ATRIUM.title(), atrium.name());
        assertEquals(0, atrium.depth());
        assertEquals(FixedLayouts.ATRIUM.get(0).length(), atrium.width());
        assertEquals(FixedLayouts.ATRIUM.size(), atrium.height());
        assertEquals(Zone.SANCTUM.title(), sanctum.name());
        assertEquals(10, sanctum.depth());
        assertEquals(FixedLayouts.SANCTUM.size(), sanctum.height());
    }

    /** A generated floor comes from the run seed and the depth only. */
    @ParameterizedTest
    @CsvSource({"1", "5", "9"})
    void aGeneratedFloorIsSeededByTheRunAndTheDepth(int depth) {
        long layoutSeed = SeedDeriver.derive(42L, depth, RandomStream.LAYOUT);

        Floor floor = new ProceduralFloorSource(42L).createFloor(depth);

        assertEquals(DungeonGeneratorTest.fingerprint(new DungeonGenerator().generate(depth, layoutSeed, true)),
                DungeonGeneratorTest.fingerprint(floor));
        assertEquals(depth, floor.depth());
    }

    @ParameterizedTest
    @CsvSource({"-1", "11"})
    void thereAreNoFloorsOutsideTheDungeon(int depth) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new ProceduralFloorSource(42L).createFloor(depth));

        assertEquals("No floor at depth " + depth, e.getMessage());
    }

    @Test
    void theDungeonEndsAtTheSanctum() {
        ProceduralFloorSource source = new ProceduralFloorSource(42L);

        assertEquals(10, source.deepestDepth());
        assertEquals(42L, source.runSeed());
        assertFalse(source.isTutorial());
    }

    // --- the hand-drawn floors' contents ---

    @Test
    void theAtriumHasItsResidentsAndNothingElse() {
        ProceduralFloorSource source = new ProceduralFloorSource(42L);

        FloorContents contents = source.populate(source.createFloor(0));

        assertEquals(8, contents.npcs().size());
        assertEquals(List.of(), contents.monsters());
        assertEquals(Map.of(), contents.piles());
        assertEquals(Map.of(), contents.traps());
    }

    /** Only the guardian waits in the Sanctum; harder runs make it tougher (125%). */
    @ParameterizedTest
    @CsvSource({"FRESHMAN, 180", "UNDERGRADUATE, 180", "GRADUATE, 225"})
    void theSanctumHoldsOnlyTheRegistrar(Difficulty difficulty, int hp) {
        ProceduralFloorSource source = new ProceduralFloorSource(42L, difficulty);

        FloorContents contents = source.populate(source.createFloor(10));

        assertEquals(1, contents.monsters().size());
        Monster registrar = contents.monsters().get(0);
        assertEquals(MonsterType.HOLLOW_REGISTRAR, registrar.type());
        assertEquals(hp, registrar.maxHp());
        assertEquals(hp, registrar.hp());
        assertEquals(Map.of(), contents.piles());
    }

    // --- golden master ---

    @ParameterizedTest
    @CsvSource({
        "1, UNDERGRADUATE, 6abecca6165eef41",
        "2, UNDERGRADUATE, 7b53e4bdd2ac8b4c",
        "3, UNDERGRADUATE, dbdf28d726893598",
        "4, UNDERGRADUATE, e8a090a40011e371",
        "5, UNDERGRADUATE, 273796f169a7b9a0",
        "6, UNDERGRADUATE, e4923ed882063f9e",
        "7, UNDERGRADUATE, d869b45a723c0898",
        "8, UNDERGRADUATE, cd0f539eb4a30aed",
        "9, UNDERGRADUATE, cbb3f982d13ce616",
        "2, FRESHMAN, 16461a85b5577b4e",
        "2, GRADUATE, 0c603ef2eebf09f9",
    })
    void seed42StillPopulatesItsFloorsTheSameWay(int depth, Difficulty difficulty, String expected) {
        ProceduralFloorSource source = new ProceduralFloorSource(42L, difficulty);

        assertEquals(expected, fingerprint(source.populate(source.createFloor(depth))));
    }

    // --- properties of every populated floor ---

    /** A populated floor with the run seed and depth it came from, for failure messages. */
    private record Sample(long seed, int depth, Floor floor, FloorContents contents) {
        @Override
        public String toString() {
            return "seed " + seed + ", depth " + depth;
        }
    }

    private static List<Sample> samples;

    /** Every generated depth of {@link #RUNS} runs, populated once. */
    private static synchronized List<Sample> samples() {
        if (samples == null) {
            List<Sample> all = new ArrayList<>();
            for (long run = 1; run <= RUNS; run++) {
                long seed = run * 104729L;
                ProceduralFloorSource source = new ProceduralFloorSource(seed);
                for (int depth = 1; depth <= 9; depth++) {
                    Floor floor = source.createFloor(depth);
                    all.add(new Sample(seed, depth, floor, source.populate(floor)));
                }
            }
            samples = List.copyOf(all);
        }
        return samples;
    }

    private static Room.Role roleAt(Floor floor, Position p) {
        Room room = floor.roomAt(p);
        return room == null ? null : room.role();
    }

    /**
     * Monsters start on separate open tiles, off the stairs, in ordinary or exit rooms and more
     * than 6 tiles from the arrival point, and each is a kind found at that depth. The one
     * exception is the zone boss, which sleeps in the exit room on floors 3, 6 and 9.
     */
    @Test
    void monstersStartWhereTheRulesAllow() {
        for (Sample sample : samples()) {
            Floor floor = sample.floor();
            MonsterType boss = ResidentPlacer.bossFor(sample.depth());
            Set<Position> taken = new HashSet<>();
            int bosses = 0;
            for (Monster m : sample.contents().monsters()) {
                Position p = m.position();
                Terrain t = floor.terrainAt(p);
                assertTrue(taken.add(p), sample + ": two monsters at " + p);
                assertTrue(t.isPassable() && t != Terrain.STAIRS_UP && t != Terrain.STAIRS_DOWN, sample + " " + m);
                if (m.type() == boss) {
                    bosses++;
                    assertEquals(Room.Role.EXIT, roleAt(floor, p), sample::toString);
                    assertTrue(m.isAsleep(), sample::toString);
                } else {
                    assertTrue(m.type().appearsAt(sample.depth()), sample + " " + m.type());
                    assertTrue(p.distanceTo(floor.entrance()) > MonsterPopulator.SAFE_RADIUS, sample + " " + p);
                    Room.Role role = roleAt(floor, p);
                    assertTrue(role == Room.Role.ORDINARY || role == Room.Role.EXIT, sample + " " + p);
                }
            }
            assertEquals(boss == null ? 0 : 1, bosses, sample::toString);
            assertTrue(sample.contents().monsters().size() > bosses, sample::toString);
        }
    }

    /** Warden Deng appears only on depth 4, beside the arrival point. */
    @Test
    void theWardenIsOnlyOnTheFirstFloorOfTheStacks() {
        for (Sample sample : samples()) {
            List<Npc> npcs = sample.contents().npcs();
            if (sample.depth() == ResidentPlacer.WARDEN_DEPTH) {
                assertEquals(1, npcs.size(), sample::toString);
                assertEquals(Npc.Role.WARDEN, npcs.get(0).role());
                assertEquals(1, npcs.get(0).position().distanceTo(sample.floor().entrance()), sample::toString);
            } else {
                assertEquals(List.of(), npcs, sample::toString);
            }
        }
    }

    /**
     * Traps are hidden on plain floor away from the arrival point and outside the entrance room,
     * vaults and hidden rooms, and there are as many as the depth calls for (or one more).
     */
    @Test
    void trapsAreHiddenWhereTheRulesAllow() {
        for (Sample sample : samples()) {
            Floor floor = sample.floor();
            Map<Position, Trap> traps = sample.contents().traps();
            int base = TrapPlacer.trapCount(sample.depth());
            assertTrue(traps.size() == base || traps.size() == base + 1, sample + ": " + traps.size());
            traps.forEach((p, trap) -> {
                assertEquals(Terrain.FLOOR, floor.terrainAt(p), sample + " " + p);
                assertTrue(p.distanceTo(floor.entrance()) > TrapPlacer.SAFE_RADIUS, sample + " " + p);
                Room.Role role = roleAt(floor, p);
                assertTrue(role == null || role == Room.Role.ORDINARY || role == Room.Role.EXIT, sample + " " + p);
                assertTrue(trap.isHidden(), sample::toString);
                assertTrue(TrapPlacer.tableFor(sample.depth()).weightOf(trap.type()) > 0, sample + " " + trap.type());
            });
        }
    }

    /**
     * Loot lies on open tiles; a vault holds gold and its key lies outside it; the first three
     * floors each hold one requirements page.
     */
    @Test
    void lootFollowsTheRules() {
        int vaults = 0;
        for (Sample sample : samples()) {
            Floor floor = sample.floor();
            Room vault = floor.roomWithRole(Room.Role.VAULT);
            int keys = 0;
            int pages = 0;
            boolean vaultGold = false;
            for (Map.Entry<Position, List<Item>> pile : sample.contents().piles().entrySet()) {
                Position p = pile.getKey();
                assertTrue(floor.isPassable(p), sample + " " + p);
                for (Item item : pile.getValue()) {
                    if (item instanceof KeyItem key) {
                        keys++;
                        assertEquals(sample.depth(), key.depth(), sample::toString);
                        assertTrue(vault == null || !vault.contains(p), sample::toString);
                    } else if (item instanceof QuestItem) {
                        pages += item.quantity();
                    } else if (item instanceof Gold && vault != null && vault.contains(p)) {
                        vaultGold = true;
                    }
                }
            }
            assertEquals(vault == null ? 0 : 1, keys, sample::toString);
            assertEquals(vault != null, vaultGold, sample::toString);
            assertEquals(sample.depth() <= LootPlacer.REQUIREMENTS_PAGE_FLOORS ? 1 : 0, pages, sample::toString);
            vaults += vault == null ? 0 : 1;
        }
        assertTrue(vaults > 0, "the samples include vaults, so the vault checks are not vacuous");
    }

    /** Graduate runs bring more groups and 125% monsters; freshman runs fewer groups. */
    @Test
    void difficultyChangesTheMonstersButNotTheLootOrTraps() {
        int freshman = 0;
        int undergraduate = 0;
        int graduate = 0;
        for (long seed = 1; seed <= 10; seed++) {
            for (int depth = 1; depth <= 9; depth++) {
                FloorContents easy = populate(seed, depth, Difficulty.FRESHMAN);
                FloorContents normal = populate(seed, depth, Difficulty.UNDERGRADUATE);
                FloorContents hard = populate(seed, depth, Difficulty.GRADUATE);
                freshman += easy.monsters().size();
                undergraduate += normal.monsters().size();
                graduate += hard.monsters().size();
                assertEquals(normal.traps().keySet(), hard.traps().keySet());
                assertEquals(normal.piles().keySet(), easy.piles().keySet());
                for (Monster m : hard.monsters()) {
                    assertEquals(Math.max(1, m.type().maxHp() * 125 / 100), m.maxHp());
                    assertEquals(m.maxHp(), m.hp());
                }
                for (Monster m : easy.monsters()) {
                    assertEquals(m.type().maxHp(), m.maxHp());
                }
            }
        }
        assertTrue(freshman < undergraduate && undergraduate < graduate,
                freshman + " / " + undergraduate + " / " + graduate);
    }

    private static FloorContents populate(long seed, int depth, Difficulty difficulty) {
        ProceduralFloorSource source = new ProceduralFloorSource(seed, difficulty);
        return source.populate(source.createFloor(depth));
    }
}
