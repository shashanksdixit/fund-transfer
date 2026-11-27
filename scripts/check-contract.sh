#!/usr/bin/env bash
# Contract checks: the single source for linting and diffing the OpenAPI contract.
#   1. Spectral on the repository file with .spectral.yaml (errors are fatal).
#   2. oasdiff "breaking --fail-on ERR" and "changelog" against a base git ref
#      (default: git merge-base HEAD main), using a temporary copy outside the repository.
#
# Usage: scripts/check-contract.sh [--strict] [<base-ref>]
#   --strict    an oasdiff ERR is fatal too (exit 2)
#   <base-ref>  any git ref or commit to diff against (default: git merge-base HEAD main)
#
# Exit codes:
#   0  Spectral reports 0 errors (oasdiff findings, if any, are reported only)
#   1  Spectral reports errors (wins over 2; oasdiff still runs and reports)
#   2  --strict and oasdiff reports at least one ERR (Spectral clean)
#   3  usage or environment problem: unknown option, not a git repository, npx or oasdiff missing,
#      unknown base ref, contract or ruleset missing, or a tool failed without a result
#
# Runs in Git Bash on Windows and on Linux. No Docker.

set -uo pipefail   # no -e: every step reports, then one exit code at the end

# Defined once, here.
CONTRACT=src/main/resources/openapi/fund-transfer-api.yaml
RULESET=.spectral.yaml
SPECTRAL_PKG=@stoplight/spectral-cli@6.17.1
README_INSTALL="README.md, section 3 'Quick start' > 'Prerequisites'"

usage() {
  sed -n '7,9p' "$0" | sed 's/^# \{0,1\}//'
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
command -v npx     >/dev/null 2>&1 || missing+=("npx (Node.js)")
command -v oasdiff >/dev/null 2>&1 || missing+=("oasdiff")
if [ ${#missing[@]} -gt 0 ]; then
  echo "error: missing tools:" >&2
  for m in "${missing[@]}"; do echo "  - $m" >&2; done
  echo "Install them as described in $README_INSTALL." >&2
  exit 3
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
# On the repository file, not a copy: the overrides in .spectral.yaml match the repository path.
echo "== Spectral ($SPECTRAL_PKG, $RULESET) =="
spectral_out=$(npx -y "$SPECTRAL_PKG" lint "$CONTRACT" --ruleset "$RULESET" 2>&1)
spectral_rc=$?
echo "$spectral_out"

# Summary line, e.g. "✖ 9 problems (0 errors, 9 warnings, 0 infos, 0 hints)".
summary=$(echo "$spectral_out" | grep -E '[0-9]+ problems? \(' | tail -n 1)
if [ -n "$summary" ]; then
  spectral_errors=$(echo "$summary"   | grep -oE '[0-9]+ errors?'   | grep -oE '[0-9]+')
  spectral_warnings=$(echo "$summary" | grep -oE '[0-9]+ warnings?' | grep -oE '[0-9]+')
elif [ $spectral_rc -eq 0 ]; then
  # Without findings Spectral prints "No results with a severity of 'error' found!" and no summary line:
  # exit 0 without a summary line means 0 errors, 0 warnings.
  spectral_errors=0
  spectral_warnings=0
else
  die "Spectral failed (exit $spectral_rc) without a result; see its output above"
fi
spectral_errors=${spectral_errors:-0}
spectral_warnings=${spectral_warnings:-0}

# --- oasdiff ---------------------------------------------------------------------------------------------------
oas_err=0
oas_warn=0
if $have_base; then
  echo
  echo "== oasdiff breaking --fail-on ERR (base: $base_label $base_short, $base_version -> working tree $work_version) =="
  breaking_out=$(oasdiff breaking "$tmp/base.yaml" "$CONTRACT" --fail-on ERR 2>&1)
  breaking_rc=$?
  [ -n "$breaking_out" ] && echo "$breaking_out" || echo "(no breaking changes)"

  # Count line, e.g. "2 changes: 2 error, 0 warning, 0 info". No output means no breaking changes.
  counts=$(echo "$breaking_out" | grep -E '^[0-9]+ changes?: ' | head -n 1)
  if [ -n "$counts" ]; then
    oas_err=$(echo "$counts"  | grep -oE '[0-9]+ errors?'   | grep -oE '[0-9]+')
    oas_warn=$(echo "$counts" | grep -oE '[0-9]+ warnings?' | grep -oE '[0-9]+')
  elif [ $breaking_rc -ne 0 ]; then
    die "oasdiff breaking failed (exit $breaking_rc) without a result; see its output above"
  fi
  oas_err=${oas_err:-0}
  oas_warn=${oas_warn:-0}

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
if $have_base; then
  echo "oasdiff:  $oas_err ERR, $oas_warn WARN (breaking)"
else
  echo "oasdiff:  skipped (no contract at base)"
fi
echo "base:     $base_label $base_short ($base_version) -> working tree ($work_version)"
echo "mode:     $($strict && echo strict || echo default)"
echo "exit:     $rc"
exit $rc
