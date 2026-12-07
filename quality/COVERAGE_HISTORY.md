# Coverage History

Test, coverage and mutation figures after each change that adds tests or code, so progress against
the [baseline](baseline/) can be shown over time. The defects behind these changes are in
[`ISSUE_LOG.md`](ISSUE_LOG.md).

**Add a row** when a branch with test or code changes is ready to merge, measured on that branch:

```bash
./mvnw clean verify                                  # tests + JaCoCo
./mvnw org.pitest:pitest-maven:mutationCoverage      # PIT
python .github/scripts/quality_summary.py --surefire target/surefire-reports \
    --jacoco target/site/jacoco/jacoco.csv --pit target/pit-reports/mutations.xml \
    --baseline quality/baseline/metrics.json
```

CI prints the same comparison in each run's job summary, but those runs expire, so this file is the
permanent record. "Excl. UI" leaves out the `ui`, `ui.audio` and `app` packages; [`UI_COVERAGE_DECISION.md`](UI_COVERAGE_DECISION.md)
explains why (#19).

| Date | Commit | Change | Tests | Line | Branch | Line excl. UI | Branch excl. UI | Mutation score | Test strength |
|---|---|---|---|---|---|---|---|---|---|
| 2026-12-02 | 8b82ef6 | Baseline (starter code) | 14 | 30.5% | 20.6% | 40.3% | 25.4% | 8.5% | 39.6% |
| 2026-12-05 | 6f27dd9 | #1 determinism suite | 64 (2 skipped) | 55.4% | 50.8% | 73.3% | 62.7% | 9.9%* | 35.2%* |
| 2026-12-05 | b1ba086 | #2 fix: record stunned turns | 64 | 55.5% | 50.8% | 73.3% | 62.7% | 10.2%* | 36.4%* |
| 2026-12-05 | 81f7c31 | #3 fix: shop charges only when the item fits | 77 | 55.7% | 51.1% | 73.6% | 63.0% | 11.3%* | 39.1%* |
| 2026-12-05 | a2dcae8 | #4 fix: guardians seal trapdoors | 83 | 55.9% | 51.5% | 73.9% | 63.6% | 13.2%* | 41.5%* |
| 2026-12-05 | c3818cf | #5 fix: shields stop on-hit effects | 104 | 56.1% | 51.9% | 74.1% | 64.0% | 14.1%* | 43.5%* |
| 2026-12-06 | 5c1c693 | #6 fix: quest items counted by quantity | 110 | 56.4% | 52.1% | 74.5% | 64.3% | 14.7%* | 44.8%* |
| 2026-12-06 | 01116b1 | #8 feature: throwable potions | 157 | 57.6% | 54.1% | 76.0% | 66.6% | 16.9%* | 46.6%* |
| 2026-12-06 | 6ec35ec | #7 characterization tests; gate raised to 60% / 55% | 378 | 64.0% | 61.0% | 84.5% | 75.2% | 27.6%* | 62.6%* |
| 2026-12-06 | 9b902b9 | #13 refactor: five pieces moved out of `GameSession`, with tests | 418 | 65.0% | 62.0% | 85.5% | 76.3% | 30.1%* | 66.0%* |
| 2026-12-06 | 7ca20f3 | #10 tests for `MonsterAi` | 467 | 65.3% | 62.5% | 85.9% | 77.0% | 33.2%* | 70.1%* |
| 2026-12-06 | 4004244 | #31 fix: a recovered monster hunts the player it sees | 469 | 65.3% | 62.6% | 85.9% | 77.0% | 33.2%* | 70.2%* |
| 2026-12-06 | 88874d0 | #32 fix: monster attacks on Doc are signalled | 471 | 65.3% | 62.6% | 85.9% | 77.1% | 33.2%* | 70.2%* |
| 2026-12-06 | a8fa1e8 | #11 generation tests: exact values, golden master, properties | 634 | 65.8% | 64.7% | 86.5% | 79.7% | 40.3%* | 82.1%* |
| 2026-12-06 | 441b278 | #35 floor population tests: exact values, golden master, properties | 741 | 66.9% | 66.1% | 88.0% | 81.4% | 45.0%* | 85.4%* |
| 2026-12-06 | c41cc3a | #12 hand-drawn layouts made unmodifiable; layout golden master | 745 | 66.9% | 66.1% | 88.0% | 81.4% | 45.0%* | 85.5%* |
| 2026-12-06 | 45274cc | #14 four most complex methods split; `MoveCommandTest` | 775 | 67.3% | 66.8% | 88.5% | 82.3% | 46.2%* | 86.2%* |
| 2026-12-06 | 8b4b7db | #15 engine duplication removed; `WandZapperTest`, `DropCommandTest` | 794 | 68.0% | 67.6% | 89.4% | 83.3% | 46.9%* | 86.7%* |
| 2026-12-06 | 5ae532c | #9 Easter egg: the Dehlinger name, test-first | 821 | 68.0% | 67.7% | 89.4% | 83.4% | 47.1%* | 86.9%* |
| 2026-12-06 | b6a86e5 | #17 `CommandCodec` checks for a missing argument; `CommandCodecTest` | 879 | 68.2% | 67.9% | 89.6% | 83.6% | 47.3%* | 87.0%* |
| 2026-12-06 | 3f2e67d | #18 SpotBugs triage: 20 classes made final, 19 findings excluded with reasons, CI gate | 879 | 68.2% | 67.9% | 89.6% | 83.6% | 47.3%* | 87.0%* |
| 2026-12-06 | 8836367 | Phase 8 final reassessment, measured on `main` after #19 (PIT with `-Dthreads=4`, as at the baseline) | 879 | 68.2% | 67.9% | 89.6% | 83.6% | 47.3%* | 87.0%* |
| 2026-12-06 | fddb826 | #39 fix: a confused stumble into a character takes the turn without moving | 881 | 68.2% | 68.0% | 89.7% | 83.8% | 47.4%* | 87.0%* |
| 2026-12-07 | 6540206 | #45 `InputMapperTest`, `CameraTest`: the pure UI helpers | 974 | 68.7% | 68.7% | 89.7% | 83.8% | 47.6%* | 87.0%* |

\* Measured with the light determinism suite that PIT uses (2 seeds, 300 actions; see
`DeterminismTest.LIGHT`). The determinism tests run a lot of code but only compare the game with
itself, so most mutants change both runs the same way and survive. That is why coverage rose much more
than the mutation score, and why test strength dropped: more code is covered without being checked
against expected values. Phases 2 and 4 (#7, #10, #11) add the exact-value tests that raise it.
