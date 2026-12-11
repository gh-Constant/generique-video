<img src="src/main/resources/fr/constant/generique/logo.png" alt="Logo" width="72">

# Générique vidéo 🎬

> *Que la programmation soit avec vous !*

Application Java qui prend une **vidéo** et un **fichier texte**, et produit une nouvelle vidéo où le texte
défile en **générique de fin** sur les dernières secondes — à plat ou **en perspective** façon *crawl* spatial —
en conservant la **bande son**. En bonus : une **voix IA locale** (clonée sur *ta* voix) peut lire le générique.

Projet du module *Programmation multimédia* (BUT Informatique, 3e année).

| Brique | Techno |
|---|---|
| Interface | JavaFX 25, [AtlantaFX + couleurs maison](docs/notions/atlantafx-themes.md) (clair/sombre), icônes Feather (Ikonli), [espace de travail de logiciel de création](docs/notions/interface-ergonomie.md) (panneaux, onglets lecteur/éditeur, vignettes, barre de menus) |
| Traitement d'image / vidéo | OpenCV 4.9 (`org.openpnp:opencv`) |
| Rendu du texte | Java2D (`BufferedImage`) |
| Audio (remux, mixage) | ffmpeg |
| Voix IA (option) | XTTS-v2 / F5-TTS / Piper, en local |

> 📘 **Tout comprendre en un document : [docs/DOSSIER-TECHNIQUE.md](docs/DOSSIER-TECHNIQUE.md)** — architecture,
> chaque étape expliquée, formules, méthodes OpenCV, tests, découvertes des essais, limites, questions d'oral.

## Prérequis

- JDK 23+ (JavaFX 25 l'exige ; JDK 25 LTS ou 26 conseillé) et Maven : `brew install openjdk maven`
- ffmpeg : `brew install ffmpeg`
- Vérifier : `scripts/check-env.sh`

## Commandes

```bash
scripts/make-test-videos.sh          # génère samples/videos/*.mp4 (non commitées)
mvn verify                           # compile + tests
mvn javafx:run                       # lance l'interface (thème : bouton soleil/lune ou menu Affichage)
scripts/package-mac.sh               # fabrique target/dist/Générique.app (vrai nom dans la barre de menus)
mvn -q compile exec:java -Dexec.args="info samples/videos/test.mp4"     # moteur en ligne de commande
mvn -q compile exec:java -Dexec.args="render samples/videos/test-long-720p.mp4 samples/credits/generique-court.txt out/rendu.mp4 --perspective"
mvn -q compile exec:java -Dexec.args="render samples/videos/test-long-720p.mp4 samples/credits/generique-court.txt out/voix.mp4 --narration say"
scripts/jeux-essai.sh                # rejoue tous les jeux d'essai (docs/tests.md)
```

## Organisation

```
docs/            ← COMMENCER ICI : docs/DOSSIER-TECHNIQUE.md (synthèse pour l'oral), docs/ROADMAP.md, docs/architecture.md
docs/notions/    fiches de cours courtes (Mat, VideoWriter, homographie, Task JavaFX, ffmpeg, TTS...)
src/main/java/fr/constant/generique/
  model/   réglages et données       io/      lecture du générique
  render/  défilement, texte, perspective, incrustation
  video/   boucle de traitement       audio/   ffmpeg (remux, narration)
  voice/   voix IA locale             ui/      interface JavaFX
samples/credits/ fichiers de générique de test
scripts/         génération des vidéos de test, vérification de l'environnement
voice/           script Python de synthèse vocale (étape 12)
```

## Avancement

Le détail de chaque étape est dans [`docs/ROADMAP.md`](docs/ROADMAP.md).

- [x] 00 — Setup du projet
- [x] 01 — Lire une vidéo
- [x] 02 — Lire le fichier de générique
- [x] 03 — Recopier une vidéo frame par frame
- [x] 04 — Calcul du défilement
- [x] 05 — Rendu du texte
- [x] 06 — Incrustation droite (premier rendu complet)
- [x] 07 — Effet de perspective
- [x] 08 — Bande son (ffmpeg)
- [x] 09 — Interface JavaFX
- [x] 10 — Gestion des erreurs
- [x] 11 — Options (couleur, police, fondu, formats, sauvegarde)
- [x] 12 — Voix IA locale
- [x] 13 — Tests et oral

## Licence

MIT. Les vidéos, échantillons de voix et modèles ne sont pas versionnés.
