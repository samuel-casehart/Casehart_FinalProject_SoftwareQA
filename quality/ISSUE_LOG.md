# Issue Log

A running record of every defect found in this project: what found it, why it happened, how it was
fixed, and which test keeps it fixed. The GitHub Issues hold the full discussion; this file is the
one-page summary for the final report.

**Update this file** whenever a defect is reproduced, diagnosed or fixed, in the same commit as the
test or fix. Coverage after each change is recorded in [`COVERAGE_HISTORY.md`](COVERAGE_HISTORY.md).

Status values: **Reported** (not yet reproduced), **Reproduced** (a test fails or is `@Disabled`
because of it), **Fixed** (fix merged and CI green), **Won't fix** (with the reason).

## Defects

| Issue | Problem | Source | Found / reproduced by | Root cause | Fix | Regression test | Status |
|---|---|---|---|---|---|---|---|
| #2 | Continue restores the wrong state after the player is stunned | Beta report (bug 4) | `DeterminismTest.savedGameReplaysToIdenticalStateAtEveryCheckpoint` (seed 61); `StunReplayTest` | `GameSession.submit` did not record the command while the player was STUNNED, so the save had one token fewer than actions taken | b1ba086: record the command before the stun check (no change to `Rng` calls) | `StunReplayTest.everyActionTakenWhileStunnedIsRecorded`, `StunReplayTest.replayAfterASnareStunReproducesTheGame`, `DeterminismTest.savedGameReplaysToIdenticalStateAtEveryCheckpoint` (seeds 61 and 442 are stunned) | Fixed |
| #3 | Gold is spent but no item received when buying with a full pack | Beta report (bug 2) | `ShopTest.buyingWithAFullPackKeepsTheGoldAndTheStock` (gold 500 → 470); also found: `ShopTest.refusedPurchaseDoesNotIdentifyTheItem` | `Shop.buy` took the gold, removed the stock and identified the item before `inventory().add` could fail | 81f7c31: add to the pack first, then charge, remove from stock and identify (no change to `Rng` calls) | `ShopTest.buyingWithAFullPackKeepsTheGoldAndTheStock`, `ShopTest.refusedPurchaseDoesNotIdentifyTheItem`, `ShopTest.buyingWithAFullPackSucceedsWhenTheItemJoinsAStack` | Fixed |
| #4 | A trapdoor lets the player skip a floor's guardian | Beta report (bug 5) | `TrapsTest.trapdoorIsSealedWhileAGuardianLives` (player fell to depth 1) | The TRAPDOOR case in `Traps.trigger` did not check `livingBoss()`, unlike `StairsCommand` | a2dcae8: a living guardian seals the trapdoor (3 damage, no fall; no change to `Rng` calls) | `TrapsTest.trapdoorIsSealedWhileAGuardianLives`, `TrapsTest.trapdoorOpensOnceTheGuardianIsDefeated` | Fixed |
| #5 | A shield that absorbs a hit still lets poison through | Beta report (bug 1) | `CombatResolverTest.fullyAbsorbedHitDoesNotPoison` (inflicted was POISONED) | `CombatResolver.resolve` checked `damage > 0` before the shield instead of the damage that got through | c3818cf: check the damage left after the shield. **Changes `Rng` calls**: a fully absorbed hit no longer makes the effect roll; no scripted run was affected | `CombatResolverTest.fullyAbsorbedHitDoesNotPoison`, `CombatResolverTest.partlyAbsorbedHitCanStillPoison` | Fixed |
| #6 | The Archivist counts a stack of pages as one | Beta report (bug 3) | `QuestLogTest.threeStackedPagesCompleteTheArchivistsQuest` (progress 1 of 3) | `QuestLog.countQuestItems` counted stacks, not the items in them, and requirements pages stack | 5c1c693: sum the stack quantities (no change to `Rng` calls) | `QuestLogTest.pagesFoundSeparatelyShareOneSlotAndCountAsThree`, `QuestLogTest.threeStackedPagesCompleteTheArchivistsQuest` | Fixed |
| #17 | `CommandCodec` catches `NullPointerException` | Baseline (SpotBugs) | SpotBugs `DCN_NULLPOINTER_EXCEPTION` at `CommandCodec.decode` | A missing token argument is detected by catching the resulting `NullPointerException` instead of checking for it | – | – | Reported |

## Test work

Issues that add tests rather than fix defects, and what they found.

| Issue | Tests added | Defects found | Commit |
|---|---|---|---|
| #1 | `DeterminismTest` (46 runs: 5 seeds × 3 difficulties), `StunReplayTest`, helpers `GameStateSnapshot`, `ScriptedPlayer` | #2 confirmed and root cause found | 6f27dd9 |
| #8 | Feature: Throwable Potions. `ThrowPotionTest` (35, one group per acceptance criterion), `PotionThrowReplayTest` (2), and 2 more dart characterization tests in `ThrowCommandTest` (10 in all) | None. Before the feature, `ThrowCommand` had no tests (PIT 0/21 killed); now 38/38 for `ThrowCommand` and `PotionThrow` | 209bcef, 01116b1 |
| #7 | Characterization tests for the classes behind the beta bugs: `SaveStoreTest` (23), `StairsCommandTest` (15), `ShopTest` (+11), `ConversationsTest` (35), `TrapsTest` (+24), `UseItemCommandTest` (+57), `CombatTest` (21), `EffectManagerTest` (+35); `ScriptedRng` records the bound of each roll. Every listed class now has at least 93.8% line and 96% branch coverage, and PIT kills or detects every mutant in each class (449 in all). Coverage gate raised to 60% line / 55% branch | None needing a fix. Haste applied while slowed is itself added, but `Outcome.CANCELED` is documented as "not itself added" and is never returned: left unpinned for a decision | 75c3281, e4925fa, d2f6185, 56dc635, 6ec35ec |
| #13 | Refactor, no behavior change. Characterization tests written before each extraction and checked against the code before it: `CompanionTest` (9), `ShoppingTest` (7), `NewRunTest` (6), `SteppingTest` (8); afterwards `MonsterDeathsTest` (10), because PIT showed the death handling was weakly tested before and after the move (8 -> 34 of 37 mutants killed). Five pieces moved out of `GameSession`: `MonsterDeaths`, `Party`, `ShopCounter`, `RunSetup`, `Footsteps`. A temporary golden master (8 seeds x 3 difficulties, 1500 actions, every event and message hashed) recorded before the first change matched after every step. PMD (`quality/pmd-metrics-ruleset.xml`): WMC 153 -> 104, highest method complexity 16 -> 9, NCSS 373 -> 249, ATFD (foreign data used) 17 -> 9, ExcessiveImports no longer flagged. Not improved: CouplingBetweenObjects unchanged at 40, because the public API still names those types; GodClass still flagged; TCC (cohesion) fell 14.7% -> 8.8%, because the moved methods were the ones sharing fields with each other | None | 737d005, 0163ea7, 8ebe6fd, 0eed4d7, 26306bb, 9b902b9 |
