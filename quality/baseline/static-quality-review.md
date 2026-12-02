# Baseline Static Quality Review

**Scope:** `src/main/java` of the unmodified starter project (commit `8b82ef6`)
**Date:** 2026-12-02
**Status:** Part 1 of the Task 1 baseline (static structure). Coverage (JaCoCo), mutation score
(PIT) and SpotBugs results are recorded separately.

No source code was changed to produce this review.

---

## Method

| Measure | Tool | Notes |
|---|---|---|
| Size (lines, files) | `wc`, `find` | Physical lines, including comments and Javadoc |
| Cyclomatic complexity (per method and class total / WMC) | PMD 7.17 `CyclomaticComplexity` | Report thresholds lowered to 1 to capture every value |
| Cognitive complexity | PMD 7.17 `CognitiveComplexity` | Measures how hard code is to read and follow |
| Statement count (NCSS) | PMD 7.17 `NcssCount` | Non-commenting source statements |
| Design smells | PMD 7.17 `GodClass`, `CouplingBetweenObjects`, `ExcessiveImports`, `TooManyMethods`, `TooManyFields`, `DataClass` | Default PMD thresholds |
| General rule violations | maven-pmd-plugin default ruleset | |
| Duplication | PMD CPD | Minimum 50 tokens |
| Test distribution | `find` / `grep` | Test classes per package |

Raw outputs are in [`raw/`](raw/), and the ruleset is in
[`../pmd-metrics-ruleset.xml`](../pmd-metrics-ruleset.xml).

### How to reproduce

PMD 7.17 cannot read Java 26 class files (`Unsupported class file major version 70`), so PMD must run
on a JDK 25 or older. The project itself still compiles for Java 17.

```bash
# With JAVA_HOME pointing at a JDK <= 25:
./mvnw org.apache.maven.plugins:maven-pmd-plugin:3.28.0:pmd \
       org.apache.maven.plugins:maven-pmd-plugin:3.28.0:cpd
```

To use the metrics ruleset instead of PMD's defaults, configure `<rulesets>` with
`quality/pmd-metrics-ruleset.xml` in the plugin configuration. The `-Dpmd.rulesets` command-line
property is ignored by the plugin.

---

## 1. Size

| Metric | Value |
|---|---|
| Production classes / lines | **125 classes, 16,081 lines**, 13 packages |
| Test classes / lines | 12 test classes (+1 helper), **377 lines**, **14 tests** |
| Test-to-production line ratio | **~2%** |
| Methods | 1,117 |

| Package | Files | Lines |
|---|---|---|
| engine | 30 | 3,301 |
| ui | 11 | 2,389 |
| entity | 11 | 2,098 |
| item | 16 | 1,803 |
| world | 13 | 1,707 |
| gen | 14 | 1,523 |
| quest | 4 | 773 |
| persist | 5 | 696 |
| app | 3 | 396 |
| effect | 3 | 388 |
| progression | 5 | 362 |
| util | 5 | 326 |
| combat | 5 | 319 |

Largest files: `GameSession` (841 lines), `GameView` (571), `TileRenderer` (516), `Player` (442),
`TitleScreen` (381), `Floor` (347), `Conversations` (333), `MonsterAi` (313).

## 2. Complexity per class (top 15 by WMC)

WMC is the sum of the cyclomatic complexity of all methods in the class.

| Class | NCSS | WMC | Max CC | Cognitive | Notes |
|---|---|---|---|---|---|
| **engine/GameSession** | 373 | **153** | 16 | 100 | God class; coupled to 40 classes (threshold 20) |
| **ui/GameView** | 361 | 128 | **39** | 131 | UI; coupled to 34 classes |
| entity/Player | 186 | 85 | 10 | 52 | Too many methods |
| gen/RoomDecorator | 138 | 79 | 10 | 71 | God class |
| **entity/MonsterAi** | 179 | 77 | **22** | 76 | God class; no tests |
| ui/TitleScreen | 224 | 74 | 15 | 59 | UI |
| engine/UseItemCommand | 166 | 72 | 14 | 47 | Potions (bug 1) |
| world/Floor | 139 | 72 | 6 | 59 | God class |
| ui/TileRenderer | 342 | 69 | 18 | 29 | God class; UI |
| quest/Conversations | 163 | 60 | 11 | 35 | Shop and quests (bugs 2, 3); no tests |
| entity/Creature | 103 | 53 | 9 | 16 | |
| ui/audio/AudioPlayer | 86 | 53 | 21 | 21 | Audio |
| persist/LifetimeStats | 129 | 48 | 15 | 24 | God class |
| engine/Examiner | 72 | 45 | 14 | 25 | |
| effect/EffectManager | 106 | 44 | 13 | 25 | Status effects (bug 1, feature A) |

**Total WMC:** 2,687 across 125 classes. **Mean method complexity:** 2.50.

The full table is in [`raw/metrics-summary.txt`](raw/metrics-summary.txt).

## 3. Method complexity

- **36 methods** have cyclomatic complexity above 10, the commonly used threshold.
- **7 methods** have complexity of 20 or more.

