#!/usr/bin/env bash
# Export the nine square profile portraits and contact sheet; no Android integration.
set -euo pipefail
cd "$(dirname "$0")"
ids=(rin nana mio aya yuki kei sota jun mori)
mkdir -p portraits
for id in "${ids[@]}"; do
  read -r w h < <(identify -format '%w %h\n' "source/$id.png")
  [[ $w -eq $h && $w -ge 1024 ]] || { echo "Invalid source: $id ($w x $h)" >&2; exit 1; }
  convert "source/$id.png" -filter Point -resize 168x168! "portraits/$id.png"
  [[ $(identify -format '%wx%h' "portraits/$id.png") == 168x168 ]] || exit 1
done
files=()
for id in "${ids[@]}"; do files+=("portraits/$id.png"); done
montage "${files[@]}" -tile 3x3 -geometry +0+0 overview.png
[[ $(identify -format '%wx%h' overview.png) == 504x504 ]] || exit 1
echo 'PASS: 9 portraits, each 168x168; overview 504x504'
