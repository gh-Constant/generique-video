# Idées en plus

Pistes au-delà du sujet, classées par effort (⭐ à ⭐⭐⭐). À piocher si le temps le permet, ou à citer
à l'oral comme « améliorations envisagées ».

## Rendu et image (OpenCV)
- ⭐ **Contour / ombre portée du texte** — dessiner le texte en noir décalé de 2 px avant le texte en couleur
  (Java2D), ou dilater l'alpha (`Imgproc.dilate`) pour un contour : lisible sur n'importe quel fond.
- ⭐⭐ **Glow / lueur** — `Imgproc.GaussianBlur` sur une copie du calque, mélangée sous le texte net.
- ⭐⭐ **Contraste automatique** — moyenne de luminance de la zone sous le texte (`Core.mean` sur la ROI convertie
  en niveaux de gris) → choisir blanc ou noir, ou assombrir localement le fond.
- ⭐⭐ **Détection du meilleur moment de début** — repérer un fondu au noir (luminance moyenne qui chute) ou un
  changement de scène (différence d'histogrammes `Imgproc.calcHist` + `compareHist`) pour caler le générique.
- ⭐⭐⭐ **Intro « crawl » complète** — texte d'intro bleu « Il y a bien longtemps… », logo qui recule
  (`warpAffine` avec échelle décroissante), champ d'étoiles généré (points aléatoires + scintillement).
- ⭐⭐⭐ **Vraie caméra 3D** — projeter chaque ligne avec une matrice de projection (angle, distance focale)
  au lieu d'une homographie fixe : perspective réglable en degrés.

## Fichier de générique
- ⭐ **Balisage** — `# Titre`, `## Sous-titre`, `Rôle ........ Nom` sur deux colonnes, `---` séparateur.
- ⭐⭐ **Images** — `[img: logo.png]` pour insérer un logo dans le générique (dessiné avec `g.drawImage`).
- ⭐⭐ **Générique depuis un tableur** — import CSV (rôle;nom) → mise en page automatique.

## Audio
- ⭐ **Fondu sonore** de fin (`afade=t=out`) et musique de générique ajoutée (`amix`).
- ⭐⭐ **Sous-titres** SRT / WebVTT générés à partir du planning de narration (même timing que la voix).
- ⭐⭐ **Surlignage karaoké** de la ligne en cours de lecture (couleur différente pendant son clip).

## IA locale (sans réseau)
- ⭐⭐ **Traduction du générique** avec un LLM local (Ollama + un petit modèle) → générique bilingue + narration
  dans les deux langues.
- ⭐⭐ **Générer le générique** à partir d'une description (« court-métrage SF, 5 personnes ») avec un LLM local.
- ⭐⭐ **Transcription Whisper** (whisper.cpp) de la vidéo → sous-titres de toute la vidéo, ou détection d'un
  moment sans dialogue pour lancer le générique.
- ⭐⭐⭐ **Conversion de voix (RVC)** — appliquer ta voix sur la sortie d'un TTS rapide (Piper) : rapide + ta voix.

## Performance et architecture
- ⭐⭐ **Pipe direct vers ffmpeg** — au lieu de `VideoWriter`, écrire les octets BGR de chaque frame sur
  l'entrée standard de `ffmpeg -f rawvideo -pix_fmt bgr24 -s WxH -r fps -i - -i original.mp4 -map 0:v -map 1:a? -c:v libx264 ...` :
  H.264 garanti, son en une seule passe, plus de fichier temporaire.
- ⭐⭐ **Ne traiter que la fin** — copier le début de la vidéo sans ré-encodage (ffmpeg `-c copy` + concat) et ne
  rendre que les dernières secondes : rendu quasi instantané sur les longues vidéos.
- ⭐⭐⭐ **Pipeline multi-thread** — un thread lit, N threads incrustent, un thread écrit, reliés par des
  `BlockingQueue` (attention à garder l'ordre des frames).
- ⭐⭐ **Accélération matérielle** — `-c:v h264_videotoolbox` sur Mac.

## Interface
- ⭐ **Glisser-déposer** des fichiers sur la fenêtre (`setOnDragOver` / `setOnDragDropped`).
- ⭐⭐ **Aperçu en direct** — slider de temps + `ImageView` (voir étape 11.7).
- ⭐ **Thème sombre** (feuille CSS), raccourcis clavier, historique des derniers fichiers.
- ⭐⭐ **File d'attente** de rendus (plusieurs vidéos à la suite).

## Qualité
- ⭐⭐ **Tests de non-régression visuels** — comparer une frame rendue à une image de référence avec PSNR
  (`Core.PSNR`) : le test échoue si le rendu change par erreur.
- ⭐ **Mode batch CLI** documenté (`render` sur tout un dossier), utile pour les jeux d'essai.
- ⭐ **Jar exécutable** (`maven-shade-plugin` + `Launcher`) ou appli native avec `jpackage`.
