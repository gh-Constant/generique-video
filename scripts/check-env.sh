#!/usr/bin/env bash
# Vérifie que les outils nécessaires sont installés.
# Usage : scripts/check-env.sh [--voice]
set -uo pipefail

ok=0
check() { # check <nom> <commande> <conseil d'installation>
  if command -v "$2" >/dev/null 2>&1; then
    printf '  \033[32m✔\033[0m %-10s %s\n' "$1" "$("$2" ${4:---version} 2>&1 | head -1)"
  else
    printf '  \033[31m✘\033[0m %-10s introuvable → %s\n' "$1" "$3"; ok=1
  fi
}

echo "Outils obligatoires :"
check java    java    "brew install openjdk (JDK 23+ requis par JavaFX 25)"   -version
check maven   mvn     "brew install maven"
check ffmpeg  ffmpeg  "brew install ffmpeg"       -version
check ffprobe ffprobe "brew install ffmpeg"       -version

if [[ "${1:-}" == "--voice" ]]; then
  echo "Voix IA (étape 12) :"
  check python3 python3 "brew install python@3.11"
  check piper   piper   "voir docs/12-voix-ia.md (optionnel)"
  check say     say     "macOS uniquement (repli)" -v ?
  if [[ -x voice/.venv/bin/python ]]; then
    printf '  \033[32m✔\033[0m %-10s voice/.venv présent\n' venv
  else
    printf '  \033[33m•\033[0m %-10s voice/.venv absent → voir voice/README.md\n' venv
  fi
fi

exit $ok
