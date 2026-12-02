# Baseline: Coverage, Mutation Testing and SpotBugs

**Scope:** unmodified starter project (commit `8b82ef6`)
**Date:** 2026-12-02
**Status:** Part 2 of the Task 1 baseline. Part 1 (size, complexity, duplication) is in
[static-quality-review.md](static-quality-review.md).

No source code or build configuration was changed. All three tools were run as already configured in
`pom.xml`, using the commands from the README.

| Tool | Version | Command | Runtime |
|---|---|---|---|
| JaCoCo | 0.8.12 | `./mvnw clean test` | Java 26 (worked) |
| PIT | 1.30.1 + junit5 plugin 1.2.2 | `./mvnw org.pitest:pitest-maven:mutationCoverage -Dthreads=4 -DoutputFormats=HTML,XML,CSV` | Java 26 (worked, ~40 s) |
| SpotBugs | maven plugin 4.10.4.1 | `./mvnw spotbugs:spotbugs` | Java 26 (worked, 0 analysis errors) |

Raw outputs are in [`raw/`](raw/): `jacoco.csv`, `pit-mutations.csv`, `spotbugs.xml`, and a text
summary of each. The full HTML reports are regenerated in `target/` by the commands above.

---

## 1. Test suite

14 tests in 12 test classes. **All 14 pass.**

## 2. Code coverage (JaCoCo)

### Overall

| Counter | All code | Excluding UI (`ui`, `ui.audio`, `app`) |
|---|---|---|
| **Line** | **30.5%** (1,846 / 6,056) | **40.3%** (1,846 / 4,583) |
| **Branch** | **20.6%** (665 / 3,228) | **25.4%** (665 / 2,615) |
| Instruction | 30.5% | 43.7% |
| Method | 36.6% (428 / 1,168) | 41.8% |
| Complexity | 21.4% | – |

**40 of 120 top-level classes have 0% line coverage.**

UI code (JavaFX screens and audio) is reported separately because it cannot reasonably be unit
tested. The non-UI figures are the fairer measure of the game logic.

### By package (sorted by line coverage)

| Package | Line % | Branch % | Classes reached |
|---|---|---|---|
| ui.audio | 0.0 | 0.0 | 0 / 4 |
| ui | 0.0 | 0.0 | 0 / 6 |
| app | 0.0 | 0.0 | 0 / 3 |
| **quest** | **17.8** | **7.5** | 2 / 4 |
| **persist** | **19.9** | **14.1** | 3 / 5 |
| engine | 30.6 | 16.9 | 20 / 27 |
| combat | 31.3 | 14.2 | 4 / 5 |
| entity | 32.1 | 8.3 | 6 / 11 |
| item | 38.0 | 21.6 | 11 / 16 |
| progression | 50.0 | 18.6 | 3 / 5 |
| gen | 51.2 | 40.6 | 13 / 14 |
| effect | 62.1 | 38.6 | 3 / 3 |
| world | 72.3 | 54.3 | 10 / 12 |
| util | 80.5 | 63.9 | 5 / 5 |

### High-risk classes

These are the complex classes from Part 1 and the classes involved in the reported bugs.

| Class | Line % | Branch % | Missed branches | Related to |
|---|---|---|---|---|
| entity/MonsterAi | **0.0** | **0.0** | 149 | Most complex non-UI method |
| quest/Conversations | **0.0** | **0.0** | 75 | Bugs 2, 3 |
| quest/Shop | **0.0** | **0.0** | 22 | Bug 2 |
| combat/Combat | **0.0** | **0.0** | 70 | Bug 1 |
| persist/SaveStore | **0.0** | **0.0** | 18 | Bug 4 |
| engine/StairsCommand | **0.0** | **0.0** | 18 | Bug 5 |
| engine/ThrowCommand | **0.0** | **0.0** | 20 | Feature A |
| engine/UseItemCommand | 12.0 | 6.0 | 94 | Bug 1 |
| engine/Traps | 18.3 | 9.5 | 38 | Bugs 4, 5 |
| engine/GameSession | 39.9 | 19.8 | 138 | God class |
| engine/CommandCodec | 37.9 | 25.0 | 18 | Bug 4 |
| entity/Player | 40.0 | 21.9 | 75 | |
| engine/MoveCommand | 44.2 | 22.4 | 45 | |
| effect/EffectManager | 50.0 | 39.2 | 31 | Bug 1, feature A |
| world/Floor | 59.1 | 41.7 | 63 | |
| item/Inventory | 73.1 | 50.0 | 21 | Bug 2 |
| persist/RunRecord | 90.6 | 64.3 | 5 | Bug 4 |

## 3. Mutation testing (PIT)

### Overall

| Measure | Value |
|---|---|
| Mutants generated | 5,199 |
| Killed (including 8 timed out) | 442 |
| Survived (code run by tests, but the change went undetected) | 673 |
| No coverage (code never run by tests) | 4,084 (79%) |
| **Mutation score** (killed / all) | **8.5%** |
| **Test strength** (killed / covered) | **~40%** |
| Mutation score excluding UI | 13.7% (442 / 3,225) |

PIT's own console summary rounds the mutation score to 9%.

**Interpretation:** most of the code is never run by any test (79% of mutants have no coverage).
Even where tests do run the code, they detect only about 40% of the planted changes, so the
assertions are weak as well as few.

### By package

