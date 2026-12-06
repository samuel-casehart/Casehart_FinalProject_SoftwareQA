package edu.towson.cosc442.halls7800.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Inventory;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Wand;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Counting quest items and the Archivist's "Lost Requirements" quest (Issue #6, bug 3 in
 * {@code BUGS.md}).
 *
 * <p>Requirements pages stack, so three pages found on different floors share one pack slot as
 * "3 torn requirements pages". The quest needs three.
 */
class QuestLogTest {

    private static final QuestItem.Kind PAGE = QuestItem.Kind.REQUIREMENTS_PAGE;

    private GameSession game;
    private Npc archivist;

    @BeforeEach
    void setUp() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Atrium",
                        "#####",
                        "#@..#",
                        "#####");
        game = new GameSession(1L, source, "Tester");
        archivist = new Npc(Npc.Role.ARCHIVIST, new Position(2, 1));
    }

    @Test
    void pagesFoundSeparatelyShareOneSlotAndCountAsThree() {
        Inventory pack = new Inventory();
        pack.add(new QuestItem(PAGE, 1));
        pack.add(new QuestItem(PAGE, 1));
        pack.add(new QuestItem(PAGE, 1));

        int count = QuestLog.countQuestItems(pack, PAGE);

        assertEquals(1, pack.size(), "the pages should stack");
        assertEquals(3, count);
    }

    @Test
    void itemsThatDoNotStackAreCountedOneEach() {
        Inventory pack = new Inventory();
        pack.add(new QuestItem(QuestItem.Kind.DIPLOMA, 1));
        pack.add(new QuestItem(QuestItem.Kind.DIPLOMA, 1));

        assertEquals(2, pack.size());
        assertEquals(2, QuestLog.countQuestItems(pack, QuestItem.Kind.DIPLOMA));
    }

    @Test
    void onlyTheRequestedKindIsCounted() {
        Inventory pack = new Inventory();
        pack.add(new QuestItem(PAGE, 2));
        pack.add(new QuestItem(QuestItem.Kind.DIPLOMA, 1));
        pack.add(new Wand(Wand.Kind.THROTTLING, 1));

        assertEquals(2, QuestLog.countQuestItems(pack, PAGE));
        assertEquals(1, QuestLog.countQuestItems(pack, QuestItem.Kind.DIPLOMA));
    }

    @Test
    void anEmptyPackHoldsNone() {
        assertEquals(0, QuestLog.countQuestItems(new Inventory(), PAGE));
    }

    @Test
    void twoPagesLeaveTheQuestActive() {
        Conversations.talk(game, archivist);
        collectPages(2);

        String reply = Conversations.talk(game, archivist);

        assertEquals(Quest.State.ACTIVE, game.quests().state(Quest.Id.LOST_REQUIREMENTS));
        assertEquals("Archivist Dehlinger: \"Any luck with those requirements? You have 2 of 3 pages. "
                + "Without them, nobody here agrees on what we're building.\"", reply);
    }

    /** The reporter's scenario: three stacked pages must complete the quest. */
    @Test
    void threeStackedPagesCompleteTheArchivistsQuest() {
        Conversations.talk(game, archivist);
        collectPages(3);
        assertEquals(3, game.quests().get(Quest.Id.LOST_REQUIREMENTS).progress());
        assertEquals(Quest.State.READY, game.quests().state(Quest.Id.LOST_REQUIREMENTS));
        int goldBefore = game.player().gold();

        Conversations.talk(game, archivist);

        assertEquals(Quest.State.COMPLETED, game.quests().state(Quest.Id.LOST_REQUIREMENTS));
        assertEquals(goldBefore + Conversations.REQUIREMENTS_GOLD, game.player().gold());
        assertEquals(0, QuestLog.countQuestItems(game.player().inventory(), PAGE), "the pages are handed over");
    }

    /** Picks up pages one at a time, as on separate floors, then lets the quest log catch up. */
    private void collectPages(int pages) {
        for (int i = 0; i < pages; i++) {
            game.player().inventory().add(new QuestItem(PAGE, 1));
        }
        game.quests().update(game);
    }
}
