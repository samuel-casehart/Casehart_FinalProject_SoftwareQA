# Decision: UI code is outside the coverage targets

Issue #19. This records why the JavaFX code has no unit tests, what that leaves untested, and how
the risk is kept small. It is listed as a remaining risk in the
[final reassessment](FINAL_REASSESSMENT.md#remaining-risks).

## Scope

"UI code" means three packages:

| Package | Contents | Classes | Lines | Branches |
|---|---|---|---|---|
| `ui` | Screens (`GameView`, `TitleScreen`), drawing (`TileRenderer`, `SymbolLegend`), key mapping (`InputMapper`), `Camera` | 8 | 1,028 | 437 |
| `ui.audio` | Music and sound effects synthesized in code | 7 | 265 | 122 |
| `app` | Entry points: `HallsApp`, `Launcher`, and the `ReplayTool` command-line tool | 3 | 181 | 54 |
| **Total** | | **18** | **1,474** | **613** |

Lines and branches are JaCoCo's executable counts. They are 24% of the project's executable lines
(1,474 of 6,164). When this decision was made all of them were at 0% coverage. Since #45, the two
pure helpers `InputMapper` and `Camera` are fully covered (26 lines, 22 branches), so UI line
coverage is 1.8%; the screens, drawing and audio are still at 0%.

## Decision

1. **No coverage target applies to UI code on its own.** The targets that matter are for the game
   logic, and both coverage and mutation figures are reported **with and without** UI code
   (`.github/scripts/quality_summary.py`, `UI_PACKAGES`; the "excl. UI" columns in
   [`COVERAGE_HISTORY.md`](COVERAGE_HISTORY.md)).
2. **The JaCoCo gate in `pom.xml` still measures all code, UI included.** It is not changed to
   exclude UI. This way, moving game logic into a UI class lowers the gated figure, so the gate
   pushes logic out of the UI rather than hiding it.
3. **Game rules do not belong in UI classes.** A screen reads the `GameSession`, turns keys into
   `Command`s or session calls (`choosePerk`, `buy`, `sell`, `closeShop`), and draws the result.
   Everything that decides an outcome lives in the engine, where it is tested. Logic found in a UI
   method is moved out before it is tested (`QUALITY_PLAN.md`, Phase 2: small changes to make code
   testable).

## Why

- **JavaFX screens need a running toolkit and a display.** Unit tests must be fast, independent and
  free of JavaFX (`AGENTS.md`). Testing them would need TestFX or a similar harness, a headless
  display in CI, and tests that click and read pixels. That is slow and brittle, and it would test
  little that is not already tested below the UI.
- **The UI has few decisions of its own.** The most complex UI method, `GameView.keyPressed`
  (cyclomatic complexity 39), is input dispatch: each branch picks a mode (shop, perk choice, examine
  cursor, pending item letter) and then calls the session or submits a command. Rendering
  (`GameView.drawMap`, 26; `TileRenderer`) draws state it is given. Audio synthesizes waveforms.
  None of them changes the game state except through the session.
- **What players do is tested where it is decided.** Every command a key produces is a `Command`
  with its own tests. Saves store those commands as tokens (`CommandCodecTest`) and replay them
  (`DeterminismTest`, `ReplayRunnerTest`), so a whole game can be checked without the UI. The
  session calls the screens make (`buy`, `sell`, `closeShop`, `choosePerk`) are exercised through
  `GameSession` in `ShoppingTest` and in the scripted games that the replay tests play.
- **Effort goes where the risk is.** Excluding UI, line coverage went from 40.3% at the baseline to
  89.6% and branch coverage from 25.4% to 83.6% (after #18). Raising the 0% UI figure would cost
  more than any other remaining work and find fewer defects.

## Remaining risk

| Risk | Where | Likelihood | Impact |
|---|---|---|---|
| A key is mapped to the wrong command, or to none | `InputMapper.fromKey`, `fromTyped` | Very low: every key is tested (`InputMapperTest`, #45) | Medium: a control does the wrong thing |
| A mode in `keyPressed` swallows or misroutes a key (shop, perk, examine, pending item) | `GameView.keyPressed` | Low to medium: 39 paths, no tests | Medium: a control stops working in one mode |
| A screen shows stale or wrong information | `GameView.refresh`, `drawMap`, `TitleScreen.draw` | Low | Low: the game state itself is correct |
| The viewport is off by one at a floor edge | `Camera.origin` | Very low: edges and small floors are tested (`CameraTest`, #45) | Low |
| Saves, high scores or achievements fail to load at start-up | `HallsApp` | Low: the stores are tested (`SaveStoreTest`) | High: progress looks lost |
| `ReplayTool` prints a wrong report | `app/ReplayTool` | Low | Low: a developer tool |

None of these can corrupt a game: every state change goes through the session, and saves are
replayed from commands, not from the screen.

## Mitigation

- **Keep the UI thin.** New rules go into the engine with tests. Code review rejects game logic
  in a UI class.
- **Test the pure helpers.** `InputMapper` and `Camera.origin` do not need a running toolkit
  (`KeyCode` is a plain enum), so they are unit tested like engine code (#45). They decide which
  command a key sends and what part of the floor is shown. `InputMapperTest` (73 cases) checks
  every key and typed symbol against the command's save token, and `CameraTest` (20) checks the
  view at the floor's edges and on floors smaller than the window. PIT kills 10 of 11 mutants; the
  survivor is equivalent (a floor exactly as wide as the view gives origin 0 either way).
- **Smoke test the game by hand** after a change that touches the engine or the UI. Start it with
  `./mvnw -q compile javafx:run -Dseed=42` and check:
  1. The title screen appears; New Game asks for a name and starts on the first floor.
  2. Moving (arrows, WASD, the keypad), waiting, searching, picking up and the stairs work.
  3. U, R and T, each followed by an item letter, use, drop and throw that item; Esc cancels.
  4. Help (? or F1, Tab between pages), the journal (J) and examine mode (L) open and close.
  5. In a shop, a letter buys, Tab switches to selling, and Esc leaves.
  6. Esc saves and quits to the title, and Continue restores the same game.

  The game was run this way after the #12/#13 refactors, and again for #9.
- **CI checks what it can.** The UI code is still compiled, analyzed by SpotBugs and PMD in every
  run, and included in the all-code coverage gate.

## Follow-up

- Done: #45 unit tested `InputMapper` and `Camera`, which lowered the risk in the first and fourth
  rows above.
- Splitting `GameView.keyPressed` into one method per mode would make it easier to read. Now that
  the key-to-command mapping is tested, that is the next step if the UI changes again.