| CC | Cognitive | Method | Relevance |
|---|---|---|---|
| 39 | 30 | `ui/GameView.keyPressed` | UI input dispatch |
| 32 | 1 | `ui/InputMapper.fromKey` | Flat key switch; low real risk |
| 26 | 34 | `ui/GameView.drawMap` | UI rendering |
| 22 | 26 | `entity/MonsterAi.takeTurn` | Core AI; untested |
| 21 | – | `ui/audio/AudioPlayer.soundFor` | Audio |
| 20 | 24 | `engine/MoveCommand.execute` | Core movement |
| 20 | – | `engine/CommandCodec.decode` | **Save/replay decoding (bug 4)** |
| 19 | 19 | `combat/Combat.attackWith` | Core combat |
| 17 | 19 | `progression/AchievementTracker.check` | |
| 16 | 22 | `engine/GameSession.killMonster` | |
| 16 | 19 | `gen/FloorValidator.validate` | |
| 16 | 18 | `world/FloorParser.parse` | |
| 15 | – | `engine/Traps.trigger` | **Trapdoors and snares (bugs 4, 5)** |
| 15 | 20 | `gen/LootPlacer.place` | |
| 15 | – | `entity/MonsterAi.hunt` | |
| 14 | – | `engine/UseItemCommand.drink` | **Shield and poison (bug 1)** |
| 13 | – | `effect/EffectManager.apply` | **Bug 1, feature A** |
| 13 | – | `combat/CombatResolver.resolve` | |
| 13 | 28 | `world/FieldOfView.castLight` | Highest cognitive load outside the UI |
| 11 | – | `quest/Conversations.talk` | **Bugs 2, 3** |

Several code paths named in the beta bug reports go through methods in this table.

## 4. Design problems (PMD)

- **God classes (6):** `GameSession`, `MonsterAi`, `RoomDecorator`, `Floor`, `TileRenderer`,
  `LifetimeStats`.
- **High coupling:** `GameSession` (40 classes), `GameView` (34), `ItemGenerator` (27). The
  threshold is 20.
- **Excessive imports:** `GameSession`, `GameView`.
- **Too many methods:** 21 classes.
- **Data classes:** 11, mostly enums (`MonsterType`, `Weapon.Kind`, `Difficulty`, and others).
  These are normal for enums and treated as harmless.

## 5. Duplication (CPD, 50 tokens or more)

There are 7 duplicated blocks, so duplication is **low**.

| Lines | Location |
|---|---|
| 25 | `item/Food:69` ↔ `item/ThrownWeapon:84` |
| 18 | `item/Armor:72` ↔ `item/Weapon:94` |
| 11 | `engine/DropCommand:17` ↔ `engine/ThrowCommand:22` ↔ `engine/UseItemCommand:40` (item selection) |
| 9 | `engine/ThrowCommand:63` ↔ `engine/WandZapper:90` (aiming and flight) |
| 7 | `engine/ThrowCommand:57` ↔ `engine/WandZapper:84` |
| 5 | `ui/TitleScreen:314` ↔ `ui/TitleScreen:360` |
| 5 | `ui/GameView:553` ↔ `ui/SymbolLegend:121` |

The `ThrowCommand` duplication matters if feature A (Throwable Potions) is chosen.

## 6. Code hygiene

- **Good:** no TODO, FIXME or HACK markers, no `printStackTrace`, only 2 `System.out/err` uses, and
  Javadoc throughout.
- **4 empty catch blocks:** `SaveStore:138`, `HighScoreTable:117`, `LifetimeStats:160`,
  `HallsApp:198`. Each has a comment explaining why the error is ignored (skipping unknown or
  damaged entries from older files). This is low risk, but bad save data is dropped without any
  message, which is worth remembering when looking at bug 4.
- **5 catch-all handlers** (`catch Exception` or `RuntimeException`) in `AudioPlayer` and `HallsApp`.
  They are acceptable for audio but could hide errors in the app.
- **Cosmetic issues:** 19 unnecessary parentheses (mostly `TileRenderer`), 1 unnecessary fully
  qualified name (`ThrownWeapon:78`), and 1 unused parameter (`MonsterAi.java:238`, `rng`).

## 7. Test distribution

| Package | Classes | Test classes |
|---|---|---|
| engine | 30 | 3 |
| item | 16 | 1 |
| gen | 14 | 1 |
| world | 13 | 3 |
| entity | 11 | **0** |
| ui | 11 | **0** |
| combat | 5 | 1 |
| persist | 5 | 2 |
| progression | 5 | **0** |
| util | 5 | **0** |
| quest | 4 | **0** |
| app | 3 | **0** |
| effect | 3 | 1 |

All 14 tests pass on the starter project.

---

## Key findings

1. **The biggest risk is complex code with no tests**, not the overall design. `GameSession`,
   `MonsterAi`, `UseItemCommand`, `Conversations`, `Traps`, `CommandCodec` and `EffectManager` are
   both complex and barely tested, and most of them come up in the bug reports. That makes them the
   best places to add tests first.
2. **`GameSession` is the main design problem** (God class, WMC 153, 40 dependencies). It is a good
   refactoring target, but only after tests are in place to protect it.
3. **UI classes** (`GameView`, `TitleScreen`, `TileRenderer`) are complex but hard to unit test.
   Exclude them from coverage targets and record them as a remaining risk.
4. **Duplication is low.** The duplicated code worth fixing is in the throwing and item-selection
   code, which only matters if feature A is chosen.
5. **The tests are far too thin for a project this size** (~2% of the code, 5 packages with no
   tests at all). Coverage and mutation testing will measure this in the next part of the baseline.

## Metrics to compare in the final reassessment (Task 8)

| Metric | Baseline |
|---|---|
| Total WMC | 2,687 |
| Mean method CC | 2.50 |
| Methods with CC > 10 | 36 |
| Methods with CC ≥ 20 | 7 |
| Max method CC (non-UI) | 22 (`MonsterAi.takeTurn`) |
| `GameSession` WMC / coupling | 153 / 40 |
| God classes | 6 |
| CPD duplications | 7 |
| PMD default-rule violations | 26 |
| Tests / test lines | 14 / 377 |
| Packages with no tests | 6 of 13 |
