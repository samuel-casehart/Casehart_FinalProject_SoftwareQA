# Task 4: a new quality tool, PMD with CPD

Issue #16. This document explains why PMD was chosen, how it is integrated, and what it found.

## The tool

[PMD](https://pmd.github.io/) is an open-source static analyzer that reads Java **source code** and
reports design and maintainability problems against configurable rules. It ships with **CPD** (the
Copy/Paste Detector), which finds duplicated blocks of code.

It was not one of the tools required in COSC 442. The course tools already in this build are JUnit,
JaCoCo, PIT and SpotBugs.

## Why PMD

The existing tools cover only part of what this project needs to measure:

| Question | Tool |
|---|---|
| Do the tests pass? | JUnit |
| How much code do the tests run? | JaCoCo |
| Would the tests notice if the code were wrong? | PIT |
| Are there likely bugs in the compiled code? | SpotBugs (bytecode) |
| **Is the code too complex, badly structured or duplicated?** | **Nothing, before PMD** |

The quality plan calls for refactoring: #13 (the `GameSession` God class), #14 (the most complex
methods) and #15 (duplicated throwing, zapping and item-selection code). Without a tool, those
Issues have no way to show a measurable result, and nothing stops complexity from creeping back.

PMD fills that gap:

- **Complexity per method and class:** cyclomatic and cognitive complexity, and statement counts
  (NCSS).
- **Design smells:** God classes, coupling between objects, too many methods or imports, and data
  classes.
- **Duplication** through CPD.
- **It complements SpotBugs.** PMD reads source and judges design. SpotBugs reads bytecode and looks
  for bugs. They overlap very little.
- **It is mature, free and Maven-native** (`maven-pmd-plugin`). It produces XML reports that are
  easy to summarize in CI.

The alternatives considered were Checkstyle and SonarQube.

- **Checkstyle** is mostly about formatting and naming conventions. Its complexity checks are weaker,
  and it has no God-class, coupling or duplication detection.
- **SonarQube** covers all of this, but it needs a server or SonarCloud account and a token in CI.
  That is too heavy for a course repository.

## How it is used

### In the build

`pom.xml` configures `maven-pmd-plugin` 3.28.0 (PMD 7.17) with two rulesets:

1. **The plugin's default rules** (`/rulesets/java/maven-pmd-plugin-default.xml`). These are general
   error-prone, best-practice and code-style rules, the same set used for the baseline.
2. **`quality/pmd-metrics-ruleset.xml`.** These are the complexity and design rules. The complexity
   thresholds are lowered to 1, so that every method's value is reported and can be measured, not
   only the ones over a limit.

CPD reports duplicated blocks of **50 tokens or more**, as in the baseline. The plugin is not bound
to a build phase, so `./mvnw verify` is unchanged. Run it with:

```bash
./mvnw compile pmd:pmd pmd:cpd      # writes target/pmd.xml and target/cpd.xml
```

**JDK 26.** PMD 7.17 bundles a version of the ASM library that cannot read Java 26 class files
("Unsupported class file major version 70"). The pom overrides it with `org.ow2.asm:asm:9.11` as a
plugin dependency, so PMD runs on the newest local JDK as well as on CI's Java 17. The baseline had
to be produced on an older JDK because of this.

### In CI

The `pmd` job in `.github/workflows/quality.yml` runs on every push and pull request. It runs on
Java 17, in parallel with the other three jobs, and does three things:

- It runs PMD and CPD and uploads `pmd.xml` and `cpd.xml` as the `pmd-report` artifact.
- It writes a job summary with `.github/scripts/quality_summary.py`. The summary compares the run
  with the baseline reports in `quality/baseline/raw/`. The script uses the same parsing on both
  sides, so the numbers are directly comparable.
- It **fails on any high-priority (1–2) PMD finding.** The baseline has none, so this blocks new
  serious findings without failing on existing ones. The complexity and design figures are reported
  but not gated. A gate on them would block necessary feature work: Throwable Potions, for example,
  legitimately added code.

The summary reports:
- total and mean method complexity
- methods with complexity over 10 and over 20, and the highest complexity
- God classes
- classes with coupling over 20
- classes with too many methods
- general-rule violations
- CPD blocks and lines
- the five most complex methods

**About total WMC.** The hand-made baseline review reports a total WMC of 2,687. It kept one type per
file, which left out nested types such as `Potion.Kind`; those add up to 56 more. Some types also
have no class-level total. CI therefore defines the total as the **sum of every method's and
constructor's complexity**. That counts each method exactly once and gives **2,787** for the same
baseline report.

## What it found