| Package | Mutants | Killed | Survived | No cov. | Score % | Strength % |
|---|---|---|---|---|---|---|
| ui | 1,723 | 0 | 0 | 1,723 | 0.0 | – |
| engine | 797 | 92 | 116 | 589 | 11.5 | 44.2 |
| entity | 536 | 31 | 62 | 443 | 5.8 | 33.3 |
| world | 471 | 166 | 157 | 148 | 35.2 | 51.4 |
| gen | 449 | 23 | 193 | 233 | 5.1 | **10.6** |
| item | 331 | 42 | 25 | 264 | 12.7 | 62.7 |
| quest | 181 | 1 | 17 | 163 | 0.6 | 5.6 |
| ui.audio | 161 | 0 | 0 | 161 | 0.0 | – |
| persist | 124 | 23 | 3 | 98 | 18.5 | 88.5 |
| combat | 98 | 18 | 15 | 65 | 18.4 | 54.5 |
| app | 90 | 0 | 0 | 90 | 0.0 | – |
| progression | 88 | 1 | 21 | 66 | 1.1 | 4.5 |
| util | 80 | 24 | 48 | 8 | 30.0 | 33.3 |
| effect | 70 | 21 | 16 | 33 | 30.0 | 56.8 |

### Code that is run by tests but not really checked

High line coverage with a low mutation score means tests execute the code without checking its
results:

| Class | Line coverage | Mutants survived | Mutation score |
|---|---|---|---|
| **gen/RoomDecorator** | 71.1% | 84 | **0.8%** |
| **gen/FloorValidator** | 79.5% | 31 | **0.0%** |
| **gen/CorridorCarver** | 98.8% | 42 | 15.7% |
| world/Room | 86.1% | 52 | 24.8% |
| util/SplitMixRng | 77.8% | 21 | 12.0% |
| entity/Player | 40.0% | 37 | 4.5% |

The dungeon-generation code (`gen`) is the clearest case. Generation runs during tests, but almost
nothing about the generated floor is asserted. **Line coverage overstates how well this code is
tested.**

Most common surviving mutation types: negated conditionals (219), boundary changes (107), math
operator changes (106), and removed void method calls (104). These point to missing boundary-value
assertions and missing checks of side effects.

## 4. Static analysis (SpotBugs)

172 classes analyzed (including inner classes), **0 analysis errors, 0 missing classes.**
**48 findings, all Medium priority; no High-priority findings.**

| Count | Category | Type | Assessment |
|---|---|---|---|
| 24 | Bad practice | `CT_CONSTRUCTOR_THROW`: a constructor can throw, leaving a partly built object | Low risk. These are argument-validation checks in constructors. Can be addressed with `final` classes or factory methods. |
| 12 | Malicious code | `EI_EXPOSE_REP`: a getter returns an internal mutable object | Mostly intentional design (`GameSession.player()`, `Player.inventory()`). Medium maintainability risk: callers can change internal state without going through the owner. |
| 6 | Malicious code | `EI_EXPOSE_REP2`: stores a caller's mutable object | Same as above. |
| 3 | Malicious code | `MS_PKGPROTECT`: mutable static arrays in `FixedLayouts` (`ATRIUM`, `SANCTUM`, `ORIENTATION`) | **Worth fixing.** Shared mutable floor layouts could be changed at runtime and affect every later game, which matters for deterministic replay. |
| 1 | Style | `DCN_NULLPOINTER_EXCEPTION` in `CommandCodec.decode:48` | The method catches `NullPointerException` to reject tokens with a missing argument. It works, but relies on an exception instead of an explicit check. This is the save/replay decoder (bug 4). |
| 1 | Style | `IM_BAD_CHECK_FOR_ODD` in `RoomDecorator.paintPillars:156` | **False positive.** The values are offsets inside a room and are never negative. |
| 1 | Style | `ICAST_IDIV_CAST_TO_DOUBLE` in `SymbolLegend.draw:136` | **False positive.** The integer division picks a column number and is intended. |

I read the source for the three Style findings. The two false positives can be suppressed with a
justification.

---

## Key findings

1. **Testing is the weakest quality dimension.** Line coverage is 30.5% (40.3% excluding UI),
   branch coverage 20.6%, and the mutation score is 8.5%.
2. **The code behind every reported bug has little or no testing.** `Conversations` and `Shop` (bugs
   2, 3), `Combat` (bug 1), `SaveStore` and `StairsCommand` (bugs 4, 5) are at 0%; `UseItemCommand`
   (bug 1) is at 12% and `Traps` (bugs 4, 5) at 18%.
3. **Coverage overstates test quality in `gen`.** Generation code runs during tests (51% line
   coverage), but almost nothing about the result is asserted (10.6% test strength).
4. **`MonsterAi` (0% coverage, 141 mutants) and `GameSession` (138 missed branches) are the largest
   gaps** that need tests before any refactoring.
5. **SpotBugs finds no high-priority defects.** The useful findings are the mutable static layout
   arrays and the exposed internal state, both relevant to deterministic save and replay.

## Metrics to compare in the final reassessment (Task 8)

| Metric | Baseline |
|---|---|
| Tests (all passing) | 14 |
| Line coverage (all / excluding UI) | 30.5% / 40.3% |
| Branch coverage (all / excluding UI) | 20.6% / 25.4% |
| Classes with 0% line coverage | 40 of 120 |
| PIT mutation score (all / excluding UI) | 8.5% / 13.7% |
| PIT test strength | ~40% |
| Surviving mutants | 673 |
| Mutants with no coverage | 4,084 |
| SpotBugs findings (High / Medium) | 0 / 48 |
