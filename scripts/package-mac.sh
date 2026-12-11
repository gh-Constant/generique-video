#!/usr/bin/env bash
# Fabrique « Générique.app » : une vraie application macOS (son nom dans la barre de menus au lieu de « java »,
# son icône dans le Dock, lancement par double-clic). Voir docs/notions/interface-ergonomie.md.
#
#   scripts/package-mac.sh            → target/dist/Générique.app
#   open "target/dist/Générique.app"  → lance l'application
#
# Pourquoi ? Lancée par « mvn javafx:run », l'appli est le programme « java » : macOS affiche ce nom dans la
# barre de menus (l'option -Xdock:name ne change que le Dock). Le nom affiché vient du paquet .app (Info.plist).
# jpackage (fourni avec le JDK) fabrique ce paquet : il y met nos jars ET une copie réduite de Java (l'appli
# marche donc sans Java installé).
set -euo pipefail
cd "$(dirname "$0")/.."

echo "1/3 Compilation et copie des dépendances…"
mvn -q -DskipTests package dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/app-libs
cp target/generique-video-*.jar target/app-libs/
JAR=$(basename target/generique-video-*.jar)

echo "2/3 Fabrication du paquet (jpackage)…"
rm -rf target/dist
# --main-class Launcher : JavaFX est sur le classpath (pas en module), il faut une classe qui n'hérite pas
#   d'Application (voir Launcher.java).
# -Dgenerique.home : le Finder lance l'appli depuis « / » ; on lui donne le dossier du projet pour qu'elle
#   trouve voice/ (modèles et environnement de la voix clonée).
jpackage --type app-image \
  --name "Générique" \
  --app-version 1.0 \
  --vendor "BUT3 — programmation multimédia" \
  --input target/app-libs \
  --main-jar "$JAR" \
  --main-class fr.constant.generique.Launcher \
  --icon packaging/Generique.icns \
  --mac-package-identifier fr.constant.generique \
  --java-options "--enable-native-access=ALL-UNNAMED" \
  --java-options "-Dgenerique.home=$PWD" \
  --dest target/dist

echo "3/3 Terminé : target/dist/Générique.app"
echo "   Lancer :  open \"target/dist/Générique.app\""
echo "   Installer : glisser l'application dans /Applications"
