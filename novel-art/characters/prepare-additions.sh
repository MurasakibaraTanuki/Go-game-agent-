#!/usr/bin/env bash
# Export stage-1 expressions and independent portraits without touching approved base images.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p emotions player-avatars portraits review
export_png() {
  local input=$1 output=$2 w h
  read -r w h < <(identify -format '%w %h\n' "$input")
  [[ $w -eq $h && $w -ge 1024 ]] || { echo "Invalid source: $input ($w x $h)" >&2; exit 1; }
  convert "$input" -filter Point -resize 168x168! "$output"
  [[ $(identify -format '%wx%h' "$output") == 168x168 ]]
}
ids=(rin nana mio aya yuki kei sota jun mori)
compare=()
for id in "${ids[@]}"; do
  export_png "source/emotions/$id-1.png" "emotions/$id-1.png"
  export_png "source/emotions/$id-2.png" "emotions/$id-2.png"
  compare+=("portraits/$id.png" "emotions/$id-1.png" "emotions/$id-2.png")
done
montage "${compare[@]}" -tile 3x9 -geometry +0+0 review/emotions-overview.png
for i in {0..2}; do
  montage "${compare[@]:$((i*9)):9}" -tile 3x3 -geometry +0+0 "review/emotions-$((i+1)).png"
done
secondary=(ono ono_with_husband midori)
second=()
for id in "${secondary[@]}"; do
  export_png "source/$id.png" "portraits/$id.png"
  second+=("portraits/$id.png")
done
montage "${second[@]}" -tile 3x1 -geometry +0+0 review/secondary-overview.png
players=()
for i in {1..8}; do
  export_png "source/player-avatars/avatar-$i.png" "player-avatars/avatar-$i.png"
  players+=("player-avatars/avatar-$i.png")
done
montage "${players[@]}" -tile 4x2 -geometry +0+0 review/player-overview.png
echo 'PASS: 18 expressions, 3 secondary portraits, 8 player avatars; all 168x168'
