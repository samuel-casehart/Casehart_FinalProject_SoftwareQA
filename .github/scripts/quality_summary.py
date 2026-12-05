"""Summarize quality reports as Markdown and compare them with the baseline.

Used by the CI workflow to write the job summary. Each input is optional, so every job can report
the tools it ran:

    python3 .github/scripts/quality_summary.py \
        --surefire target/surefire-reports \
        --jacoco target/site/jacoco/jacoco.csv \
        --pit target/pit-reports/mutations.xml \
        --spotbugs target/spotbugsXml.xml \
        --baseline quality/baseline/metrics.json

Prints Markdown to stdout. Uses only the Python standard library.
"""

import argparse
import csv
import glob
import json
import os
import sys
import xml.etree.ElementTree as ET

# Packages excluded from the "non-UI" figures: JavaFX screens, audio and entry points.
UI_PACKAGES = (".ui", ".ui.audio", ".app")


def pct(covered, total):
    return 100.0 * covered / total if total else 0.0


def is_ui(package):
    return package.endswith(UI_PACKAGES)


def tests_summary(directory):
    totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    for path in glob.glob(os.path.join(directory, "TEST-*.xml")):
        root = ET.parse(path).getroot()
        for key in totals:
            totals[key] += int(root.get(key, 0))
    return totals


def jacoco_summary(path):
    sums = {}
    with open(path, newline="", encoding="utf-8") as handle:
        for row in csv.DictReader(handle):
            for scope in ("all", "non_ui") if not is_ui(row["PACKAGE"]) else ("all",):
                for counter in ("LINE", "BRANCH"):
                    covered, missed = sums.get((scope, counter), (0, 0))
                    sums[(scope, counter)] = (covered + int(row[counter + "_COVERED"]),
                                              missed + int(row[counter + "_MISSED"]))
    result = {}
    for (scope, counter), (covered, missed) in sums.items():
        suffix = "" if scope == "all" else "_non_ui"
        result[counter.lower() + "_coverage" + suffix] = pct(covered, covered + missed)
    return result


def pit_summary(path):
    statuses = {}
    for mutation in ET.parse(path).getroot().iter("mutation"):
        status = mutation.get("status")
        statuses[status] = statuses.get(status, 0) + 1
    total = sum(statuses.values())
    detected = statuses.get("KILLED", 0) + statuses.get("TIMED_OUT", 0) + statuses.get("MEMORY_ERROR", 0)
    no_coverage = statuses.get("NO_COVERAGE", 0)
    return {
        "mutants": total,
        "mutation_score": pct(detected, total),
        "test_strength": pct(detected, total - no_coverage),
        "mutants_survived": statuses.get("SURVIVED", 0),
        "mutants_no_coverage": no_coverage,
    }


def spotbugs_summary(path):
    bugs = ET.parse(path).getroot().findall("BugInstance")
    by_type = {}
    for bug in bugs:
        by_type[bug.get("type")] = by_type.get(bug.get("type"), 0) + 1
    return {
        "spotbugs_total": len(bugs),
        "spotbugs_high": sum(1 for bug in bugs if bug.get("priority") == "1"),
        "by_type": by_type,
    }


def delta(now, before, higher_is_better=True, percent=True):
    if before is None:
        return ""
    diff = now - before
    if abs(diff) < 0.05:
        return "no change"
    better = diff > 0 if higher_is_better else diff < 0
    unit = " pts" if percent else ""
    return f"{'+' if diff > 0 else ''}{diff:.1f}{unit} {'✅' if better else '⚠️'}"


def row(label, now, base, key, higher_is_better=True, percent=True):
    before = base.get(key)
    fmt = (lambda v: f"{v:.1f}%") if percent else (lambda v: f"{v:,.0f}")
    before_text = fmt(before) if before is not None else "–"
    return f"| {label} | {before_text} | **{fmt(now)}** | {delta(now, before, higher_is_better, percent)} |"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--surefire")
    parser.add_argument("--jacoco")
    parser.add_argument("--pit")
    parser.add_argument("--spotbugs")
    parser.add_argument("--baseline")
    parser.add_argument("--title", default="Quality report")
    parser.add_argument("--fail-on-spotbugs-high", action="store_true",
                        help="exit with status 1 if SpotBugs reports any high-priority finding")
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")
    exit_code = 0

    base = {}
    if args.baseline and os.path.exists(args.baseline):
        with open(args.baseline, encoding="utf-8") as handle:
            base = json.load(handle)

    lines = [f"## {args.title}", "", "| Metric | Baseline | Now | Change |", "|---|---|---|---|"]
    notes = []

    if args.surefire and os.path.isdir(args.surefire):
        t = tests_summary(args.surefire)
        lines.append(row("Tests", t["tests"], base, "tests", percent=False))
        lines.append(f"| Failures / errors / skipped | – | {t['failures']} / {t['errors']} / {t['skipped']} | |")
    if args.jacoco and os.path.exists(args.jacoco):
        j = jacoco_summary(args.jacoco)
        lines.append(row("Line coverage", j["line_coverage"], base, "line_coverage"))
        lines.append(row("Branch coverage", j["branch_coverage"], base, "branch_coverage"))
        lines.append(row("Line coverage (excl. UI)", j["line_coverage_non_ui"], base, "line_coverage_non_ui"))
        lines.append(row("Branch coverage (excl. UI)", j["branch_coverage_non_ui"], base, "branch_coverage_non_ui"))
    if args.pit and os.path.exists(args.pit):
        p = pit_summary(args.pit)
        lines.append(row("Mutation score", p["mutation_score"], base, "mutation_score"))
        lines.append(row("Test strength", p["test_strength"], base, "test_strength"))
        lines.append(row("Surviving mutants", p["mutants_survived"], base, "mutants_survived",
                         higher_is_better=False, percent=False))
        lines.append(row("Mutants with no coverage", p["mutants_no_coverage"], base, "mutants_no_coverage",
                         higher_is_better=False, percent=False))
    if args.spotbugs and os.path.exists(args.spotbugs):
        s = spotbugs_summary(args.spotbugs)
        lines.append(row("SpotBugs findings", s["spotbugs_total"], base, "spotbugs_total",
                         higher_is_better=False, percent=False))
        lines.append(row("SpotBugs high priority", s["spotbugs_high"], base, "spotbugs_high",
                         higher_is_better=False, percent=False))
        top = sorted(s["by_type"].items(), key=lambda item: -item[1])
        notes.append("SpotBugs by type: " + ", ".join(f"`{name}` {count}" for name, count in top))
        if args.fail_on_spotbugs_high and s["spotbugs_high"] > 0:
            notes.append(f"**Failed:** {s['spotbugs_high']} high-priority SpotBugs finding(s).")
            exit_code = 1

    if len(lines) == 4:
        lines.append("| (no reports found) | | | |")
    lines.append("")
    lines.extend(notes)
    print("\n".join(lines))
    return exit_code


if __name__ == "__main__":
    sys.exit(main())
