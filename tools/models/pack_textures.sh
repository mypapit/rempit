#!/usr/bin/env bash
# Repack the transparent Blender previews, keeping an eight-pixel gutter between rows.
set -eu
cd "$(dirname "$0")/../../app/src/main/assets/data"
convert selector/{kapcai_125,sport_250,superbike_1000}.png -resize 480x264 \
    -background none -gravity center -extent 480x272 -append -strip PNG32:selector/bikes.png
