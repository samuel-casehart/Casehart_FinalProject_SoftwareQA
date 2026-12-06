package edu.towson.cosc442.halls7800.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameEvent;
import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Characterization tests for {@link Combat} (Issue #7): how attacks during play are reported,
 * which events and statistics they produce, how the victim reacts, and how deaths are handled.
 * The rolls themselves are covered by {@link CombatResolverTest}.
 *
 * <p>The player stands at (1,1) with no armor and a giant rat (no armor) next to them. Attacks use
 * fixed profiles so that every roll is scripted: a hit roll below the hit chance, a crit roll, the
 * damage roll (the offset from the minimum) and, for on-hit effects, the effect roll.
 */
class CombatTest {

    private static final Position RAT_AT = new Position(2, 1);
    private static final Position FAR_AWAY = new Position(12, 2);

    /** Deals exactly 3 physical damage and never crits. */
    private static final AttackProfile HIT_3 = profile(3, DamageType.PHYSICAL, 0, null, 0);

    private GameSession game;
    private Player player;
    private Monster rat;
    private final List<GameEvent> events = new ArrayList<>();

    private static AttackProfile profile(int damage, DamageType type, int critPercent, EffectType effect,
            int effectPercent) {
        return new AttackProfile(10, damage, damage, type, critPercent, effect, effectPercent, 4, 1, "hit");
    }

    @BeforeEach
    void setUp() {
        game = new GameSession(1L, new FixedFloorSource().add("Room",
                "##############",
                "#@...........#",
                "#............#",
                "##############"), "Tester");
        player = game.player();
        player.setWornArmor(null);
        rat = new Monster(MonsterType.GIANT_RAT, RAT_AT, false);
        game.addMonster(rat);
        game.refreshVisibility();
        game.events().subscribe(events::add);
    }

    private ScriptedRng rolls(int... values) {
        ScriptedRng rng = new ScriptedRng(values);
        game.setRng(RandomStream.COMBAT, rng);
        return rng;
    }

    /** Events other than the MESSAGE event every log entry produces. */
    private List<GameEvent.Type> eventTypes() {
        return events.stream().map(GameEvent::type).filter(t -> t != GameEvent.Type.MESSAGE).toList();
    }

    private String lastMessage() {
        return game.messages().lastText();
    }

    // ---- the player attacks ----

    @Test
    void aMissIsReportedAndAnnounced() {
        rolls(99);

        AttackResult result = Combat.attackWith(game, player, rat, HIT_3, false);

        assertFalse(result.hit());
        assertEquals("You miss the giant rat.", lastMessage());
        assertEquals(List.of(GameEvent.Type.ATTACK_MISSED), eventTypes());
        assertEquals(0, game.stats().damageDealt());
    }

    @Test
    void aRangedMissNamesTheAttack() {
        rolls(99);

        Combat.attackWith(game, player, rat, HIT_3, true);

        assertEquals("You hit the giant rat, but misses.", lastMessage());
    }

    @Test
    void aHitIsReportedCountedAndAnnounced() {
        rolls(0, 50, 0);

        AttackResult result = Combat.attackWith(game, player, rat, HIT_3, false);

        assertEquals(3, result.damage());
        assertEquals("You hit the giant rat for 3.", lastMessage());
        assertEquals(List.of(GameEvent.Type.ATTACK_HIT), eventTypes());
        assertEquals(3, game.stats().damageDealt());
        assertEquals(MonsterType.GIANT_RAT.maxHp() - 3, rat.hp());
    }

    @Test
    void aCriticalHitIsReportedWithEmphasis() {
        rolls(0, 0, 0);

        Combat.attackWith(game, player, rat, profile(3, DamageType.PHYSICAL, 100, null, 0), false);

        assertEquals("Critical! You hit the giant rat for 5!", lastMessage());
    }

    @Test
    void anImmuneMonsterIsUnharmed() {
        Monster ooze = new Monster(MonsterType.MEMORY_LEAK_OOZE, new Position(1, 2), false);
        game.addMonster(ooze);
        rolls(0, 50, 0);

        Combat.attackWith(game, player, ooze, profile(3, DamageType.POISON, 0, null, 0), false);

        assertEquals("You hit the memory-leak ooze, but the memory-leak ooze is unharmed.", lastMessage());
        assertEquals(MonsterType.MEMORY_LEAK_OOZE.maxHp(), ooze.hp());
    }

    @Test
    void aHitForNothingSaysSo() {
        rolls(0, 50, 0);

        Combat.attackWith(game, player, rat, profile(0, DamageType.PHYSICAL, 0, null, 0), false);

        assertEquals("You hit the giant rat, but it does no damage.", lastMessage());
    }

    @Test
    void absorbedDamageIsReported() {
        rat.applyEffect(EffectType.SHIELDED, 10, 2);
        rolls(0, 50, 0);

        Combat.attackWith(game, player, rat, HIT_3, false);

        assertEquals("You hit the giant rat for 1 (2 absorbed).", lastMessage());
    }

    @Test
    void anOnHitEffectIsReportedAfterTheHit() {
        rolls(0, 50, 0, 0);

        Combat.attackWith(game, player, rat, profile(3, DamageType.PHYSICAL, 0, EffectType.POISONED, 100), false);

        assertEquals("You hit the giant rat for 3.", game.messages().recent(2).get(0).text());
        assertEquals("The giant rat is poisoned.", lastMessage());
    }

    /** A sleeping monster is helpless: no hit or crit roll, only the damage roll, and the hit is critical. */
    @Test
    void aMonsterThatIsAttackedHuntsThePlayer() {
        Monster sleeper = new Monster(MonsterType.GIANT_RAT, new Position(1, 2), true);
        game.addMonster(sleeper);
        rolls(0);
        player.setPosition(new Position(2, 2));

        AttackResult result = Combat.attackWith(game, player, sleeper, HIT_3, true);

        assertTrue(result.critical());
        assertEquals(Monster.State.HUNTING, sleeper.state());
        assertEquals(new Position(2, 2), sleeper.lastKnownPlayerPosition());
    }

    @Test
    void aSplittingMonsterSplitsWhenHurt() {
        Monster ooze = new Monster(MonsterType.MEMORY_LEAK_OOZE, new Position(5, 1), false);
        game.addMonster(ooze);
        rolls(0, 50, 0);

        Combat.attackWith(game, player, ooze, HIT_3, false);

        assertEquals(2, game.monsters().stream().filter(m -> m.type() == MonsterType.MEMORY_LEAK_OOZE).count());
    }

    @Test
    void killingAMonsterRemovesIt() {
        rat.takeDamage(rat.hp() - 3);
        rolls(0, 50, 0);

        AttackResult result = Combat.attackWith(game, player, rat, HIT_3, false);

        assertTrue(result.killed());
        assertFalse(game.monsters().contains(rat));
        assertEquals(1, game.stats().totalKills());
    }

    // ---- monsters attack ----

    @Test
    void aMonsterHittingThePlayerHurtsThem() {
        rolls(0, 50, 0);

        Combat.attackWith(game, rat, player, HIT_3, false);

        assertEquals("The giant rat hits you for 3.", lastMessage());
        assertEquals(List.of(GameEvent.Type.PLAYER_HURT), eventTypes());
        assertEquals(3, game.stats().damageTaken());
        assertEquals(0, game.stats().damageDealt());
    }

    @Test
    void aMonsterMissingThePlayerIsAnnounced() {
        rolls(99);

        Combat.attackWith(game, rat, player, HIT_3, false);

        assertEquals("The giant rat misses you.", lastMessage());
        assertEquals(List.of(GameEvent.Type.ATTACK_MISSED), eventTypes());
    }

    @Test
    void aMonsterThatKillsThePlayerEndsTheRun() {
        player.takeDamage(player.hp() - 3);
        rolls(0, 50, 0);

        Combat.attackWith(game, rat, player, HIT_3, false);

        assertEquals(GamePhase.DEAD, game.phase());
        assertEquals("slain by the giant rat", game.stats().causeOfDeath());
    }

    @Test
    void aThiefStealsGoldAfterHittingThePlayer() {
        Monster thief = new Monster(MonsterType.SESSION_HIJACKER, new Position(1, 2), false);
        game.addMonster(thief);
        player.addGold(100 - player.gold());
        rolls(0, 50, 0);

        Combat.attackWith(game, thief, player, HIT_3, false);

        assertEquals(85, player.gold());
        assertEquals(15, thief.stolenGold());
    }

    @Test
    void monstersFightingOutOfSightAreNotReported() {
        Monster other = new Monster(MonsterType.GIANT_RAT, FAR_AWAY, false);
        game.addMonster(other);
        player.applyEffect(EffectType.BLINDED, 5, 0);
        game.refreshVisibility();
        int messages = game.messages().all().size();
        rolls(0, 50, 0);

        Combat.attackWith(game, rat, other, HIT_3, false);

        assertEquals(messages, game.messages().all().size());
        assertEquals(List.of(), eventTypes());
        assertEquals(0, game.stats().damageDealt());
        assertEquals(0, game.stats().damageTaken());
    }

    @Test
    void monstersFightingInSightAreReportedWithoutAnEvent() {
        Monster other = new Monster(MonsterType.GIANT_RAT, new Position(3, 1), false);
        game.addMonster(other);
        game.refreshVisibility();
        rolls(0, 50, 0);

        Combat.attackWith(game, rat, other, HIT_3, false);

        assertEquals("The giant rat hits the giant rat for 3.", lastMessage());
        assertEquals(List.of(), eventTypes());
    }

    // ---- the companion ----

    @Test
    void aCompanionsAttackIsAnnounced() {
        assertTrue(game.recruitCompanion());
        Companion doc = game.companion();
        rolls(0, 50, 0);

        Combat.attackWith(game, doc, rat, HIT_3, false);

        assertEquals(List.of(GameEvent.Type.ATTACK_HIT), eventTypes());
        assertEquals(0, game.stats().damageDealt());
    }

    /** A monster's attack on Doc is signalled like Doc's own attacks, so it is heard (#32). */
    @Test
    void aMonsterHittingDocIsReportedAsAHit() {
        assertTrue(game.recruitCompanion());
        Companion doc = game.companion();
        int hp = doc.hp();
        rolls(0, 50, 0, 0); // Doc wears armor: the last roll is how much it stops (none)

        Combat.attackWith(game, rat, doc, HIT_3, false);

        assertEquals(hp - 3, doc.hp());
        assertEquals(List.of(GameEvent.Type.ATTACK_HIT), eventTypes());
        assertEquals(0, game.stats().damageTaken());
    }

    @Test
    void aMonsterMissingDocIsReportedAsAMiss() {
        assertTrue(game.recruitCompanion());
        Companion doc = game.companion();
        rolls(99);

        Combat.attackWith(game, rat, doc, HIT_3, false);

        assertEquals(List.of(GameEvent.Type.ATTACK_MISSED), eventTypes());
    }

    @Test
    void aCompanionThatIsKnockedOutGoesHome() {
        assertTrue(game.recruitCompanion());
        Companion doc = game.companion();
        doc.takeDamage(doc.hp() - 3);
        rolls(0, 50, 0, 0); // Doc wears armor: the last roll is how much it stops (none)

        Combat.attackWith(game, rat, doc, HIT_3, false);

        assertNull(game.companion());
        assertEquals("Doc yelps and scampers back up to the Atrium to rest.", lastMessage());
    }

    // ---- choosing the attack ----

    @Test
    void aMeleeAttackUsesTheAttackersMeleeProfile() {
        rolls(99);

        AttackResult result = Combat.attack(game, rat, player, false);

        assertFalse(result.hit());
        assertEquals("The giant rat misses you.", lastMessage());
    }

    @Test
    void aRangedAttackNeedsARangedProfile() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Combat.attack(game, rat, player, true));

        assertEquals(rat.name() + " has no ranged attack", e.getMessage());
    }
}
