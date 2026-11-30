#!/usr/bin/env bash
# Génère les vidéos de test dans samples/videos/ (ignorées par git).
# Usage : scripts/make-test-videos.sh
set -euo pipefail

cd "$(dirname "$0")/.."
OUT=samples/videos
mkdir -p "$OUT"

command -v ffmpeg >/dev/null || { echo "ffmpeg introuvable : brew install ffmpeg" >&2; exit 1; }

echo "→ test.mp4 : 640x360, 25 fps, 5 s, SANS piste audio"
ffmpeg -v error -y -f lavfi -i testsrc2=size=640x360:rate=25 -t 5 \
  -c:v libx264 -pix_fmt yuv420p "$OUT/test.mp4"

echo "→ test-audio.mp4 : 640x360, 25 fps, 5 s, AVEC un bip 440 Hz"
ffmpeg -v error -y \
  -f lavfi -i testsrc2=size=640x360:rate=25 \
  -f lavfi -i sine=frequency=440:sample_rate=44100 \
  -t 5 -c:v libx264 -pix_fmt yuv420p -c:a aac \
  -shortest "$OUT/test-audio.mp4"

echo "→ test-long-720p.mp4 : 1280x720, 30 fps, 20 s, audio, fond sombre (proche de la vidéo de démo)"
ffmpeg -v error -y \
  -f lavfi -i "gradients=size=1280x720:rate=30:c0=0x05080f:c1=0x0b3040:speed=0.02" \
  -f lavfi -i "sine=frequency=220:sample_rate=44100,volume=0.3" \
  -t 20 -c:v libx264 -pix_fmt yuv420p -c:a aac \
  -shortest "$OUT/test-long-720p.mp4"

echo
for f in "$OUT"/*.mp4; do
  printf '%-32s ' "$f"
  ffprobe -v error -show_entries stream=codec_type -of csv=p=0 "$f" | tr '\n' ' '
  echo
done
