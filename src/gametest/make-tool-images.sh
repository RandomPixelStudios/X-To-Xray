#!/bin/sh
# Turns the raw 1280x720 pictures of ToolImagesClientTest into the images of the list in the config screen.
# usage: make-tool-images.sh <raw folder> <textures/gui/tools folder>
set -e
raw=$1; out=$2
pal='scale=512:288:flags=lanczos,split[a][b];[a]palettegen=max_colors=256:reserve_transparent=0[p];[b][p]paletteuse=dither=sierra2_4a'
crop() { # name w h x y
  ffmpeg -v error -y -i "$raw/$1.png" -filter_complex "crop=$2:$3:$4:$5,$pal" "$out/$1.png"
}
for n in ore_compass tunnel_planner depth_profile missed_ores mining_quests inventory_hud lava_finder info_hud mining_stats ore_finder death_point health_warning; do
  crop $n 1280 720 0 0
done
crop item_finder 1024 576 100 100
crop mob_health 1024 576 128 0
crop vein_scanner 1024 576 128 0
crop creeper_alert 896 504 192 180
crop storage_finder 800 450 300 170
crop mob_radar 896 504 370 200
crop bug_report 1024 576 128 100
# before | after
ffmpeg -v error -y -i "$raw/xray-off.png" -i "$raw/xray-on.png" -filter_complex \
  "[0]crop=640:720:0:0[l];[1]crop=640:720:640:0[r];[l][r]hstack,drawbox=637:0:6:720:white:fill,$pal" "$out/xray.png"
ffmpeg -v error -y -i "$raw/fullbright-off.png" -i "$raw/fullbright-on.png" -filter_complex \
  "[0]crop=640:720:0:0[l];[1]crop=640:720:640:0[r];[l][r]hstack,drawbox=637:0:6:720:white:fill,$pal" "$out/fullbright.png"
for f in "$out"/*.png; do echo '{ "texture": { "blur": true, "clamp": true } }' > "$f.mcmeta"; done
