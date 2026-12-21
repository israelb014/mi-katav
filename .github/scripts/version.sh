#!/usr/bin/env bash
# Next version from the last v* tag: first release 1.0.0, then patch +1 on every push
# ("[minor]" / "[major]" in a commit subject bumps those instead).
set -euo pipefail
last=$(git tag -l 'v[0-9]*' --sort=-v:refname | head -1 || true)
if [ -z "$last" ]; then
  next="1.0.0"; range="HEAD"
else
  range="$last..HEAD"
  IFS=. read -r ma mi pa <<<"${last#v}"
  subjects=$(git log --format=%s "$range" || true)
  if grep -qi '\[major\]' <<<"$subjects"; then next="$((ma+1)).0.0"
  elif grep -qi '\[minor\]' <<<"$subjects"; then next="$ma.$((mi+1)).0"
  else next="$ma.$mi.$((pa+1))"; fi
fi
IFS=. read -r a b c <<<"$next"
code=$((a*10000 + b*100 + c))
notes=$(git log --format='- %s' "$range" --no-merges | head -30 || true)
[ -z "$notes" ] && notes="- עדכון"
echo "version=$next" >> "$GITHUB_OUTPUT"
echo "code=$code" >> "$GITHUB_OUTPUT"
{ echo "notes<<__EOF__"; echo "$notes"; echo "__EOF__"; } >> "$GITHUB_OUTPUT"
echo "Next version: $next (code $code, last: ${last:-none})"