These are the numbers on main after #13 (`d3ebf9b`), compared with the baseline (`8b82ef6`):

| Metric | Baseline | Now |
|---|---|---|
| Total complexity (sum over all methods) | 2,787 | 2,831 |
| Mean method complexity | 2.50 | 2.48 |
| Methods with complexity > 10 | 36 | 36 |
| Methods with complexity ≥ 20 | 7 | 7 |
| God classes | 6 | 6 |
| Classes with coupling > 20 | 3 | 3 |
| PMD general-rule violations | 26 | 26 |
| PMD high priority (1–2) | 0 | 0 |
| CPD duplicated blocks | 7 | 8 |
| CPD duplicated lines | 80 | 85 |

Total complexity rose by 44, mostly from new feature code (#8, Throwable Potions) and the new
classes the #13 extractions created.

### How the findings guide the refactoring Issues

**#13 — `GameSession` God class.** PMD measured the refactor:

| | Before | After |
|---|---|---|
| WMC | 153 | 104 |
| Highest method complexity | 16 | 9 |
| NCSS | 373 | 249 |
| ATFD (data used from other classes) | 17 | 9 |
| ExcessiveImports | flagged | not flagged |
| CouplingBetweenObjects | 40 | 40 |
| GodClass | flagged | flagged |

The refactor would not have had numbers without the tool. CBO stayed at 40, and `GameSession` is
still flagged as a God class. #13 was later closed with that accepted: `GameSession` is the stable
public API that the commands and the UI use, and splitting it further was judged riskier than useful.

**#14 — the most complex non-UI methods.** These are the candidates, by cyclomatic complexity:

| Complexity | Method |
|---|---|
| 22 | `MonsterAi.takeTurn` |
| 20 | `MoveCommand.execute` |
| 20 | `CommandCodec.decode` |
| 19 | `Combat.attackWith` |
| 17 | `AchievementTracker.check` |
| 17 | `Traps.trigger` |

`Traps.trigger` and `Combat.attackWith` are already well tested (#7), which makes them the safest to
start with.

**#15 — duplication.** CPD confirms the duplicates named in the Issue:
- `ThrowCommand` ↔ `WandZapper`: aiming and flight, 7 and 9 lines.
- `DropCommand` ↔ `ThrowCommand` ↔ `UseItemCommand`: item selection, 11 lines.

It also found **one new duplicate**: `PotionThrow:53` ↔ `ThrowCommand:45` (5 lines). This was
introduced by the #8 feature, and it is exactly the kind of regression the CI summary now shows on
every change.

**Other design flags** (no Issue yet):
- God classes: `MonsterAi`, `RoomDecorator`, `Floor`, `LifetimeStats`, `TileRenderer` (UI).
- High coupling: `GameView` (34, UI) and `ItemGenerator` (27).

## Results by the end of the project

The numbers above were taken after #13. By the final reassessment (Phase 8), the other Issues that
PMD measured were also done:

| Metric | Baseline | Final reassessment |
|---|---|---|
| Methods with complexity ≥ 20 outside UI | 3 | **0** |
| Highest method complexity outside UI | 22 (`MonsterAi.takeTurn`) | **17** (`AchievementTracker.check`) |
| `GameSession` WMC | 153 | **105** |
| CPD duplicated blocks / lines | 7 / 80 | **4 / 53** |
| God classes | 6 | 7 |

- **#14** split `MonsterAi.takeTurn`, `MoveCommand.execute`, `Combat.attackWith` and
  `Traps.trigger`, and **#17** took `CommandCodec.decode` from 20 to 7.
- **#15** removed every duplicate in `engine/`, including the one #8 introduced. The 4 left are
  similar item classes and two small UI copies.
- **God classes rose by one.** The Easter egg (#9) pushed `Conversations` over PMD's threshold. It
  is fully tested (every mutant killed), so this was recorded rather than split.

The full comparison is in [`FINAL_REASSESSMENT.md`](FINAL_REASSESSMENT.md#pmd-complexity-and-design).

## Limitations

- **The metrics ruleset reports every value**, so `pmd.xml` holds about 3,000 "violations." Most of
  them are measurements, not problems. Read the CI summary rather than the raw count.
- **`DataClass` flags enums** such as `MonsterType` and `Difficulty`. These are normal for enums and
  are ignored.
- **Thresholds are PMD's defaults:** God class, coupling over 20, and complexity over 10. These are
  rules of thumb, not proof of a problem. Some complex methods, such as `InputMapper.fromKey`, are
  simple key-to-command switches.
- **CPD finds only copy-paste duplication** of 50 tokens or more. It does not find code that does the
  same thing written differently.
