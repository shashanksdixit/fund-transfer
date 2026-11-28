#!/usr/bin/env bash
# Contract checks: the single source for linting and diffing the OpenAPI contract.
#   1. Spectral on the repository file with .spectral.yaml (errors are fatal).
#   2. oasdiff "breaking" and "changelog" against a base git ref
#      (default: git merge-base HEAD main), using a temporary copy outside the repository.
#      ERR/WARN are counted from "oasdiff breaking --format json" (level 3 = ERR, 2 = WARN), not from its text.
#
# Usage: scripts/check-contract.sh [--strict] [<base-ref>]
#   --strict    an oasdiff ERR is fatal too (exit 2)
#   <base-ref>  any git ref or commit to diff against (default: git merge-base HEAD main)
#
# Exit codes:
#   0  Spectral reports 0 errors (oasdiff findings, if any, are reported only)
#   1  Spectral reports errors (wins over 2; oasdiff still runs and reports)
#   2  --strict and oasdiff reports at least one ERR (Spectral clean)
#   3  usage or environment problem: unknown option, not a git repository, node, npx or oasdiff missing,
#      unknown base ref, contract or ruleset missing, or a tool failed without a result
#
# Runs in Git Bash on Windows and on Linux. No Docker.
# Tested with the oasdiff version in OASDIFF_TESTED (below); another version only prints a warning.

set -uo pipefail   # no -e: every step reports, then one exit code at the end

# Defined once, here.
CONTRACT=src/main/resources/openapi/fund-transfer-api.yaml
RULESET=.spectral.yaml
SPECTRAL_PKG=@stoplight/spectral-cli@6.17.1
OASDIFF_TESTED=1.40.0
README_INSTALL="README.md, section 3 'Quick start' > 'Prerequisites'"

usage() {
  sed -n '/^# Usage:/,/^#   <base-ref>/p' "$0" | sed 's/^# \{0,1\}//'
}

die() {   # die <message>: environment or usage problem
  echo "error: $1" >&2
  exit 3
}

# --- arguments -------------------------------------------------------------------------------------------------
strict=false
base_arg=""
for arg in "$@"; do
  case "$arg" in
    -h|--help) usage; exit 0 ;;
    --strict)  strict=true ;;
    -*)        echo "error: unknown option '$arg'" >&2; usage >&2; exit 3 ;;
    *)
      [ -n "$base_arg" ] && { echo "error: only one base ref allowed (got '$base_arg' and '$arg')" >&2; usage >&2; exit 3; }
      base_arg="$arg" ;;
  esac
done

# --- preflight (everything checked before the slow steps) ------------------------------------------------------
root=$(git rev-parse --show-toplevel 2>/dev/null) || die "not inside a git repository"
cd "$root" || die "cannot cd to repository root '$root'"

