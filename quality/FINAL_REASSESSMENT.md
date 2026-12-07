# Final Reassessment

**Scope:** `main` at commit `8836367` (after every planned Issue, #1–#19), compared with the
unmodified starter project (commit `8b82ef6`)
**Date:** 2026-12-06
**Status:** Phase 8 of the [quality plan](../QUALITY_PLAN.md). The baseline is in
[`baseline/`](baseline/), and the raw reports for this run are in [`final/raw/`](final/raw/).

---

## Summary

| Measure | Baseline | Final | Change |
|---|---|---|---|
| Tests (all passing) | 14 | **879** | +865 |
| Line coverage, all code | 30.5% | **68.2%** | +37.7 pts |
| Branch coverage, all code | 20.6% | **67.9%** | +47.3 pts |
| Line coverage, excluding UI | 40.3% | **89.6%** | +49.3 pts |
| Branch coverage, excluding UI | 25.4% | **83.6%** | +58.2 pts |
| Mutation score, all code | 8.5% | **47.3%** | +38.8 pts |
| Mutation score, excluding UI | 13.7% | **75.5%** | +61.8 pts |
| Test strength (killed / covered mutants) | 39.6% | **87.0%** | +47.4 pts |
| SpotBugs findings | 48 | **19** accepted, **0** reported | −29 fixed |
| Methods with complexity > 10 | 36 | **30** (20 outside UI) | −6 |
| Methods with complexity ≥ 20 outside UI | 3 | **0** | −3 |
| Highest method complexity outside UI | 22 | **17** | −5 |
| `GameSession` total complexity (WMC) | 153 | **105** | −31% |
| Duplicated blocks (CPD, 50+ tokens) | 7 | **4** | −3 |
| Confirmed defects fixed | – | **8** | 5 beta reports, 3 found while testing |

The main risk at the baseline was complex code with almost no tests. That risk is largely gone.
Every class named in a bug report or the baseline's high-risk list now has at least 83% line
coverage, and the tests kill every mutant in 11 of those 17 classes. What remains is mostly UI code, which was excluded
on purpose ([#19](UI_COVERAGE_DECISION.md)), and a few weaker classes listed under
[Remaining risks](#remaining-risks).

---

## Method

The same tools and settings were rerun on `main`:

| Tool | Command | Notes |
|---|---|---|
| JUnit + JaCoCo 0.8.12 | `./mvnw clean test` | |
| PIT 1.30.1 | `./mvnw org.pitest:pitest-maven:mutationCoverage -Dthreads=4 -DoutputFormats=HTML,XML,CSV` | Same command as the baseline. PIT now runs the light determinism suite (2 seeds, 300 actions), set in `pom.xml` because the full suite is too slow to rerun for every mutant. The suite did not exist at the baseline. |
| SpotBugs 4.10.4.1 plugin | `./mvnw spotbugs:spotbugs` | Run twice: with the exclude filter from #18 (what CI sees), and with an empty filter (comparable with the baseline, which had none). |
| PMD 7.17 + CPD | `./mvnw compile pmd:pmd pmd:cpd` | The default rules plus `quality/pmd-metrics-ruleset.xml`, as at the baseline. CPD minimum 50 tokens. |

All 879 tests passed, and the JaCoCo gate passed. The PIT, coverage and SpotBugs figures match
the CI runs of the last merged PRs.

**One correction to the baseline figure:** the baseline document gives total WMC as 2,687 over 125
classes. Recomputing both reports with the same script (summing PMD's class-level cyclomatic
complexity) gives 2,743 for the baseline and 2,802 now. The comparison below uses the
recomputed pair.

---

## 1. Size and tests

| Metric | Baseline | Final |
|---|---|---|
| Production files / lines | 125 / 16,081 | 134 / 16,630 |
| Methods (PMD) | 1,117 | 1,179 |
| Test classes / test lines | 12 / 377 | 46 (+5 helpers) / 9,831 |
| Tests | 14 | 879 |
| Test-to-production line ratio | ~2% | ~59% |

Production code grew by 549 lines (3%). Most of the growth came from the feature (#8, Throwable
Potions), the Easter egg (#9), and the classes extracted from `GameSession` (#13) and
`Targeting`/`ItemCommand` (#15). `GameSession` itself shrank from 841 to 684 lines.

| Package | Classes | Test classes (baseline → final) |
|---|---|---|
| engine | 38 | 3 → **16** |
| gen | 14 | 1 → **11** |
| persist | 5 | 2 → **6** |
| world | 13 | 3 → **4** |
| quest | 4 | 0 → **3** |
| entity | 12 | 0 → **2** |
| combat | 5 | 1 → **2** |
| item | 16 | 1 → 1 |
| effect | 3 | 1 → 1 |
| progression | 5 | 0 → 0 |
| util | 5 | 0 → 0 (test helpers only) |
| ui, ui.audio, app | 14 | 0 → 0 (excluded, #19) |

Test classes are named after the class or behavior they test, so some packages are tested from
others (for example, `entity` is tested by `MonsterAiTest`, `CompanionTest` and the engine tests).
Coverage by package, below, is the better measure.

## 2. Coverage (JaCoCo)

| Counter | Baseline all | Final all | Baseline excl. UI | Final excl. UI |
|---|---|---|---|---|
| Line | 30.5% | **68.2%** | 40.3% | **89.6%** |
| Branch | 20.6% | **67.9%** | 25.4% | **83.6%** |
| Instruction | 30.5% | **63.4%** | 43.7% | **90.5%** |
| Method | 36.6% | **78.8%** | 41.8% | **89.1%** |

Classes with 0% line coverage went from 40 of 120 to 15 of 129. Of the 15, 13 are UI classes. The
other two are `engine.Examiner` (the examine-mode descriptions) and `progression.ScoreCalculator`
(used by the UI and `ReplayTool`).

The coverage gate in `pom.xml` was added in Task 2 at 30% line / 20% branch, just under the
baseline, and raised to 60% / 55% in #7. It applies to all code and still counts UI code, on
purpose (#19).

### By package (line % / branch %)

| Package | Baseline | Final |
|---|---|---|
| effect | 62.1 / 38.6 | **99.2 / 98.2** |
| combat | 31.3 / 14.2 | **98.1 / 96.1** |
| quest | 17.8 / 7.5 | **97.6 / 92.0** |
| gen | 51.2 / 40.6 | **95.4 / 95.4** |
| world | 72.3 / 54.3 | **93.8 / 87.5** |
| entity | 32.1 / 8.3 | **90.1 / 82.0** |
| item | 38.0 / 21.6 | **88.0 / 79.5** |
| engine | 30.6 / 16.9 | **86.7 / 78.6** |
| util | 80.5 / 63.9 | **85.7 / 75.0** |
| progression | 50.0 / 18.6 | **75.0 / 50.0** |
| persist | 19.9 / 14.1 | **73.3 / 59.8** |
| ui, ui.audio, app | 0 / 0 | 0 / 0 |

### High-risk classes from the baseline

| Class | Line % | Branch % | Mutation score | Related to |
|---|---|---|---|---|
| entity/MonsterAi | 0 → **99.4** | 0 → **94.8** | 0% → **92.1%** | #10, #14, #31 |
| quest/Conversations | 0 → **100** | 0 → **96.2** | 0% → **100%** | #7, #9 |
| quest/Shop | 0 → **100** | 0 → **100** | 0% → **100%** | #3 |
| combat/Combat | 0 → **100** | 0 → **97.0** | 0% → **100%** | #5, #14, #32 |
| persist/SaveStore | 0 → **93.8** | 0 → **100** | 0% → **100%** | #2, #7 |
| engine/StairsCommand | 0 → **100** | 0 → **100** | 0% → **100%** | #4, #7 |
| engine/ThrowCommand | 0 → **100** | 0 → **100** | 0% → **100%** | #8, #15 |
| engine/UseItemCommand | 12.0 → **100** | 6.0 → **100** | 5.7% → **100%** | #5, #7 |
| engine/Traps | 18.3 → **98.7** | 9.5 → **97.8** | 2.2% → **100%** | #4, #14 |
| engine/GameSession | 39.9 → **94.6** | 19.8 → **82.5** | 14.3% → **73.6%** | #13 |
| engine/CommandCodec | 37.9 → **97.4** | 25.0 → **94.7** | 57.1% → **100%** | #2, #17 |
| entity/Player | 40.0 → **83.4** | 21.9 → **67.7** | 4.5% → **35.8%** | |
| engine/MoveCommand | 44.2 → **100** | 22.4 → **98.3** | 25.4% → **100%** | #14 |
| effect/EffectManager | 50.0 → **100** | 39.2 → **100** | 30.2% → **100%** | #5, #8 |
| world/Floor | 59.1 → **90.9** | 41.7 → **82.4** | 28.7% → **84.3%** | |
| item/Inventory | 73.1 → **84.6** | 50.0 → **66.7** | 44.2% → **65.4%** | #3 |
| persist/RunRecord | 90.6 → **93.8** | 64.3 → **71.4** | 92.9% → 92.9% | #2 |

## 3. Mutation testing (PIT)

| Measure | Baseline | Final |
|---|---|---|
| Mutants | 5,199 | 5,290 |
| Killed (incl. timed out) | 442 | **2,504** |
| Survived | 673 | **375** |
| No coverage | 4,084 (79%) | **2,411 (46%)** |
| Mutation score, all code | 8.5% | **47.3%** |
| Mutation score, excluding UI | 13.7% (442 / 3,225) | **75.5% (2,504 / 3,316)** |
| Test strength | 39.6% | **87.0%** |

Of the 2,411 mutants with no coverage, 1,974 are in UI code. At the baseline the tests ran
little code and detected about 40% of the changes in it. Now they run most of the game logic and
detect 87% of the changes in what they run. The determinism suite (#1) raised coverage but
only compares a game with itself, so test strength first fell to 35.2%. The exact-value tests from
Phases 2 and 4 (#7, #10, #11, #35) then raised it to 87% (see
[`COVERAGE_HISTORY.md`](COVERAGE_HISTORY.md)).

| Package | Mutants | Score: baseline → final | Strength: baseline → final |
|---|---|---|---|
| engine | 857 | 11.5% → **77.0%** | 44.2% → **88.1%** |
| entity | 554 | 5.8% → **57.6%** | 33.3% → **71.8%** |
| world | 471 | 35.2% → **83.7%** | 51.4% → **90.4%** |
| gen | 452 | 5.1% → **93.4%** | 10.6% → **97.2%** |
| item | 331 | 12.7% → **63.4%** | 62.7% → **79.8%** |
| quest | 185 | 0.6% → **91.9%** | 5.6% → **95.0%** |
| persist | 124 | 18.5% → **56.5%** | 88.5% → 86.4% |
| combat | 104 | 18.4% → **97.1%** | 54.5% → **99.0%** |
| progression | 88 | 1.1% → **25.0%** | 4.5% → **50.0%** |
| util | 80 | 30.0% → **86.2%** | 33.3% → **89.6%** |
| effect | 70 | 30.0% → **95.7%** | 56.8% → **95.7%** |
| ui, ui.audio, app | 1,974 | 0% → 0% | – |

## 4. Static analysis

### SpotBugs

| | Baseline | Final |
|---|---|---|
| Findings with no filter | 48 (all Medium) | **19** (all Medium) |
| Findings reported (with the #18 filter) | – | **0** |
| High priority | 0 | 0 |

Fixed: 3 `MS_PKGPROTECT` (#12), 1 `DCN_NULLPOINTER_EXCEPTION` (#17), 22 `CT_CONSTRUCTOR_THROW`
(20 classes made `final`, #18), 1 `EI_EXPOSE_REP` (`GameSession.companion`, gone since the
companion code moved out in #13), and the 2 false positives rewritten (#18). The 19 that are left are accepted, each with a written reason, in
[`spotbugs-exclude.xml`](spotbugs-exclude.xml): shared game state in `GameSession`, `Player` and
`Creature`, the abstract bases `Creature` and `Item`, and JavaFX screens. CI now fails on any
new finding.

### PMD complexity and design

| Metric | Baseline | Final |
|---|---|---|
| Total WMC (recomputed, see Method) | 2,743 (128 types) | 2,802 (136 types) |
| Total WMC excluding UI | 2,259 | 2,318 |
| Mean method complexity | 2.50 | **2.42** |
| Methods with complexity > 10 | 36 (26 outside UI) | **30 (20 outside UI)** |
| Methods with complexity ≥ 20 | 7 (3 outside UI) | **4 (0 outside UI)** |
| Most complex non-UI method | `MonsterAi.takeTurn` 22 | **`AchievementTracker.check` 17** |
| `GameSession` WMC / coupling | 153 / 40 | **105** / 40 |
| God classes | 6 | 7 |
| Classes with coupling > 20 | 3 | 3 |
| Classes with too many methods / data classes | 23 / 11 | 23 / 11 |
| General-rule findings | 26 | **25** |
| High-priority PMD findings | 0 | 0 |

- **Complexity:** #14 split the four most complex non-UI methods (`MonsterAi.takeTurn`,
  `MoveCommand.execute`, `Combat.attackWith`, `Traps.trigger`), and #17 took
  `CommandCodec.decode` from 20 to 7. Total WMC rose by 59 because the code base grew (8 more
  types); the mean per method fell.
- **`GameSession`** lost a third of its complexity to five extracted collaborators (#13). Its
  coupling stays at 40: it is the public API that commands and the UI use, and splitting that
  was judged riskier than useful (#13, closed with that reason).
- **God classes:** `Conversations` is new on the list. The Easter egg (#9) added three branches
  and more use of `Player`'s data, which took it from complexity 60 to 63 and over PMD's
  God-class threshold. It is
  fully tested (100% mutation score), so this is recorded rather than fixed.
- **General rules:** the redundant `final` on `Floor.fill` that #18 left behind was the one new
  finding; it was removed during this reassessment (`c80205a`). One `UselessParentheses` went
  away in #18. The 4 empty catch blocks (each with a comment) and the cosmetic findings remain.

### Duplication (CPD)

| | Baseline | Final |
|---|---|---|
| Duplicated blocks | 7 | **4** |
| Duplicated lines | 80 | **53** |

#15 removed the three engine duplicates (item selection, and aiming in `ThrowCommand` and
`WandZapper`). The 4 left are `Food`/`ThrownWeapon` (25 lines) and `Armor`/`Weapon` (18 lines),
which are similar item classes left alone in #15, and two small UI duplicates.

## 5. Defects

| Issue | Defect | Source | Priority | Status |
|---|---|---|---|---|
| #2 | Continue restores the wrong state after a stun | Beta report | P1 | Fixed |
| #3 | Gold spent but no item received with a full pack | Beta report | P1 | Fixed |
| #4 | A trapdoor skips a floor's guardian | Beta report | P2 | Fixed |
| #5 | A fully absorbed hit still poisons | Beta report | P2 | Fixed |
| #6 | The Archivist counts a stack of pages as one | Beta report | P2 | Fixed |
| #31 | A recovered fleeing monster ignores the player it sees | Found by `MonsterAiTest` (#10) | P3 | Fixed |
| #32 | Monster attacks on Doc make no hit or miss event | Found by `CombatTest` (#10) | P4 | Fixed |
| #17 | `CommandCodec` caught `NullPointerException` | Baseline (SpotBugs) | P4 | Fixed |
| #39 | A confused player can stumble onto a character's tile | Found by `MoveCommandTest` (#14) | P3 | **Open** at this measurement; fixed afterwards (see below) |

All five beta reports were reproduced by a failing test before they were fixed, and each test
stays in the suite. Three more defects were found by the new tests, and one by SpotBugs. Details,
root causes and regression tests are in [`ISSUE_LOG.md`](ISSUE_LOG.md).

Each change went through a PR with 4 CI jobs (tests and coverage gate, SpotBugs, PMD/CPD, PIT).
The determinism tests (`DeterminismTest`, 46 save-and-replay runs) passed on every merge.

---

## Remaining risks

| Risk | Evidence | Priority | Mitigation or next step |
|---|---|---|---|
| **UI code is untested** (`ui`, `ui.audio`, `app`) | 1,474 lines, 0% coverage, 1,974 mutants; `GameView.keyPressed` complexity 39 | P4 | Deliberate ([UI_COVERAGE_DECISION.md](UI_COVERAGE_DECISION.md), #19): thin UI, rules in the engine, manual smoke test. The pure helpers `InputMapper` and `Camera` were unit tested after this reassessment (#45). |
| ~~**Open defect #39**~~ | A confused player could end on a character's tile | P3 | **Fixed after this reassessment** (`fddb826`): test-first, PIT `MoveCommand` 67/67. |
| **`Player` is weakly tested** | 83.4% lines but a 35.8% mutation score: 45 mutants survive, 41 not covered | P3 | Exact-value tests for levelling, perks and equipment. |
| **Some logic classes have little or no coverage** | `Examiner` 0%, `ScoreCalculator` 0%, `CloseDoorCommand` 15%, `LifetimeStats` 48%, `BossAi` 53%, `CompanionAi` 22 survivors, `AchievementTracker` 19 survivors | P3–P4 | Tests in the same style as #10 and #35. The score and achievements affect only records, not the game state. |
| **`GameSession` coupling 40** | Still a God class | P3 | Accepted in #13: it is the stable API. Further extraction should keep its methods. |
| **`Conversations` is now a God class** | WMC 63 after #9 | P4 | Fully tested; split it if more dialogue is added. |
| **19 accepted SpotBugs findings** | Mutable shared state exposed by getters | P4 | Each has a reason in `spotbugs-exclude.xml`; CI fails on anything new. |
| **PIT uses the light determinism suite** | 2 seeds and 300 actions instead of the full 46 runs | P4 | The full suite runs in every `test` and `verify`; PIT can't afford it per mutant. |
| **CI depends on Maven Central** | Three jobs failed in #18 because downloads failed; reruns passed | P4 | Infrastructure, not code. The Maven cache in `actions/setup-java` reduces it. |

## Update after the reassessment

#39 was fixed after these measurements (test-first; 881 tests). The figures above are for
`8836367` and were not remeasured; [`COVERAGE_HISTORY.md`](COVERAGE_HISTORY.md) has the row for the
fix. No confirmed defect is open.

#45 then added unit tests for the UI helpers `InputMapper` and `Camera` (93 cases; both fully
covered, PIT 10 of 11 with one equivalent survivor). After both changes: 974 tests, line coverage
68.7%, branch coverage 68.7%, mutation score 47.6%, test strength 87.0%. No Issue is open.

## Conclusion

At the baseline, the tests covered 40% of the game logic and detected 40% of the changes made to
it, and the five reported bugs had no tests. Now the tests cover 90% of the game logic and detect
87% of the changes they reach. Every reported bug has a regression test, four more defects were
found (three fixed by this measurement, #39 just after), and CI blocks new SpotBugs findings, high-priority PMD findings and drops in
coverage below the gate. The largest risk left is the UI. It is small by design and recorded with
a mitigation, together with the weaker classes listed above.
