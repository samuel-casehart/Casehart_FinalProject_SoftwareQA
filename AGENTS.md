# AGENTS.md

Instructions for AI coding agents (Claude Code, Copilot, and others) working in this repository.
Humans should follow them too. This file evolves as we learn more about the system; update it when a
rule turns out to be wrong or missing, and say so in the commit message.

## Project at a glance

**The Halls of 7800** is a turn-based, seed-driven roguelike written in Java 17 with JavaFX, built
with Maven. This repository is a software quality engineering project (COSC 442 final project): the
goal is to measurably improve the quality of an AI-developed beta, with evidence.

| Document | Purpose |
|---|---|
| [`QUALITY_PLAN.md`](QUALITY_PLAN.md) | **The order of work and how to triage new findings. Read it first.** |
| [`quality/baseline/`](quality/baseline/) | Starting quality metrics. Do not edit; they are the "before" evidence. |
| [`quality/ISSUE_LOG.md`](quality/ISSUE_LOG.md) | Every defect: what found it, root cause, fix, regression test |
| [`quality/COVERAGE_HISTORY.md`](quality/COVERAGE_HISTORY.md) | Tests, coverage and mutation score after each change |
| [`quality/FINAL_REASSESSMENT.md`](quality/FINAL_REASSESSMENT.md) | Phase 8: every baseline measure rerun and compared, and the remaining risks |
| [`quality/UI_COVERAGE_DECISION.md`](quality/UI_COVERAGE_DECISION.md) | Why UI code is outside the coverage targets, the risk left, and the manual smoke test |
| [`BUGS.md`](BUGS.md) | Beta-user bug reports (unverified) |
| [`FEATURES.md`](FEATURES.md) | Product-owner feature requests with acceptance criteria |
| [`HOW_TO_PLAY.md`](HOW_TO_PLAY.md) | Game rules: the specification for expected behavior |

## Commands

Use `./mvnw` (macOS/Linux) or `.\mvnw.cmd` (Windows). Never install or call a global Maven.

```bash
./mvnw clean test                                   # build + all tests + JaCoCo report (target/site/jacoco/)
./mvnw test -Dtest=ClassName#method                 # one test
./mvnw clean verify                                 # what CI runs: tests + coverage gate
./mvnw org.pitest:pitest-maven:mutationCoverage     # PIT (target/pit-reports/)
./mvnw -DtargetClasses='edu.towson.cosc442.halls7800.engine.Traps*' \
       org.pitest:pitest-maven:mutationCoverage     # PIT on one class (fast)
./mvnw compile spotbugs:spotbugs                    # SpotBugs (target/spotbugsXml.xml)
./mvnw compile pmd:pmd pmd:cpd                      # PMD metrics + CPD (target/pmd.xml, target/cpd.xml)
```

PMD 7.17's bundled ASM cannot read Java 26 class files; the pom adds ASM 9.11 to the PMD plugin so
it runs on any local JDK. The project itself compiles for Java 17 (`maven.compiler.release`); CI uses
Java 17. Measure refactorings with PMD (see [`quality/TASK4_PMD.md`](quality/TASK4_PMD.md)).

## Architecture

All code is under `src/main/java/edu/towson/cosc442/halls7800/`:

| Package | Contents |
|---|---|
| `engine` | `GameSession` (central game state), commands (`MoveCommand`, `UseItemCommand`, ...), `TurnScheduler`, `Traps`, `CommandCodec` (save tokens) |
| `entity` | `Player`, `Monster`, `MonsterAi`, `Npc`, `Companion` |
| `combat`, `effect` | Attack resolution; status effects (`EffectManager`) |
| `item` | Items, `Inventory`, `ItemGenerator` |
| `world`, `gen` | Map model (`Floor`, `Room`, `Pathfinder`, `FieldOfView`); dungeon generation |
| `quest` | NPC conversations, `Shop`, quests |
| `persist` | Saves (`SaveStore`, `RunRecord`), replay (`ReplayRunner`), scores |
| `progression` | Experience, perks, achievements, scoring |
| `util` | `Rng` interface and `SplitMixRng`, seed derivation |
| `ui`, `ui.audio`, `app` | JavaFX screens, rendering, sound, entry points. Outside the coverage targets; only the pure helpers `InputMapper` and `Camera` are unit tested; see [`quality/UI_COVERAGE_DECISION.md`](quality/UI_COVERAGE_DECISION.md). |

### Determinism is the most important invariant

The same seed, difficulty and command sequence **must always** produce the same game. Saves are
stored as a seed plus a list of command tokens and are **replayed** on Continue.

- Never add a source of randomness other than the session's `Rng` (no `Math.random`, `new Random`,
  system time, or iteration over a `HashMap`/`HashSet` where order affects the game).
