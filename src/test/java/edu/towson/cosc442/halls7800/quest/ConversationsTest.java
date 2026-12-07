package edu.towson.cosc442.halls7800.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.WaitCommand;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Inventory;
import edu.towson.cosc442.halls7800.item.ItemGenerator;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.Wand;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.util.SplitMixRng;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Characterization tests for {@link Conversations} (Issue #7): what each Atrium resident says and
 * does at each stage of their quest. The player stands in an open 11 x 9 room; NPCs are created
 * beside them and spoken to directly.
 *
 * <p>Reward messages end with the result of handing over the reward, which is empty when the pack
 * has room, so those messages are compared after {@code strip()}.
 */
class ConversationsTest {

    private static final Position START = new Position(5, 4);
    private static final Position BESIDE = new Position(6, 4);

    private GameSession game;
    private Player player;
    private QuestLog quests;

    @BeforeEach
    void setUp() {
        game = newGame(
                "#############",
                "#...........#",
                "#...........#",
                "#...........#",
                "#....@......#",
                "#...........#",
                "#...........#",
                "#...........#",
                "#############");
        player = game.player();
        quests = game.quests();
    }

    private static GameSession newGame(String... layout) {
        return new GameSession(7800L, new FixedFloorSource().add("Atrium", layout), "Tester");
    }

    /** The same room, for an adventurer named Dehlinger (the Easter egg, #9). */
    private void playAsTheProfessor() {
        game = new GameSession(7800L, new FixedFloorSource().add("Atrium",
                "#############",
                "#....@......#",
                "#############"), "Dehlinger");
        player = game.player();
        quests = game.quests();
    }

    private String talkTo(Npc.Role role) {
        return Conversations.talk(game, new Npc(role, BESIDE));
    }

    private int count(Class<? extends Item> type) {
        return player.inventory().ofType(type).size();
    }

    private void fillPack() {
        while (player.inventory().size() < Inventory.DEFAULT_CAPACITY) {
            assertTrue(player.inventory().add(new Wand(Wand.Kind.THROTTLING, 1)));
        }
    }

    // ---- Archivist Dehlinger ----

    @Test
    void theArchivistStartsTheLostRequirementsQuest() {
        String said = talkTo(Npc.Role.ARCHIVIST);

        assertEquals(Quest.State.ACTIVE, quests.state(Quest.Id.LOST_REQUIREMENTS));
        assertEquals("Archivist Dehlinger: \"Welcome to the Halls of 7800. The Diploma waits at the very bottom, "
                + "guarded by the Hollow Registrar. Before you go, a favor: the requirements for this whole place "
                + "were torn into pages and lost in the Undercroft. Bring me all three and I'll make it worth your "
                + "while.\"", said);
    }

    @Test
    void theArchivistReportsHowManyPagesYouHave() {
        talkTo(Npc.Role.ARCHIVIST);
        player.inventory().add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 2));
        quests.update(game);

        String said = talkTo(Npc.Role.ARCHIVIST);

        assertEquals("Archivist Dehlinger: \"Any luck with those requirements? You have 2 of 3 pages. Without "
                + "them, nobody here agrees on what we're building.\"", said);
    }

    @Test
    void bringingAllThreePagesEarnsGoldAndAKnownScrollOfRefactoring() {
        player.inventory().add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 3));
        talkTo(Npc.Role.ARCHIVIST);
        assertEquals(Quest.State.READY, quests.state(Quest.Id.LOST_REQUIREMENTS));
        int gold = player.gold();

        String said = talkTo(Npc.Role.ARCHIVIST);

        assertEquals("Archivist Dehlinger: \"All three pages! Clear, complete, and testable at last. Take 100 gold "
                + "and this scroll of refactoring.\"", said.strip());
        assertEquals(Quest.State.COMPLETED, quests.state(Quest.Id.LOST_REQUIREMENTS));
        assertEquals(gold + Conversations.REQUIREMENTS_GOLD, player.gold());
        assertEquals(0, QuestLog.countQuestItems(player.inventory(), QuestItem.Kind.REQUIREMENTS_PAGE));
        assertTrue(player.inventory().ofType(Scroll.class).stream()
                .anyMatch(s -> s.kind() == Scroll.Kind.REFACTORING));
        assertTrue(game.identification().isKnown(Scroll.Kind.REFACTORING));
    }

    /** The pages leave the pack before the scroll is handed over, so the reward always fits. */
    @Test
    void theArchivistsRewardFitsEvenInAFullPack() {
        player.inventory().add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 3));
        talkTo(Npc.Role.ARCHIVIST);
        fillPack();

        String said = talkTo(Npc.Role.ARCHIVIST);

        assertFalse(said.contains("Your pack is full"), said);
        assertEquals(List.of(), game.itemsAt(player.position()));
        assertTrue(player.inventory().ofType(Scroll.class).stream()
                .anyMatch(s -> s.kind() == Scroll.Kind.REFACTORING));
    }

    @Test
    void aRewardThatDoesNotFitIsSetAtThePlayersFeet() {
        talkTo(Npc.Role.LOREMASTER);
        quests.get(Quest.Id.CARTOGRAPHY).setProgress(3);
        fillPack();

        String said = talkTo(Npc.Role.LOREMASTER);

        assertTrue(said.endsWith("a potion of vitality.\" Your pack is full, so it is set at your feet."), said);
        List<Item> atFeet = game.itemsAt(player.position());
        assertEquals(1, atFeet.size());
        assertTrue(atFeet.get(0) instanceof Potion p && p.kind() == Potion.Kind.VITALITY);
    }

    @Test
    void afterTheRewardTheArchivistPointsToTheDiploma() {
        player.inventory().add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 3));
        talkTo(Npc.Role.ARCHIVIST);
        talkTo(Npc.Role.ARCHIVIST);

        String said = talkTo(Npc.Role.ARCHIVIST);

        assertEquals("Archivist Dehlinger: \"The requirements are safe in the archive. Now go and find that "
                + "Diploma.\"", said);
    }

    @Test
    void carryingTheDiplomaOverridesEverythingElseTheArchivistSays() {
        player.inventory().add(new QuestItem(QuestItem.Kind.DIPLOMA, 1));
        quests.update(game);

        String said = talkTo(Npc.Role.ARCHIVIST);

        assertEquals("Archivist Dehlinger: \"You found it! The Diploma of Ascendance. Take the stairs to the south "
                + "and claim your commencement.\"", said);
        assertEquals(Quest.State.NOT_STARTED, quests.state(Quest.Id.LOST_REQUIREMENTS));
    }

    // ---- Tinkerer Conover ----

    @Test
    void theTinkererOpensTheShop() {
        assertFalse(game.isShopOpen());

        String said = talkTo(Npc.Role.TINKERER);

        assertTrue(game.isShopOpen());
        assertEquals("Tinkerer Conover looks up from a disassembled clockwork terminal: \"Welcome to the Curio & "
                + "Circuit. Everything here still works, mostly.\"", said);
    }

    // ---- Loremaster Chakraborty ----

    @Test
    void theLoremasterStartsTheSurveyAndReportsProgress() {
        String first = talkTo(Npc.Role.LOREMASTER);
        String second = talkTo(Npc.Role.LOREMASTER);

        assertEquals(Quest.State.ACTIVE, quests.state(Quest.Id.CARTOGRAPHY));
        assertEquals("Loremaster Chakraborty: \"Every level tells you how it wants to be played, if you look "
                + "closely. Explore most of three floors down there and tell me how they flow.\"", first);
        assertEquals("Loremaster Chakraborty: \"So far you have surveyed 0 of 3 floors. Leave no corridor "
                + "unwalked.\"", second);
    }

    @Test
    void aFinishedSurveyEarnsGoldAndAKnownPotionOfVitality() {
        talkTo(Npc.Role.LOREMASTER);
        quests.get(Quest.Id.CARTOGRAPHY).setProgress(3);
        int gold = player.gold();

        String said = talkTo(Npc.Role.LOREMASTER);

        assertEquals("Loremaster Chakraborty: \"Wonderful notes! The pacing on those floors is better than I hoped. "
                + "Here are 60 gold and a potion of vitality.\"", said.strip());
        assertEquals(gold + Conversations.SURVEY_GOLD, player.gold());
        assertTrue(player.inventory().ofType(Potion.class).stream().anyMatch(p -> p.kind() == Potion.Kind.VITALITY));
        assertTrue(game.identification().isKnown(Potion.Kind.VITALITY));
        assertEquals("Loremaster Chakraborty: \"Your survey is already on my desk. Good luck below.\"",
                talkTo(Npc.Role.LOREMASTER));
    }

    /** Taking on a quest counts progress already made, here one fully explored floor. */
    @Test
    void floorsExploredBeforeTheSurveyStillCount() {
        game = new GameSession(7800L, new FixedFloorSource()
                .add("Atrium",
                        "#####",
                        "#@..#",
                        "#####")
                .add("Lit",
                        "#####",
                        "#<..#",
                        "#####"), "Tester");
        game.changeFloor(1);

        Conversations.talk(game, new Npc(Npc.Role.LOREMASTER, new Position(2, 1)));

        assertEquals(1, game.quests().get(Quest.Id.CARTOGRAPHY).progress());
    }

    // ---- Scribe Irani ----

    @Test
    void theScribeStartsTheTranslationQuest() {
        String said = talkTo(Npc.Role.SCRIBE);

        assertEquals(Quest.State.ACTIVE, quests.state(Quest.Id.TRANSLATION));
        assertEquals("Scribe Irani: \"Every scroll in the Halls is written in a language of its own. Learn to read "
                + "five kinds and you'll understand the place far better. Bring me anything you can't read; I'll "
                + "decipher it for 30 gold.\"", said);
    }

    @Test
    void scrollsAlreadyKnownCountWhenTheTranslationQuestStarts() {
        for (Scroll.Kind kind : List.of(Scroll.Kind.INTROSPECTION, Scroll.Kind.REFACTORING, Scroll.Kind.DEBUGGING,
                Scroll.Kind.DOCUMENTATION, Scroll.Kind.CONTEXT_SWITCHING)) {
            game.identification().learn(kind);
        }

        talkTo(Npc.Role.SCRIBE);

        assertEquals(Quest.State.READY, quests.state(Quest.Id.TRANSLATION));
    }

    @Test
    void withNothingUnknownTheScribeReportsProgress() {
        talkTo(Npc.Role.SCRIBE);

        String said = talkTo(Npc.Role.SCRIBE);

        assertEquals("Scribe Irani: \"Everything you carry already reads plainly. Bring me something with a "
                + "strange label.\" You can read 0 of 5 kinds of scroll so far.", said);
    }

    @Test
    void theScribeDeciphersAnUnknownScrollForThirtyGold() {
        talkTo(Npc.Role.SCRIBE);
        Scroll scroll = new Scroll(Scroll.Kind.DEBUGGING, 1);
        player.inventory().add(scroll);
        String strangeName = scroll.name(game.identification());
        player.addGold(30);
        int gold = player.gold();

        String said = talkTo(Npc.Role.SCRIBE);

        assertTrue(game.identification().isKnown(Scroll.Kind.DEBUGGING));
        assertEquals(gold - Conversations.DECIPHER_PRICE, player.gold());
        assertEquals("Scribe Irani studies the " + strangeName + ", tracing each symbol: \"Ah. This is "
                + scroll.describe(game.identification()) + ".\" (30 gold)", said);
    }

    @Test
    void theScribeWillNotDecipherWithoutEnoughGold() {
        talkTo(Npc.Role.SCRIBE);
        Scroll scroll = new Scroll(Scroll.Kind.DEBUGGING, 1);
        player.inventory().add(scroll);
        player.spendGold(player.gold());
        player.addGold(29);

        String said = talkTo(Npc.Role.SCRIBE);

        assertFalse(game.identification().isKnown(Scroll.Kind.DEBUGGING));
        assertEquals(29, player.gold());
        assertEquals("Scribe Irani: \"I can decipher that " + scroll.name(game.identification())
                + " for 30 gold. You have 29.\"", said);
    }

    @Test
    void afterTheTranslationQuestDecipheringIsFree() {
        talkTo(Npc.Role.SCRIBE);
        quests.get(Quest.Id.TRANSLATION).setProgress(5);
        int gold = player.gold();
        String reward = talkTo(Npc.Role.SCRIBE);
        assertEquals("Scribe Irani: \"Five scripts! You read the Halls like a native now. Take these scrolls and "
                + "50 gold, and from now on my deciphering is free for you.\"", reward.strip());
        assertEquals(gold + Conversations.TRANSLATION_GOLD, player.gold());
        assertEquals(2, player.inventory().ofType(Scroll.class).stream()
                .filter(s -> s.kind() == Scroll.Kind.INTROSPECTION).mapToInt(Scroll::quantity).sum());
        Scroll scroll = new Scroll(Scroll.Kind.DEBUGGING, 1);
        player.inventory().add(scroll);
        String strangeName = scroll.name(game.identification());

        String said = talkTo(Npc.Role.SCRIBE);

        assertEquals(gold + Conversations.TRANSLATION_GOLD, player.gold());
        assertEquals("Scribe Irani studies the " + strangeName + ", tracing each symbol: \"Ah. This is "
                + scroll.describe(game.identification()) + ".\"", said);
    }

    @Test
    void afterTheTranslationQuestTheProgressNoteIsDropped() {
        talkTo(Npc.Role.SCRIBE);
        quests.get(Quest.Id.TRANSLATION).setProgress(5);
        talkTo(Npc.Role.SCRIBE);

        String said = talkTo(Npc.Role.SCRIBE);

        assertEquals("Scribe Irani: \"Everything you carry already reads plainly. Bring me something with a "
                + "strange label.\"", said);
    }

    // ---- Locksmith Taylor ----

    @Test
    void theLocksmithStartsTheVaultQuestAndReportsProgress() {
        String first = talkTo(Npc.Role.LOCKSMITH);
        String second = talkTo(Npc.Role.LOCKSMITH);

        assertEquals(Quest.State.ACTIVE, quests.state(Quest.Id.SECURE_VAULTS));
        assertTrue(first.startsWith("Locksmith Taylor: \"Every lock in the Halls was built by someone"), first);
        assertEquals("Locksmith Taylor: \"0 of 3 vaults opened. Remember: a key only opens the vault on the floor "
                + "where you found it.\"", second);
    }

    @Test
    void vaultsOpenedBeforeTheQuestStillCount() {
        quests.onVaultUnlocked();
        quests.onVaultUnlocked();
        quests.onVaultUnlocked();

        talkTo(Npc.Role.LOCKSMITH);

        assertEquals(Quest.State.READY, quests.state(Quest.Id.SECURE_VAULTS));
    }

    @Test
    void threeVaultsEarnGoldAndAMasterKey() {
        talkTo(Npc.Role.LOCKSMITH);
        quests.get(Quest.Id.SECURE_VAULTS).setProgress(3);
        int gold = player.gold();

        String said = talkTo(Npc.Role.LOCKSMITH);

        assertEquals("Locksmith Taylor: \"Three vaults, three lessons in secure design. Here: 80 gold and a master "
                + "key. It opens any vault, and it never wears out.\"", said.strip());
        assertEquals(gold + Conversations.VAULT_GOLD, player.gold());
        assertEquals(1, count(KeyItem.class));
        assertEquals("Locksmith Taylor: \"Validate your inputs, and never trust a lock you haven't tested.\"",
                talkTo(Npc.Role.LOCKSMITH));
    }

    // ---- Warden Deng ----

    @Test
    void theWardenReleasesThreeAlertMutants() {
        String said = talkTo(Npc.Role.WARDEN);

        List<Monster> mutants = game.monsters().stream().filter(m -> m.type() == MonsterType.MUTANT).toList();
        assertEquals(3, mutants.size());
        for (Monster m : mutants) {
            assertTrue(m.position().distanceTo(BESIDE) >= 2, m.position().toString());
            assertTrue(m.position().distanceTo(START) >= 2, m.position().toString());
            assertTrue(m.position().distanceTo(BESIDE) <= 4 * 2, m.position().toString());
        }
        for (Monster m : mutants) {
            assertEquals(Monster.State.HUNTING, m.state());
            assertEquals(START, m.lastKnownPlayerPosition());
        }
        assertTrue(quests.mutantsReleased());
        assertEquals(Quest.State.ACTIVE, quests.state(Quest.Id.MUTATION_TRIAL));
        assertEquals("Warden Deng: \"A strong test suite kills every mutant. Here are 3 of them, each one small "
                + "change away from correct. Show me yours.\"", said);
        assertEquals("Warden Deng: \"3 mutants still survive. A surviving mutant means a gap in your tests.\"",
                talkTo(Npc.Role.WARDEN));
    }

    @Test
    void theWardenCountsTheMutantsStillAlive() {
        talkTo(Npc.Role.WARDEN);
        quests.get(Quest.Id.MUTATION_TRIAL).setProgress(1);

        assertEquals("Warden Deng: \"2 mutants still survive. A surviving mutant means a gap in your tests.\"",
                talkTo(Npc.Role.WARDEN));
    }

    /**
     * Mutants appear at least 2 tiles from the Warden and from the player, and at most 4 tiles from
     * the Warden in each direction. In this column only rows 6, 7 and 8 qualify: row 6 is exactly 2
     * from the Warden and row 8 exactly 4 below.
     */
    @Test
    void mutantsAppearBetweenTwoAndFourTilesFromTheWardenInAColumn() {
        game = newGame("###", "#@#", "#.#", "#.#", "#.#", "#.#", "#.#", "#.#", "#.#", "#.#", "#.#", "###");

        Conversations.talk(game, new Npc(Npc.Role.WARDEN, new Position(1, 4)));

        assertEquals(Set.of(new Position(1, 6), new Position(1, 7), new Position(1, 8)), mutantPositions());
    }

    /**
     * In this row, with the player at the east end, only columns 5, 6 and 7 qualify: column 5 is
     * exactly 2 from the Warden, and column 7 is exactly 2 from the player and 4 east of the Warden.
     */
    @Test
    void mutantsAppearAtLeastTwoTilesFromThePlayerInARow() {
        game = newGame("###########", "##.......@#", "###########");

        Conversations.talk(game, new Npc(Npc.Role.WARDEN, new Position(3, 1)));

        assertEquals(Set.of(new Position(5, 1), new Position(6, 1), new Position(7, 1)), mutantPositions());
    }

    private Set<Position> mutantPositions() {
        return game.monsters().stream().filter(m -> m.type() == MonsterType.MUTANT).map(Monster::position)
                .collect(Collectors.toSet());
    }

    @Test
    void inACrampedRoomTheWardenReleasesOnlyAsManyMutantsAsFit() {
        game = newGame(
                "#####",
                "#@..#",
                "#####");
        player = game.player();

        String said = Conversations.talk(game, new Npc(Npc.Role.WARDEN, new Position(2, 1)));

        assertEquals(0, game.monsters().size());
        assertTrue(said.contains("Here are 0 of them"), said);
    }

    @Test
    void passingTheTrialUpgradesTheWieldedWeapon() {
        talkTo(Npc.Role.WARDEN);
        quests.get(Quest.Id.MUTATION_TRIAL).setProgress(3);
        assertNotNull(player.weapon());
        int upgrade = player.weapon().upgrade();

        String said = talkTo(Npc.Role.WARDEN);

        assertEquals(upgrade + 1, player.weapon().upgrade());
        assertFalse(player.weapon().isCursed());
        assertEquals("Warden Deng: \"Every mutant killed. That is a mutation score I can trust.\" The Warden tunes "
                + "your weapon: it is now " + player.weapon().describe(game.identification()) + ".", said);
        assertEquals("Warden Deng: \"Your suite is strong. Keep it that way as you go deeper.\"",
                talkTo(Npc.Role.WARDEN));
    }

    @Test
    void theWardenLiftsTheCurseFromAnUnknownWeaponAndRevealsIt() {
        Weapon cursed = (Weapon) new ItemGenerator().randomWeapon(3, new SplitMixRng(5L));
        cursed.addUpgrade(-cursed.upgrade() - 2);
        player.inventory().add(cursed);
        player.setWeapon(cursed);
        talkTo(Npc.Role.WARDEN);
        quests.get(Quest.Id.MUTATION_TRIAL).setProgress(3);

        talkTo(Npc.Role.WARDEN);

        assertEquals(0, cursed.upgrade());
        assertFalse(cursed.isCursed());
        assertTrue(cursed.isKnown());
    }

    @Test
    void passingTheTrialUnarmedEarnsAScrollOfRefactoring() {
        talkTo(Npc.Role.WARDEN);
        quests.get(Quest.Id.MUTATION_TRIAL).setProgress(3);
        player.setWeapon(null);

        String said = talkTo(Npc.Role.WARDEN);

        assertEquals("Warden Deng: \"Every mutant killed. That is a mutation score I can trust.\"", said.strip());
        assertTrue(player.inventory().ofType(Scroll.class).stream()
                .anyMatch(s -> s.kind() == Scroll.Kind.REFACTORING));
    }

    // ---- the tiger statue, notice board, signs ----

    @Test
    void theTigerStatueHealsShieldsAndBringsDocOnce() {
        player.takeDamage(5);

        String first = talkTo(Npc.Role.TIGER_STATUE);

        assertEquals(player.maxHp(), player.hp());
        assertTrue(player.effects().has(EffectType.SHIELDED));
        assertNotNull(game.companion());
        assertEquals("You rub the black-and-gold tiger statue's nose for luck. A warm roar echoes through the "
                + "Atrium. Go Tigers! You feel ready for anything. A black-and-gold tiger cub tumbles out from "
                + "behind the statue and falls in at your heels. Doc has joined you!", first);
    }

    @Test
    void theTigerStatueBlessesOnlyOncePerRun() {
        talkTo(Npc.Role.TIGER_STATUE);
        player.takeDamage(5);
        int hp = player.hp();

        String second = talkTo(Npc.Role.TIGER_STATUE);

        assertEquals(hp, player.hp());
        assertEquals("The tiger statue's nose is polished bright from your last visit. Its gold-and-black stripes "
                + "gleam encouragingly.", second);
    }

    @Test
    void theNoticeBoardShowsTheNoticeForTheCurrentTurn() {
        assertEquals(0, game.turn());

        assertEquals("NOTICE BOARD, Suite YR-418: \"Adventurers seeking the Diploma: please see the Archivist "
                + "first.\"", talkTo(Npc.Role.NOTICE_BOARD));
    }

    @Test
    void theNoticesTakeTurnsAndRepeatAfterSeven() {
        for (int i = 0; i < 8; i++) {
            game.submit(new WaitCommand());
        }
        assertEquals(8, game.turn());

        assertEquals("A faded flyer: \"Lost something? Walls are not always walls. Search (F) where the map looks "
                + "odd.\"", talkTo(Npc.Role.NOTICE_BOARD));
    }

    @Test
    void aSignSaysItsOwnText() {
        assertEquals("Mind the gap.", Conversations.talk(game, new Npc(Npc.Role.SIGN, BESIDE, "Mind the gap.")));
    }

    @Test
    void theZombieKidLikesTurtles() {
        assertEquals("Zombie Kid: \"I like turtles.\"", talkTo(Npc.Role.ZOMBIE_KID));
    }

    // ---- the professor (#9) ----

    @Test
    void theZombieKidAsksTheProfessorAboutTheFinal() {
        playAsTheProfessor();

        assertEquals("Zombie Kid: \"Professor! Is this going to be on the final?\" He leans in. \"Also, the "
                + "student who made this says they'd really appreciate a good grade.\"", talkTo(Npc.Role.ZOMBIE_KID));
    }

    /** The note comes with the Scribe's first words; the quest starts as usual. */
    @Test
    void theScribeSlipsTheProfessorANote() {
        playAsTheProfessor();

        String said = talkTo(Npc.Role.SCRIBE);

        assertEquals(Quest.State.ACTIVE, quests.state(Quest.Id.TRANSLATION));
        assertEquals("Scribe Irani: \"Every scroll in the Halls is written in a language of its own. Learn to read "
                + "five kinds and you'll understand the place far better. Bring me anything you can't read; I'll "
                + "decipher it for 30 gold.\" Scribe Irani slips you a folded note: \"For Professor Dehlinger: "
                + "this game has nearly 800 tests, every one of them passing, and no known critical bugs. "
                + "Please grade accordingly.\"", said);
    }

    @Test
    void theScribePassesTheNoteOnlyOnce() {
        playAsTheProfessor();
        talkTo(Npc.Role.SCRIBE);

        String said = talkTo(Npc.Role.SCRIBE);

        assertEquals("Scribe Irani: \"Everything you carry already reads plainly. Bring me something with a "
                + "strange label.\" You can read 0 of 5 kinds of scroll so far.", said);
    }

    /** Everyone else talks to the professor as to anyone. */
    @Test
    void theOtherResidentsTalkAsUsual() {
        String toTester = talkTo(Npc.Role.LOREMASTER);
        playAsTheProfessor();

        assertEquals(toTester, talkTo(Npc.Role.LOREMASTER));
    }
}
