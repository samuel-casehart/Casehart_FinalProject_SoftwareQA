# Quality Improvement Plan

This document sets out **the order in which quality work is done** on The Halls of 7800, and how a
newly discovered problem is triaged and slotted into that order. It applies to people and AI agents
working in this repository.

The baseline that informs these priorities is in [`quality/baseline/`](quality/baseline/).

---

## Guiding principle: tests before changes

> **Never change code that no test protects.**

The baseline shows 30.5% line coverage and an 8.5% mutation score. Most of the code, including every
class involved in the reported bugs, can be changed without any test noticing. So the order is:

1. **Understand** the problem and record it.
2. **Protect** the code with tests that pin down its current, correct behavior.
3. **Change** the code (fix, refactor or extend) in small, verified steps.
4. **Strengthen** the tests until mutation testing shows they actually catch mistakes.

Refactoring comes **after** tests, not before. Without tests, a refactor cannot be shown to preserve
behavior, and in this game a small behavior change can break deterministic save and replay for every
seed. For example, changing the *order* of random rolls changes every dungeon and makes old saves
replay incorrectly, even if no rule changed.

Complex code does not have to be unit tested from the inside before it is refactored. Because the
same seed and the same commands always produce the same game, **outside-in determinism tests** (play
a fixed seed and command list, then compare the full resulting state) can protect complex internals
like `GameSession` and `MonsterAi` without depending on their structure. Tests written this way keep
working through a refactor unchanged.

---

## The work order