- Never change the **number or order of `Rng` calls** on an existing code path unless that change is
  the intended fix, and say so explicitly in the commit and the Issue. Changing it changes every seed
  and breaks existing saves.
- Any change to the engine, generation, combat, effects or persistence must pass the determinism
  tests (save → replay → compare full state).

## Testing rules

The full procedure is in [`QUALITY_PLAN.md`](QUALITY_PLAN.md). The essentials:

- **Tests come before changes.** Do not refactor or fix code that no test protects.
- **Bug fixes are test-first.** Write a test that reproduces the bug and fails, then fix. **Verify
  the test fails without the fix** (revert the fix or run the test before applying it) and report
  that you did.
- **Test behavior through public entry points** (`GameSession`, commands, seeds), not private
  details, so tests survive refactoring.
- **Control randomness.** Use `ScriptedRng` (in `src/test/.../util/`) for unit tests: script each
  roll and comment what it means. Where the code makes too many rolls to script (item generation),
  use `ConstantRng.lowest()` / `highest()`, which always choose the first or last option. Use fixed
  seeds (`GameFactory.newGame(seed, name, difficulty)`) for whole-game tests.
- **Build small worlds with `FixedFloorSource`.** Draw a floor as strings (`#` wall, `.` floor, `@`
  player, `+` closed door, `>`/`<` stairs; the full list is `Terrain.symbol()`) instead of relying on
  generated dungeons. See `GameSessionTest`.
- **Assert exact values.** `assertEquals(17, hp)`, not `assertTrue(hp < 20)`. Avoid `assertNotNull`
  as the only check.
- **Name tests after behavior:** `fullyAbsorbedHitDoesNotApplyPoison`, not `testApply2`.
- **Arrange / Act / Assert**, separated by blank lines; one behavior per test.
- Use `@ParameterizedTest` for input partitions, boundaries and combinations.
- After changing a class, run PIT on it. Kill surviving mutants or note why they are equivalent.
- Tests must be fast, independent and repeatable. No real files under `~/.halls7800`, no JavaFX
  toolkit or screens, no sleeping. Plain JavaFX types such as the `KeyCode` enum are fine (see
  `ui/InputMapperTest`).
- **Keep game logic out of UI classes.** UI screens are not unit tested
  ([`quality/UI_COVERAGE_DECISION.md`](quality/UI_COVERAGE_DECISION.md)), so a rule that lives in a
  screen is a rule with no tests. Put it in the engine and have the screen call it.

Test classes mirror the production package: `engine/Traps.java` → `engine/TrapsTest.java`.

## Forbidden

- Do **not** weaken, delete or `@Disabled` a failing test to make the build pass. A known failing
  test may be disabled only with the Issue number: `@Disabled("Fails until #12 is fixed")`.
- Do **not** write tests that assert current behavior you believe is wrong. Open an Issue instead.
- Do **not** lower the coverage gate in `pom.xml`. It may only be raised.
- Do **not** mix a refactor with a behavior change in the same commit.
- Do **not** edit `quality/baseline/`, `BUGS.md` or `FEATURES.md`.
- Do **not** commit `target/`, IDE files, or anything with local paths or personal data.
- Do **not** add dependencies without stating why in the commit message.

## Workflow

1. Every non-trivial change has a **GitHub Issue** (use the templates). Labels: a type
   (`type: bug`, `type: quality`, `type: feature`, ...), a priority (`P1`–`P4`), and a source
   (`source: beta report`, `source: baseline`, `source: discovered`).
2. New problems found while working are **not fixed on the spot**. Open an Issue and continue (see
   the triage section of `QUALITY_PLAN.md`). Only a P1 interrupts the current task.
3. **Commits are small and focused**, with a summary line under 72 characters in the imperative mood,
   and reference the Issue: `Fix shield absorbing hit but still poisoning (Fixes #7)`.
4. Separate commits for: testability changes, tests, fixes, refactors.
5. An Issue is closed only after its change is verified by tests and CI is green.

## Before reporting a task as done

- [ ] `./mvnw clean verify` passes locally.
- [ ] New or changed behavior has tests that assert exact outcomes.
- [ ] For a bug fix: the new test was seen failing before the fix.
- [ ] PIT was run on the changed classes; results are summarized.
- [ ] Determinism is unaffected, or the intended change is documented.
- [ ] The Issue is referenced and updated with what was done and how it was verified.
- [ ] `quality/ISSUE_LOG.md` is updated for any defect reproduced, diagnosed or fixed.
- [ ] `quality/COVERAGE_HISTORY.md` has a new row if tests or code changed.
- [ ] Anything not done or not verified is stated plainly.

A human reviews and accepts every AI-generated change. Make that review easy: explain what changed,
why, and what evidence shows it works.
