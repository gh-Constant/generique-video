#!/usr/bin/env bash
# Rejoue les jeux d'essai de docs/tests.md (T1–T8, E1–E4) et affiche ce qui a été réellement obtenu.
# Usage : scripts/jeux-essai.sh            (après scripts/make-test-videos.sh)
# Sorties dans out/essais/ (ignoré par git). T7 utilise demo-video-out-2.mp4 s'il est présent.
set -uo pipefail   # pas de -e : un essai d'erreur DOIT échouer, on veut continuer après
export LC_NUMERIC=C  # printf en français attend « 1,5 » : point décimal (LC_ALL=C casserait les accents de Java)

cd "$(dirname "$0")/.."
OUT=out/essais
mkdir -p "$OUT"
V=samples/videos
C=samples/credits

echo "Compilation…"
mvn -q compile dependency:build-classpath -Dmdep.outputFile="$OUT/cp.txt" >/dev/null || exit 1
CP="target/classes:$(cat "$OUT/cp.txt")"

# Lance la CLI ; garde la sortie (progression filtrée) dans $OUT/<id>.log et mesure le temps.
cli() {
  local id=$1; shift
  local start end
  start=$(date +%s.%N 2>/dev/null || date +%s)
  java --enable-native-access=ALL-UNNAMED -Djava.awt.headless=true -cp "$CP" fr.constant.generique.CliMain "$@" \
    2>&1 | tr '\r' '\n' | grep -av "AVF: waiting\|^Incrustation \|^Synthèse vocale " > "$OUT/$id.log"
  end=$(date +%s.%N 2>/dev/null || date +%s)
  TIME=$(echo "$end - $start" | bc)
}

# Résumé d'une vidéo : codecs, nombre d'images, cadence, durée
resume() {
  local f=$1
  [ -f "$f" ] || { echo "PAS DE FICHIER"; return; }
  local codecs frames fps dur
  codecs=$(ffprobe -v error -show_entries stream=codec_name -of csv=p=0 "$f" | paste -sd+ -)
  frames=$(ffprobe -v error -select_streams v:0 -count_frames -show_entries stream=nb_read_frames -of csv=p=0 "$f")
  fps=$(ffprobe -v error -select_streams v:0 -show_entries stream=r_frame_rate -of csv=p=0 "$f")
  dur=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$f")
  printf "%s, %s images, %s fps, %.2f s" "$codecs" "$frames" "$fps" "$dur"
}

avert() { grep -a "⚠" "$OUT/$1.log" | sed 's/^⚠ //' | paste -sd'|' -; }
erreur() { grep -a "^Erreur" "$OUT/$1.log" | head -1; }

echo
echo "== Tests fonctionnels (id | temps | résultat ffprobe | avertissements)"
essai_r() {  # id, vidéo, texte, sortie, options...
  local id=$1 video=$2 texte=$3 out=$4; shift 4
  rm -f "$out"
  cli "$id" render "$video" "$texte" "$out" "$@"
  printf "%s | %.1f s | %s | %s %s\n" "$id" "$TIME" "$(resume "$out")" "$(avert "$id")" "$(erreur "$id")"
}
essai_r T1 $V/test.mp4          $C/generique-court.txt "$OUT/t1.mp4" --straight --no-audio --speed 300
essai_r T2 $V/test-long-720p.mp4 $C/generique-long.txt  "$OUT/t2.mp4" --straight --speed 160
essai_r T3 $V/test-long-720p.mp4 $C/generique-long.txt  "$OUT/t3.mp4" --perspective --speed 160
essai_r T4 $V/test-audio.mp4    $C/generique-court.txt "$OUT/t4.mp4" --perspective --speed 300
essai_r T5 $V/test.mp4          $C/generique-court.txt "$OUT/t5.mp4" --straight --speed 300
essai_r T6 $V/test.mp4          $C/generique-long.txt  "$OUT/t6.mp4" --straight --no-audio
if [ -f demo-video-out-2.mp4 ]; then
  essai_r T7 demo-video-out-2.mp4 $C/generique-accents.txt "$OUT/t7.mp4" --perspective --speed 80
else
  echo "T7 | ignoré : demo-video-out-2.mp4 absent"
fi
if [ "$(uname)" = Darwin ]; then
  essai_r T8 $V/test-long-720p.mp4 $C/generique-court.txt "$OUT/t8.mp4" --perspective --speed 60 --narration say
else
  essai_r T8 $V/test-long-720p.mp4 $C/generique-court.txt "$OUT/t8.mp4" --perspective --speed 60 --narration test
fi

echo
echo "== Tests d'erreur (id | message obtenu)"
printf 'Ceci n est pas une video' > "$OUT/faux.mp4"
: > "$OUT/vide.txt"
cli E1 render "$V/absente.mp4" $C/generique-court.txt "$OUT/e1.mp4";     echo "E1 | $(erreur E1)"
cli E2 render "$OUT/faux.mp4" $C/generique-court.txt "$OUT/e2.mp4";      echo "E2 | $(erreur E2)"
cli E3 render $V/test.mp4 "$OUT/vide.txt" "$OUT/e3.mp4";                 echo "E3 | $(erreur E3)"
cli E4 render $V/test.mp4 $C/generique-court.txt /System/interdit/e4.mp4; echo "E4 | $(erreur E4)"
echo "E5 / E6 : voir les tests JUnit (VideoProcessorAudioTest, VoiceEnginesTest) et l'IHM (DevRun --cancel-mid)."