Work moves through these phases in order. Within a phase, items are taken by priority (see
[Triage](#triage-what-to-do-when-something-new-is-found)). A later phase can start for one area of
the code while an earlier phase continues elsewhere, as long as each area has gone through the
earlier phases first.

### Phase 0: Workflow and tooling

Set up the infrastructure that everything else depends on.

- GitHub Issue labels and templates
- `AGENTS.md` (instructions for AI agents)
- CI that runs tests, coverage (JaCoCo), mutation testing (PIT) and static analysis on every push
  and publishes the reports

**Done when:** every later change is automatically tested and measured.

### Phase 1: Record and triage

Turn every known problem into a GitHub Issue with a priority label.

- The beta bug reports in `BUGS.md`
- The selected feature request from `FEATURES.md`
- The baseline findings (untested hotspots, God classes, SpotBugs findings)

**Done when:** every item has an Issue, a priority, and a reason for that priority.

### Phase 2: Safety net (characterization tests)

Before touching a class, write tests that describe what it does now.

- Start with the classes that later phases will change: those named in bug reports, then the
  feature's code path, then refactoring targets.
- Use fixed seeds and `ScriptedRng` so tests are repeatable.
- Add a **save → continue → replay determinism test** early. It protects the property most likely
  to break silently.
- Test through public entry points (`GameSession`, commands, seeds) rather than private details, so
  the tests survive later refactoring.
- If a characterization test reveals behavior that looks wrong, do not "fix" it in the test. Open an
  Issue and let Phase 3 handle it.

**Exception: small changes to make code testable.** If code cannot be tested as it stands (for
example, it creates its own random generator or its logic lives inside a JavaFX UI method), make the
**smallest mechanical change** that creates a testing point first. Examples: pass an `Rng` in as a
parameter, or move logic out of a UI method into a plain method. These changes must:

- not change behavior, and be small enough to verify by reading the diff;
- use the IDE's automated refactorings where possible;
- be committed on their own, separately from tests and fixes, with the reason in the commit message.

The real refactoring still waits for Phase 5. The order is: **small change to make code testable →
tests → larger refactoring.**

**Done when:** the code about to be changed has meaningful coverage, including its branches.

### Phase 3: Defect resolution (test-first)

Fix bugs from highest to lowest priority, one Issue at a time.

1. Write a test that reproduces the bug and **fails**.
2. Find and record the root cause in the Issue.
3. Make the smallest fix that makes the test pass.
4. Run the full suite and PIT on the changed class.
5. Commit with `Fixes #<issue>`, and close the Issue only after CI passes.

Defects that lose player data or progress, or break save integrity, come first.

**Done when:** all P1 and P2 defects are fixed and each has a regression test.

### Phase 4: Test strengthening (mutation-guided)

Raise test quality, not just coverage.

- Use PIT's surviving mutants to find weak assertions, starting with classes that have high
  coverage but a low mutation score (the `gen` package).
- Add boundary-value, partition and combinatorial cases.
- For each surviving mutant, either kill it or record why it is equivalent.

**Done when:** the hotspot classes have strong mutation scores, not just high line coverage.

### Phase 5: Refactoring

Improve the design only where tests now protect the code.

- Small, behavior-preserving steps. The full suite and the determinism test must pass after each
  step.
- Targets come from the baseline: `GameSession` (God class, 40 dependencies), methods with
  cyclomatic complexity above 15, the duplicated item-selection and throwing code, and mutable static
  layouts in `FixedLayouts`.
- A refactor is never mixed with a behavior change in the same commit.
- Refactor code just before a feature is added to it, when that makes the feature cleaner
  (preparatory refactoring).

**Done when:** the targeted complexity and coupling metrics have improved and all tests still pass.

### Phase 6: Feature and Easter egg

Add new behavior to code that is already tested and tidied.

- Turn each acceptance criterion into at least one named test before implementing it.
- Confirm that existing seeds and replays produce identical results before and after the change.
- The Easter egg must not affect normal play or determinism.

**Done when:** every acceptance criterion has a passing test and the regression suite is green.

### Phase 7: Static analysis and cleanup

Address the remaining tool findings.

- Fix real findings; suppress false positives with a written justification.
- Cosmetic findings (for example unnecessary parentheses) come last and only if time allows.

**Done when:** no unexplained High or Medium findings remain.

### Phase 8: Reassess and document

Rerun the baseline measurements with the same tools and settings, and compare before and after.

**Done when:** the before-and-after comparison and remaining risks are documented.

---

## Triage: what to do when something new is found

Problems found during any phase are **not fixed on the spot** unless the fix is trivial and inside
the code already being changed. Instead:

1. **Open an Issue** describing the problem, how it was found, and evidence (a failing test, a tool
   report, or steps to reproduce).
2. **Assign a priority** using the table below.
3. **Place it in a phase:** a defect goes to Phase 3, a weak test to Phase 4, a design problem to
   Phase 5, and a tool finding to Phase 7.
4. **Continue the current task.** Only a new P1 interrupts the current work.

### Priority levels

| Priority | Meaning | Examples | Action |
|---|---|---|---|
| **P1 Critical** | Data loss, corrupted saves, broken determinism, crashes, or the player losing progress or resources | Continue restores the wrong state; gold taken with no item received | Interrupts current work. Fix next. |
| **P2 High** | Core rules behave incorrectly, or a quest or progression is blocked | Shield doesn't stop poison; quest cannot be completed; guardian can be skipped | Fix in the current defect pass. |
| **P3 Medium** | Untested high-risk code, weak tests, design problems that make change risky | `MonsterAi` at 0% coverage; `GameSession` God class | Schedule in Phase 2, 4 or 5. |
| **P4 Low** | Style, cosmetic findings, minor duplication, documentation gaps | Unnecessary parentheses; false-positive SpotBugs findings | Fix if time allows, or document. |

Ties within a priority are broken by **risk = impact × likelihood**, then by how much other work the
item unblocks.

---

## Work by phase

Each item was tracked as a GitHub Issue, which holds the detail. Every item is done and every Issue
is closed. Items found while working were triaged as described above and added to the phase they
belonged to. Bug priorities were confirmed once each bug was reproduced by a failing test.

| Phase | Item | Issue | Priority | Status |
|---|---|---|---|---|
| 0 | Issue labels and templates, `AGENTS.md`, CI quality reports | – | – | Done |
| 0/5 | Integrate PMD (Task 4 new tool) | #16 | P3 | Done |
| 2 | Determinism tests: save, continue, replay (with traps and snares) | #1 | P1 | Done |
| 2 | Characterization tests for the classes involved in the bugs | #7 | P2 | Done |
| 3 | Bug 4: Continue restores the wrong state after a stun | #2 | P1 | Done |
| 3 | Bug 2: gold lost when buying with a full pack | #3 | P1 | Done |
| 3 | Bug 5: trapdoor skips the guardian | #4 | P2 | Done |
| 3 | Bug 1: shield does not stop poison | #5 | P2 | Done |
| 3 | Bug 3: Archivist counts a stack of pages as one | #6 | P2 | Done |
| 3 | Found by `MonsterAiTest`: a recovered fleeing monster ignores the player | #31 | P3 | Done |
| 3 | Found by `CombatTest`: monster attacks on Doc make no hit or miss event | #32 | P4 | Done |
| 3 | Found by `MoveCommandTest`: a confused player can stumble onto a character | #39 | P3 | Done |
| 4 | Tests for `MonsterAi` (0% coverage) | #10 | P3 | Done |
| 4 | Assertions for dungeon generation (`gen` test strength 10.6%) | #11 | P3 | Done |
| 4 | Found during #11: the floor population classes have no tests | #35 | P3 | Done |
| 5 | Mutable static arrays in `FixedLayouts` | #12 | P3 | Done |
| 5 | Reduce `GameSession` size and coupling | #13 | P3 | Done |
| 5 | Simplify the most complex non-UI methods | #14 | P3 | Done |
| 5 | Duplicated throwing/zapping and item-selection code | #15 | P3 | Done |
| 6 | Feature A: Throwable Potions | #8 | P2 | Done |
| 6 | Easter egg | #9 | P4 | Done |
| 7 | `CommandCodec` catches `NullPointerException` | #17 | P4 | Done |
| 7 | Remaining SpotBugs findings | #18 | P4 | Done |
| 7 | Record the decision to exclude UI code from coverage targets | #19 | P4 | Done |
| 7 | Found during #19: unit test the UI helpers `InputMapper` and `Camera` | #45 | P4 | Done |
| 8 | Final reassessment ([`quality/FINAL_REASSESSMENT.md`](quality/FINAL_REASSESSMENT.md)) | – | – | Done |

Feature A (Throwable Potions) was chosen over Option B because it overlaps with planned work:
`ThrowCommand` (0% coverage), `EffectManager` (bug 1) and the duplicated throwing code (#15).