missing=()
command -v node    >/dev/null 2>&1 || missing+=("node (Node.js)")
command -v npx     >/dev/null 2>&1 || missing+=("npx (Node.js)")
command -v oasdiff >/dev/null 2>&1 || missing+=("oasdiff")
if [ ${#missing[@]} -gt 0 ]; then
  echo "error: missing tools:" >&2
  for m in "${missing[@]}"; do echo "  - $m" >&2; done
  echo "Install them as described in $README_INSTALL." >&2
  exit 3
fi

oasdiff_version=$(oasdiff --version 2>/dev/null | grep -oE '[0-9]+\.[0-9]+\.[0-9]+' | head -n 1)
if [ "$oasdiff_version" != "$OASDIFF_TESTED" ]; then
  echo "warning: oasdiff ${oasdiff_version:-(unknown version)} found, this script is tested with $OASDIFF_TESTED;" >&2
  echo "         install that version as described in $README_INSTALL." >&2
fi

[ -f "$CONTRACT" ] || die "contract not found: $CONTRACT"
[ -f "$RULESET" ]  || die "ruleset not found: $RULESET"

if [ -n "$base_arg" ]; then
  base_label="$base_arg"
  base_sha=$(git rev-parse --verify --quiet "${base_arg}^{commit}") \
    || die "base ref '$base_arg' is not a commit in this repository"
else
  base_label="merge-base HEAD main"
  base_sha=$(git merge-base HEAD main 2>/dev/null) \
    || die "cannot compute 'git merge-base HEAD main' (is there a 'main' branch?); pass a base ref instead"
fi
base_short=$(git rev-parse --short "$base_sha")

contract_version() {   # info.version: the first two-space-indented "version:" line
  sed -n 's/^  version:[[:space:]]*//p' | head -n 1 | tr -d '\r"'"'"
}
work_version=$(contract_version < "$CONTRACT")

tmp=$(mktemp -d) || die "mktemp -d failed"
trap 'rm -rf "$tmp"' EXIT

have_base=true
if git cat-file -e "$base_sha:$CONTRACT" 2>/dev/null; then
  git show "$base_sha:$CONTRACT" > "$tmp/base.yaml" || die "cannot read $CONTRACT at $base_short"
  base_version=$(contract_version < "$tmp/base.yaml")
else
  have_base=false
  base_version="none"
fi

# --- Spectral --------------------------------------------------------------------------------------------------
# spectral_lint <dir> <json>: lints $CONTRACT with $RULESET as found under <dir>; prints the stylish report and
# writes the JSON report (an array of results, "severity" 0 = error, 1 = warning) to <json>.
spectral_lint() {
  (cd "$1" && npx -y "$SPECTRAL_PKG" lint "$CONTRACT" --ruleset "$RULESET" -f stylish -f json --output.json "$2" 2>&1)
}

# per_rule <json> [<base-json>]: one line per rule with warnings or errors, "<severity> <rule> <base> -> <now>".
per_rule() {
  node -e '
    const fs = require("fs");
    const read = (f) => { const a = JSON.parse(fs.readFileSync(f, "utf8")); if (!Array.isArray(a)) throw new Error(f + ": not a JSON array"); return a; };
    const tally = (results) => { const m = new Map(); for (const r of results) if (r.severity <= 1) { const k = (r.severity === 0 ? "error" : "warn") + " " + r.code; m.set(k, (m.get(k) || 0) + 1); } return m; };
    const now = tally(read(process.argv[1]));
    const base = process.argv[2] ? tally(read(process.argv[2])) : null;
    for (const k of [...new Set([...(base ? base.keys() : []), ...now.keys()])].sort())
      console.log(k + "  " + (base ? (base.get(k) || 0) : "n/a") + " -> " + (now.get(k) || 0));
  ' "$@"
}

# On the repository file, not a copy: the overrides in .spectral.yaml match the repository path.
echo "== Spectral ($SPECTRAL_PKG, $RULESET) =="
spectral_lint "$root" "$tmp/spectral.json"
spectral_rc=$?
[ -s "$tmp/spectral.json" ] || die "Spectral failed (exit $spectral_rc) without a result; see its output above"
counts=$(node -e '
  const a = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8"));
  if (!Array.isArray(a)) throw new Error("not a JSON array");
  console.log(a.filter((r) => r.severity === 0).length + " " + a.filter((r) => r.severity === 1).length);
' "$tmp/spectral.json" 2>&1) || die "cannot read the Spectral JSON report: $counts"
read -r spectral_errors spectral_warnings <<< "$counts"

# The same lint at the base (its own contract and ruleset, extracted outside the repository), for the per-rule
# comparison in the summary. Informational only: a base that cannot be linted is reported, never fatal.
base_lint="none"
if $have_base && git cat-file -e "$base_sha:$RULESET" 2>/dev/null; then
  mkdir -p "$tmp/base-tree/$(dirname "$CONTRACT")"
  cp "$tmp/base.yaml" "$tmp/base-tree/$CONTRACT"
  git show "$base_sha:$RULESET" > "$tmp/base-tree/$RULESET"
  spectral_lint "$tmp/base-tree" "$tmp/spectral-base.json" > /dev/null
  [ -s "$tmp/spectral-base.json" ] && base_lint="ok" || base_lint="failed"
fi
if [ "$base_lint" = "ok" ]; then
  per_rule_out=$(per_rule "$tmp/spectral.json" "$tmp/spectral-base.json" 2>&1)
else
  per_rule_out=$(per_rule "$tmp/spectral.json" 2>&1)
fi

# --- oasdiff ---------------------------------------------------------------------------------------------------
oas_err=0
oas_warn=0
if $have_base; then
  echo
  echo "== oasdiff breaking (base: $base_label $base_short, $base_version -> working tree $work_version) =="
  breaking_out=$(oasdiff breaking "$tmp/base.yaml" "$CONTRACT" 2>&1)
  breaking_rc=$?
  echo "$breaking_out"
  [ $breaking_rc -eq 0 ] || die "oasdiff breaking failed (exit $breaking_rc); see its output above"

  # Counts from the JSON report: an array of changes, each with "level" (3 = ERR, 2 = WARN, 1 = INFO); [] = none.
  oasdiff breaking "$tmp/base.yaml" "$CONTRACT" --format json > "$tmp/breaking.json" 2> "$tmp/breaking.err" \
    || die "oasdiff breaking --format json failed: $(cat "$tmp/breaking.err")"
  counts=$(node -e '
    const changes = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8"));
    if (!Array.isArray(changes)) throw new Error("not a JSON array");
    const count = (level) => changes.filter((c) => c.level === level).length;
    console.log(count(3) + " " + count(2));
  ' "$tmp/breaking.json" 2>&1) || die "cannot read the oasdiff JSON report: $counts"
  read -r oas_err oas_warn <<< "$counts"

  echo
  echo "== oasdiff changelog (base: $base_label $base_short) =="
  changelog_out=$(oasdiff changelog "$tmp/base.yaml" "$CONTRACT" 2>&1)
  changelog_rc=$?
  [ -n "$changelog_out" ] && echo "$changelog_out" || echo "(no changes)"
  [ $changelog_rc -eq 0 ] || die "oasdiff changelog failed (exit $changelog_rc); see its output above"

  if [ "$oas_err" -gt 0 ] && ! $strict; then
    echo
    echo "note: oasdiff ERR are reported, not fatal. Each must have an accepted decision recorded in"
    echo "      doc/api/changelog.md (--strict makes them fatal)."
  fi
else
  echo
  echo "== oasdiff skipped: no contract at base $base_label ($base_short) =="
fi

# --- result ----------------------------------------------------------------------------------------------------
rc=0
if [ "$spectral_errors" -gt 0 ]; then
  rc=1
elif $strict && [ "$oas_err" -gt 0 ]; then
  rc=2
fi

echo
echo "== Summary =="
echo "Spectral: $spectral_errors errors, $spectral_warnings warnings"
case "$base_lint" in
  ok)     echo "Spectral per rule (base -> working tree):" ;;
  failed) echo "Spectral per rule (base lint failed, working tree only):" ;;
  *)      echo "Spectral per rule (no ruleset at base, working tree only):" ;;
esac
if [ -n "$per_rule_out" ]; then echo "$per_rule_out" | sed 's/^/  /'; else echo "  (no findings)"; fi
if $have_base; then
  echo "oasdiff:  $oas_err ERR, $oas_warn WARN (breaking)"
else
  echo "oasdiff:  skipped (no contract at base)"
fi
echo "base:     $base_label $base_short ($base_version) -> working tree ($work_version)"
echo "mode:     $($strict && echo strict || echo default)"
echo "exit:     $rc"
exit $rc
