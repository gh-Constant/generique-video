# Dossier technique — Générique vidéo

> Synthèse complète du projet pour réviser l'oral : **ce que fait l'application, comment, pourquoi ces choix,
> comment c'est testé, ce que les essais ont appris, et ce qui reste à faire.** Chaque partie renvoie à la fiche
> d'étape qui détaille le code (`docs/NN-*.md`, section « Solution expliquée ») et aux fiches de cours
> (`docs/notions/`).

## Sommaire
1. [Le projet en une minute](#1-le-projet-en-une-minute)
2. [Démonstration : les commandes](#2-démonstration--les-commandes)
3. [Architecture](#3-architecture)
4. [Le parcours d'un rendu, de bout en bout](#4-le-parcours-dun-rendu-de-bout-en-bout)
5. [Les étapes une par une](#5-les-étapes-une-par-une)
6. [Les formules à savoir refaire](#6-les-formules-à-savoir-refaire)
7. [Méthodes OpenCV utilisées](#7-méthodes-opencv-utilisées)
8. [Choix techniques et leurs justifications](#8-choix-techniques-et-leurs-justifications)
9. [Mémoire, threads et fichiers temporaires](#9-mémoire-threads-et-fichiers-temporaires)
10. [Tests et jeux d'essai](#10-tests-et-jeux-dessai)
11. [Ce que les essais ont appris (les bonnes histoires pour l'oral)](#11-ce-que-les-essais-ont-appris)
12. [Voix IA : éthique et droit](#12-voix-ia--éthique-et-droit)
13. [Limites et améliorations](#13-limites-et-améliorations)
14. [Questions de révision (avec réponses)](#14-questions-de-révision)
15. [Glossaire](#15-glossaire)
16. [Index des documents](#16-index-des-documents)

---

## 1. Le projet en une minute

**Entrée** : une vidéo + un fichier texte. **Sortie** : la même vidéo, avec le texte qui défile en générique de
fin sur les dernières secondes, **droit** ou **en perspective** (effet « crawl » spatial), **son d'origine
conservé**. Options : couleur, police, fondu vers le sombre, formats MP4/MOV/AVI/WebM/GIF, sauvegarde des réglages,
aperçu, annulation, et en bonus une **voix de synthèse locale** qui lit le générique pendant qu'il défile.

| Brique | Technologie | Rôle |
|---|---|---|
| Langage, build | Java 21 (compilé avec un JDK 23+), Maven | |
| Image et vidéo | OpenCV 4.9 (`org.openpnp:opencv`) | lire, déformer, mélanger, écrire les images |
| Texte | Java2D (`BufferedImage`, `Graphics2D`) | dessiner le générique avec de vraies polices |
| Son | ffmpeg / ffprobe (processus externes) | remettre le son, convertir, mixer la voix |
| Interface | JavaFX 25 + AtlantaFX | fenêtre, `Task` en arrière-plan, thèmes clair/sombre ([fiche](notions/atlantafx-themes.md)) |
| Voix | macOS `say`, script Python (XTTS-v2, F5-TTS), Piper | synthèse vocale locale |
| Tests | JUnit 5 (87 tests), script de jeux d'essai, CI GitHub Actions | |

Chiffres : 43 classes Java (≈ 4 150 lignes commentées), 1 500 lignes de tests, 14 fiches d'étape, 7 fiches de cours.
Un rendu 720p de 20 s prend ≈ 4 s : **5 fois plus vite que le temps réel**.

---

## 2. Démonstration : les commandes

```bash
scripts/make-test-videos.sh        # crée samples/videos/ (vidéos de test, jamais commitées)
mvn verify                         # compile + 87 tests
mvn javafx:run                     # l'interface
scripts/jeux-essai.sh              # rejoue tous les jeux d'essai et affiche les résultats mesurés
```

Ligne de commande (même moteur que l'interface) :
```bash
mvn -q compile exec:java -Dexec.args="info samples/videos/test.mp4"
mvn -q compile exec:java -Dexec.args="render samples/videos/test-long-720p.mp4 samples/credits/generique-long.txt out/rendu.mp4 --perspective --speed 160"
#   options : --straight --speed px/s --font px --no-audio --darken --color #RRGGBB --font-family nom
#             --narration say|test|xtts:ref.wav --accord      sortie .mp4 .mov .avi .webm .gif
```

Plan de démo conseillé : glisser la vidéo et le texte → l'aperçu apparaît tout seul → bouger la durée et cliquer
sur la frise → rendu en perspective avec son → ouvrir la vidéo → erreur volontaire (texte renommé en `.mp4`) →
annulation → narration `say` (garder `out/essais/` prêt hors-ligne).

![Interface : médias à gauche, onglets et frise au centre, réglages à droite](images/ihm-pro-sombre.png)

L'interface a été refaite pour l'ergonomie (aperçu toujours visible et recalculé tout seul, **durée** du générique
au lieu d'une vitesse en px/s pour qu'il ne puisse plus être coupé, frise multipiste, conseils en direct, export
dans une feuille à part, thème clair/sombre aux couleurs de Prior) :
voir [notions/interface-ergonomie.md](notions/interface-ergonomie.md).

---

## 3. Architecture

### Le principe
Une vidéo est une **suite d'images**. Pour chaque image : on calcule **où** doit être le générique à cet instant,
on le **dessine** dessus, on **écrit** l'image. Le texte est dessiné **une seule fois** dans un grand calque
transparent ; à chaque image on ne fait que le **déplacer** et le **mélanger**. ffmpeg remet ensuite le **son**.

### Les packages
```
fr.constant.generique
├── App, Launcher, CliMain, OpenCvLoader     points d'entrée (IHM, CLI), chargement d'OpenCV
├── model/     VideoInfo, CreditLine, CreditsText, RenderSettings (record immuable), CreditsMode
├── io/        CreditsReader                  lecture du .txt (UTF-8, titres #, lignes vides)
├── render/    ScrollCalculator               position en fonction du temps (Java pur)
│              TextRenderer, RenderedCredits  texte → image (Java2D)
│              ImageConverter                 BufferedImage ↔ Mat ↔ Image JavaFX
│              Compositor                     alpha blending
│              PerspectiveWarper              homographie + fondu
│              CreditsOverlay                 « tout ce qui est prêt d'avance » + apply(image, t)
├── video/     VideoProcessor                 chef d'orchestre ; ProgressListener (avancement, annulation)
├── audio/     FfmpegRunner, AudioRemuxer, NarrationMixer
├── voice/     VoiceEngine (+ Say, Clone, Piper), NarrationPlanner, NarrationPlan, SpokenLine, NarrationClip
├── ui/        MainView, Workspace, DockPanel, AppMenus, MediaCard, Thumbnails, PlayerTab, EditorTab,
│              Timeline, ExportSheet, AppTheme, RenderTask, Dialogs, Snapshot, DevRun
├── settings/  SettingsStore                  réglages en .properties
└── error/     GeneriqueException + 6 sous-classes
```

**Règle d'or** : le moteur (`video/`, `render/`, `audio/`, `voice/`) n'importe **jamais** JavaFX. L'interface lui
passe un `ProgressListener`. Conséquences : le moteur se teste en JUnit et en ligne de commande, et aucun risque de
toucher à la fenêtre depuis le mauvais thread.

### Le pipeline
```mermaid
flowchart TD
  subgraph Prep["Préparé UNE fois"]
    TXT[generique.txt] --> CR[CreditsReader] --> TR[TextRenderer Java2D] --> IC[ImageConverter] --> LAYER[calque BGRA]
    VIN[vidéo] --> PROBE[probe : w, h, fps, frames] --> SC[ScrollCalculator]
    PROBE --> PW[PerspectiveWarper : matrice 3×3]
  end
  subgraph Voix["Narration (option)"]
    TXT --> VE[VoiceEngine : un WAV par ligne] --> NP[NarrationPlanner : instants]
  end
  subgraph Boucle["Pour CHAQUE image"]
    READ[VideoCapture.read] --> T["t = index / fps"] --> DARK[assombrir ? convertTo] --> MODE{mode}
    MODE -- droit --> OV[Compositor.overlayAt]
    MODE -- perspective --> CP[copie dans le viewport] --> WARP[warpPerspective + fondu] --> BL[Compositor.blend]
    OV --> WRITE[VideoWriter.write]
    BL --> WRITE
  end
  LAYER --> OV
  LAYER --> CP
  WRITE --> TMP[vidéo muette temporaire] --> RMX[AudioRemuxer ffmpeg : son, cadence, format]
  VIN --> RMX
  RMX --> OUT[vidéo finale]
  NP --> MIX[NarrationMixer ffmpeg : adelay, amix, ducking]
  RMX -. si narration .-> MIX --> OUT
```

### Patrons et principes reconnaissables
| Où | Patron / principe | Intérêt |
|---|---|---|
| `VoiceEngine` + 3 implémentations | **Stratégie** | changer de moteur sans toucher au reste |
| `ProgressListener` | **Observateur** (callback) | le moteur informe sans connaître l'IHM |
| `RenderSettings` (record + `withXxx`) | **objet immuable** | partageable entre threads sans risque |
| `encode(…, FrameFilter)` | **fonction en paramètre** | une seule boucle pour la copie et le rendu |
| `CreditsOverlay`, `PerspectiveWarper` implémentent `AutoCloseable` | **try-with-resources** | `release()` garanti |
| `GeneriqueException` et ses sous-classes | **hiérarchie d'exceptions métier** | un message lisible par cas |

---

## 4. Le parcours d'un rendu, de bout en bout

`VideoProcessor.process(settings, progress)` :

1. **Refuser tout de suite ce qui ne peut pas marcher** : sortie = entrée ; générique absent, vide ou pas en UTF-8 ;
   vidéo illisible ; dossier de sortie impossible à créer ; format WebM/GIF ou son demandé sans ffmpeg ; narration sans
   moteur. *Tout est vérifié avant la première image, pas après 2 minutes de rendu.*
2. **Préparer** (`CreditsOverlay`) : rendre le texte une fois, calculer le défilement, la matrice de perspective.
   Prévenir si le générique sera coupé (« augmentez la vitesse à au moins 404 px/s »).
3. **Narration** (option) : synthèse de chaque ligne, puis calcul de l'instant de chaque phrase.
4. **Boucle** (`encode`) : `read → t = index/fps → apply(image, t) → write`, avec la progression et l'annulation
   vérifiée à chaque image. OpenCV écrit une vidéo **muette temporaire**.
5. **ffmpeg** (`AudioRemuxer`) : recopie le son d'origine sans le réencoder, corrige la cadence (29 → 29,97 fps sur
   Mac), convertit en WebM/GIF si demandé.
6. **Mixage de la voix** (option, `NarrationMixer`).
7. **`finally`** : suppression du dossier temporaire (vidéo muette, WAV, intermédiaire) **dans tous les cas** :
   succès, erreur, annulation.

---

## 5. Les étapes une par une

### 01 — Lire une vidéo ([fiche](01-lire-video.md))
`VideoCapture` + `isOpened()` + `get(CAP_PROP_*)` → record `VideoInfo(width, height, fps, frameCount)`.
- OpenCV **ne lève pas d'exception** : un fichier illisible donne `isOpened() == false`. On vérifie donc nous-mêmes
  l'existence du fichier pour un message précis.
- **Piège** : une image PNG renommée `.mp4` s'ouvre (`isOpened()` vrai, via le backend « séquence d'images ») mais
  avec une taille 0 → on refuse aussi largeur/hauteur ≤ 0.
- Le fps de la vidéo du sujet ressort à `29.969999313…` : valeur transportée en `float` 32 bits.
- `FRAME_COUNT` est **lu dans l'en-tête**, pas compté : c'est une estimation.

### 02 — Lire le générique ([fiche](02-lire-generique.md))
`Files.readAllLines(fichier, UTF_8)` : une ligne = une ligne du générique ; `#` = titre ; ligne vide = espacement ;
vides du début/fin retirés.
- On **précise toujours UTF-8** ; un fichier en Latin-1 provoque une `CharacterCodingException`, traduite en
  « n'est pas encodé en UTF-8, réenregistrez-le ».
- Le **BOM** (caractère invisible des éditeurs Windows) empêchait de reconnaître un `#` en 1re ligne : retiré.
- `strip()` plutôt que `trim()` : retire aussi les espaces Unicode ; **sauf l'espace insécable** U+00A0
  (exclu par `Character.isWhitespace`), remplacé d'abord par un espace normal (erreur trouvée en relecture).

### 03 — Recopier une vidéo ([fiche](03-recopier-video.md))
La boucle qui sert à tout le projet : `while (capture.read(frame)) { writer.write(frame); }`.
- On s'arrête sur **`read() == false`**, jamais sur `FRAME_COUNT`.
- **Un seul `Mat`** réutilisé (un `new Mat()` par image allouerait 2,7 Mo de mémoire native à chaque tour).
- Codec : `avc1` (H.264) puis `mp4v` pour le MP4 ; `MJPG` pour l'AVI. `isOpened()` du `VideoWriter` dit si le codec
  est disponible.
- `finally` : `release()` des deux, et suppression du fichier à moitié écrit en cas d'échec.
- **Grande découverte** : sur Mac, OpenCV (AVFoundation) écrit **29 fps au lieu de 29,97** (la vidéo dure 21,28 s
  au lieu de 20,59 s) ; en AVI il arrondit à 30. Corrigé à l'étape 08.

### 04 — Calcul du défilement ([fiche](04-defilement.md))
Classe **100 % Java pur**, donc la plus testée. Mouvement rectiligne uniforme dans le repère image (y vers le bas) :
`offsetY(t) = H − v·(t − tStart)`, avec `tStart = max(0, durée − (H + hTexte)/v)`.
- `isVisible` = chevauchement de deux intervalles `[haut, haut+hTexte[` et `[0, H[`.
- Validation dans le constructeur avec `!(v > 0)` : attrape aussi **NaN**, pour qui toute comparaison est fausse.
- `minimumSpeed()` et la fonction inverse `timeWhenAt()` (servira à la voix) ajoutées.
- `t = index / fps` et non une horloge : le rendu ne se fait pas en temps réel, il doit être **déterministe**.

### 05 — Rendu du texte ([fiche](05-rendu-texte.md))
Tout le générique dessiné **une fois** dans une `BufferedImage TYPE_4BYTE_ABGR` transparente, aussi large que la
vidéo : titres ×1,3, centrés, antialiasing, marges de 5 %.
- **Java2D** plutôt que `Imgproc.putText` (pas d'accents, polices « fil de fer ») ou `snapshot()` JavaFX (thread
  JavaFX obligatoire).
- On **mesure avant de dessiner** (`FontMetrics`) : hauteur totale, largeur de chaque ligne.
- Ligne trop large : réduite jusqu'à 75 %, sinon **coupée entre les mots** ; un mot seul trop long est réduit.
- Bug corrigé : `getFontMetrics` appelé après `dispose()`.
- Conversion vers OpenCV : octets **ABGR → BGRA** (`CV_8UC4`) en une boucle sur le tableau.
- Le centre de chaque ligne est noté (`lineCenterY`) : il servira à synchroniser la voix.

### 06 — Incrustation droite ([fiche](06-incrustation-droite.md))
`CreditsOverlay` prépare tout, puis `apply(image, t)` : seule la **bande visible** est traitée (`rowRange` des
lignes communes au calque et à l'image), puis **alpha blending** :
`résultat = (a·texte + (255 − a)·fond + 127) / 255` (le `+127` arrondit au lieu de tronquer).
- `rowRange` **partage** la mémoire : écrire dans la zone écrit dans l'image.
- Boucle sur un tableau d'octets, pixels `a = 0` sautés : rapide (600 images 720p en ≈ 4 s, Maven compris).
- Premier rendu complet en ligne de commande.

### 07 — Perspective ([fiche](07-perspective.md))
Homographie d'un rectangle vers un **trapèze** : les 2 coins du bas restent en place (le texte entre à taille
normale), les 2 coins du haut se rapprochent du centre (largeur du haut = 35 %).
`getPerspectiveTransform` (4 paires de points, 8 inconnues) **une fois**, puis `warpPerspective` à chaque image
(interpolation bilinéaire, bord transparent), puis **fondu** : l'alpha du quart supérieur décroît jusqu'à 0.
- Le texte paraît **ralentir** en montant : l'homographie tasse le haut.
- Le bord du trapèze a un alpha intermédiaire (≈ 104) à cause de l'interpolation : c'est un lissage voulu.

![Avant / après perspective](images/etape07-avant-apres.png)

### 08 — Bande son ([fiche](08-bande-son.md))
OpenCV ne gère **pas le son**. ffmpeg recopie la piste de l'original :
```
ffmpeg -y [-itsscale 0.967633] -i muette.mp4 -i original.mp4 -map 0:v:0 -map 1:a? -c:v copy -c:a copy -movflags +faststart sortie.mp4
```
- **Remux** (`-c copy`) : on change d'emballage sans décoder → instantané, sans perte.
- `-map 1:a?` : le `?` rend le son optionnel (vidéo sans son → pas d'erreur, avertissement à l'utilisateur).
- `-itsscale` corrige la cadence écrite par OpenCV : résultat **617 images à 30000/1001 fps, 20,587 s**, identique
  à l'original.
- **Pas de `-shortest`** (pourtant dans le sujet) : il faisait perdre la dernière image (616 au lieu de 617).
- `FfmpegRunner` : arguments en **liste** (pas de shell, chemins avec espaces OK), sortie **lue en continu** (sinon
  blocage du tuyau plein), recherche de ffmpeg dans le PATH puis `/opt/homebrew/bin`…
- AVFoundation **refuse d'écrire dans un fichier existant** : vidéo temporaire dans un dossier temporaire.

### 09 — Interface JavaFX ([fiche](09-interface-javafx.md))
`GridPane` de contrôles ; le rendu tourne dans une **`Task<Path>`** sur un thread séparé.
- `call()` (thread de fond) ne touche jamais aux contrôles ; `updateProgress`/`updateMessage` et
  `setOnSucceeded/Failed/Cancelled` font le lien avec le thread JavaFX ; `Platform.runLater` pour les avertissements.
- **Liaisons** : barre ↔ `progressProperty`, formulaire grisé ↔ `runningProperty`, « Lancer » grisé tant qu'un
  fichier manque **ou** qu'un rendu tourne (bug vu sur une capture et corrigé).
- Annuler : `task.cancel()` ; le moteur teste `isCancelled()` à chaque image et lève `RenduAnnuleException`.
- Progression `-1` = barre indéterminée pendant ffmpeg.

### 10 — Erreurs et messages ([fiche](10-erreurs.md))
Trois niveaux : **validation** dans l'IHM avant de lancer → **vérifications** du moteur avant la boucle →
**exceptions** traduites en messages. Hiérarchie **vérifiée** (`extends Exception`) : `FichierIntrouvable`,
`VideoIllisible`, `CodecIndisponible`, `SortieImpossible`, `Ffmpeg`, `RenduAnnule`. Chaque message dit **quoi**
et **comment corriger**. ffmpeg absent + son demandé → « Continuer sans la bande son ? ».
- Dossier interdit détecté en 2 s **avant** le rendu (avant : « ffmpeg a échoué (code 254) » à la toute fin).

### 11 — Options ([fiche](11-options.md))
Toutes passent par `RenderSettings` : un champ de plus dans le record, une ligne de plus dans le moteur.
- Couleur `ColorPicker` (JavaFX 0..1 ↔ AWT 0..255) ; polices de **Java2D** (c'est lui qui dessine).
- Fondu : `convertTo(image, -1, facteur, 0)` avec `facteur` de 1 à 0,5 en 1,5 s, **avant** d'incruster le texte.
- Formats : OpenCV écrit toujours MP4/AVI, ffmpeg convertit (WebM : VP9 + Opus ; GIF : `palettegen`/`paletteuse`).
- Réglages : `Properties` en UTF-8, clé absente ou invalide → valeur par défaut.
- Aperçu : `CAP_PROP_POS_FRAMES` pour sauter à l'image, **même `CreditsOverlay`** que le rendu, calcul dans une `Task`.

### 12 — Voix IA locale ([fiche](12-voix-ia.md))
`VoiceEngine` (Stratégie) produit un WAV par ligne ; `NarrationPlanner` calcule **quand** le lire ;
`NarrationMixer` mixe avec ffmpeg.
- Instant de lecture = fonction inverse du défilement, avec les centres de lignes mesurés à l'étape 05.
- Chevauchement : la phrase suivante attend ; vitesse conseillée `v ≤ dy / (durée + pause)`.
- Mixage : `adelay` (en **ms**), `amix normalize=0`, **ducking** `sidechaincompress`, `apad,atrim` pour la durée exacte.
- Moteurs : `say` (testé), script Python `speak.py` pour XTTS-v2 / F5-TTS (écrit, pas encore essayé) avec un moteur
  `test` sans IA qui permet de tester le dialogue Java ↔ Python ; Piper (écrit, pas essayé).

### 13 — Jeux d'essai et oral ([fiche](13-oral.md), [tests.md](tests.md))
`scripts/jeux-essai.sh` rejoue les 8 tests fonctionnels et 4 tests d'erreur et mesure les sorties avec `ffprobe`.
Correction trouvée à cette étape : fermeture propre de l'application pendant un rendu (§9).

---

## 6. Les formules à savoir refaire

| Quoi | Formule | Exemple |
|---|---|---|
| Durée d'une vidéo | `frames / fps` | 617 / 29,97 = 20,59 s |
| Instant d'une image | `t = index / fps` | image 300 à 30 fps → 10 s |
| Durée du défilement | `(H + hTexte) / v` | (720 + 1000) / 150 = 11,47 s |
| Début du générique | `tStart = max(0, durée − défilement)` | 20 − 11,47 = 8,53 s |
| Position du haut du texte | `offsetY(t) = H − v·(t − tStart)` | t = 10 : 720 − 150 × 1,47 = 500 px |
| Vitesse minimale | `(H + hTexte) / durée` | 1720 / 20 = 86 px/s |
| Visibilité | `haut < H` **et** `haut + hTexte > 0` | |
| Alpha blending | `(a·texte + (255−a)·fond + 127) / 255` | a = 128, 200 sur 0 → 100 |
| Perspective (coins du haut) | `x = (w ∓ w·r) / 2` | w = 1280, r = 0,35 → 416 et 864 |
| Assombrissement | `pixel' = facteur × pixel` (saturé) | 200 × 0,5 = 100 |
| Correction de cadence | `itsscale = fpsÉcrit / fpsOrigine` | 29 / 29,97 = 0,9676 |
| Instant de lecture d'une ligne | `t = tStart + (H − yLecture + yLigne) / v` | voir fiche 12 |
| Vitesse max sans chevauchement | `min(dy / (durée phrase + pause))` | 43 px / 2,15 s ≈ 20 px/s |
| Durée d'un WAV | `échantillons / fréquence` | 66 150 / 22 050 = 3 s |

---

## 7. Méthodes OpenCV utilisées

Tableau complet dans la [fiche 13](13-oral.md#méthodes-opencv-réellement-utilisées). L'essentiel :

| Besoin | Méthode |
|---|---|
| Ouvrir / propriétés / lire | `VideoCapture`, `isOpened`, `get(CAP_PROP_FRAME_WIDTH/HEIGHT/FPS/FRAME_COUNT)`, `read`, `set(CAP_PROP_POS_FRAMES)` |
| Écrire | `VideoWriter`, `VideoWriter.fourcc`, `write`, `isOpened` |
| Images | `Mat(h, w, CV_8UC4, Scalar)`, `put`/`get` en tableaux d'octets, `rowRange`, `copyTo`, `setTo`, `convertTo`, `cvtColor` |
| Perspective | `Imgproc.getPerspectiveTransform`, `Imgproc.warpPerspective` (`INTER_LINEAR`, `BORDER_CONSTANT`) |
| Mémoire | `release()` |
| Vérification | `Imgcodecs.imwrite` |

---

## 8. Choix techniques et leurs justifications

| Choix | Alternative écartée | Pourquoi |
|---|---|---|
| Texte dessiné **une fois** | redessiner à chaque image | le texte ne change pas, seule sa position change : 600 dessins → 1 |
| **Java2D** pour le texte | `Imgproc.putText`, `Text.snapshot()` | accents, vraies polices, antialiasing ; utilisable hors du thread JavaFX |
| Matrice de perspective **une fois** | la recalculer à chaque image | les 4 points ne changent pas |
| `t = index / fps` | horloge système | rendu déterministe, indépendant de la vitesse de la machine |
| Arrêt sur `read() == false` | boucle de 0 à `FRAME_COUNT` | `FRAME_COUNT` n'est qu'une estimation |
| Blending en boucle sur un tableau d'octets | `Core.split/multiply/merge` | une passe, pas d'images intermédiaires, formule lisible |
| Ne traiter que la **bande visible** | mélanger toute l'image | le texte n'occupe qu'une partie de l'image |
| ffmpeg en **processus externe** | bibliothèque Java audio | OpenCV ne gère pas le son ; ffmpeg est la référence, `-c copy` = sans perte |
| **Pas de `-shortest`** | la commande du sujet | perdait la dernière image ; la durée vient de la vidéo |
| Moteur sans JavaFX + `ProgressListener` | moteur qui met à jour la fenêtre | testable, réutilisable (CLI), pas de piège de thread |
| `Task` JavaFX | `Thread` brut + `Platform.runLater` partout | progression, message, état, annulation déjà prévus |
| Exceptions **vérifiées** | `RuntimeException` | le compilateur oblige à traiter les erreurs d'utilisation prévisibles |
| Record **immuable** `RenderSettings` | classe avec setters | partagé entre threads sans risque ; `withXxx` lisibles |
| Voix : **Stratégie** + Python séparé, en **batch** | tout en Java / un processus par ligne | les modèles TTS sont en Python ; modèle chargé une seule fois |
| Vérifier **avant** le rendu | découvrir l'erreur à la fin | ne jamais faire attendre 2 minutes pour un échec prévisible |

---

## 9. Mémoire, threads et fichiers temporaires

**Mémoire native.** Les pixels d'un `Mat` sont alloués par OpenCV (C++), **hors du tas Java** : le ramasse-miettes
ne les voit pas et ne sait pas qu'ils sont gros. Donc :
- un seul `Mat` réutilisé dans la boucle ; les `Mat` de travail (calque, viewport, image déformée) créés une fois ;
- `release()` dans des `finally` ou des `close()` (`CreditsOverlay`, `PerspectiveWarper` sont `AutoCloseable`) ;
- `VideoCapture` / `VideoWriter` aussi libérés dans des `finally` (sinon fichier verrouillé ou vidéo illisible :
  c'est `release()` qui écrit la fin du fichier MP4).

**Threads.**
| Thread | Ce qu'il fait |
|---|---|
| JavaFX Application Thread | dessine la fenêtre, reçoit les clics, exécute `setOnSucceeded`, `Platform.runLater` |
| `rendu-video` (daemon) | `RenderTask.call()` → tout le moteur |
| `apercu` (daemon) | calcul d'une image d'aperçu |
| processus ffmpeg, say, python | programmes externes ; leur sortie est lue en continu |

**Annulation et nettoyage.** `cancel()` → le moteur voit `isCancelled()` à la prochaine image (ou ligne de voix,
ou ligne de sortie de Python, qui est alors tué avec `destroyForcibly()`) → `RenduAnnuleException` → le `finally`
supprime le dossier temporaire. Un thread *daemon* est tué net à l'arrêt de la JVM **sans exécuter ses `finally`** :
`App.stop()` annule donc le rendu et attend son thread (3 s au plus) avant de laisser l'application se fermer.

---

## 10. Tests et jeux d'essai

### Les 87 tests JUnit (`mvn verify`, aussi en CI GitHub Actions sous Linux)
| Niveau | Exemples | Ce qui est vérifié |
|---|---|---|
| **Calcul pur** (instantané) | `ScrollCalculatorTest`, `NarrationPlannerTest`, `VideoInfoTest`, `CreditsReaderTest` | formules calculées à la main, cas limites, valeurs absurdes (NaN, vitesse ≤ 0) |
| **Images synthétiques** | `CompositorTest`, `PerspectiveWarperTest`, `TextRendererTest` | pixels exacts : alpha 0/128/255, coins du trapèze, zone transparente, ordre BGRA |
| **Vidéos générées par ffmpeg** | `VideoProcessor*Test`, `NarrationMixerTest` | nombre d'images, durée, cadence, présence du son, codecs, fichiers temporaires supprimés |
| **Programmes externes** | `FfmpegRunnerTest`, `VoiceEnginesTest` | ffmpeg absent, erreur ffmpeg, dialogue avec Python, annulation |
| **IHM (logique)** | `MainViewTest` | validation des champs, nom de sortie proposé, règles du clonage de voix, durée du générique bornée |

Les tests qui ont besoin de ffmpeg, de Python ou de `say` se **désactivent proprement** (`assumeTrue`) s'ils manquent.

### Jeux d'essai exigés par le sujet ([tests.md](tests.md), rejoués par `scripts/jeux-essai.sh`)
| # | Cas | Résultat mesuré |
|---|---|---|
| T1 | vidéo courte sans son, droit | 125 images, 5,00 s, pas de piste audio |
| T2 | 720p, texte long, droit, son | h264 + aac, 600 images, 20,00 s |
| T3 | 720p, texte long, **perspective**, son | h264 + aac, 600 images, 20,00 s |
| T4 | vidéo avec bip, perspective | vidéo + audio |
| T5 | vidéo **sans** son, son demandé | vidéo produite + avertissement « pas de piste audio » |
| T6 | générique trop long | avertissement « augmentez à au moins 404 px/s » |
| T7 | vidéo du sujet (29,97 fps), accents | 617 images, 30000/1001 fps : cadence conservée ; accents corrects |
| T8 | narration | voix présente, avertissement sur la vitesse conseillée |
| E1–E4 | absente, faux .mp4, texte vide, dossier interdit | messages clairs, avant tout rendu |
| E5 | ffmpeg absent | refus immédiat + proposition de continuer sans son |
| E6 | annulation | arrêt à l'image 179/600 (ou ligne 7/25), aucun fichier ni dossier temporaire restant |

---

## 11. Ce que les essais ont appris

Les meilleurs exemples pour montrer qu'on a **vraiment testé** :

| # | Découverte | Comment on l'a vue | Correction |
|---|---|---|---|
| 1 | Un PNG renommé `.mp4` « s'ouvre » | `isOpened()` vrai, taille 0 | refuser largeur/hauteur ≤ 0 |
| 2 | Le BOM cache le `#` du 1er titre | test avec un fichier « Windows » | retrait du `﻿` |
| 3 | OpenCV écrit 29 fps au lieu de 29,97 sur Mac | `ffprobe` de la copie : 21,28 s au lieu de 20,59 | `-itsscale` dans ffmpeg |
| 4 | `getFontMetrics` après `dispose()` | exception au test | mesurer avant de libérer |
| 5 | Une ligne de 300 caractères débordait | test « ligne longue » | réduction puis retour à la ligne |
| 6 | Le bord du trapèze a un alpha de 104 | test de pixel | lissage voulu (interpolation), test ajusté |
| 7 | `-shortest` perdait la dernière image | 616 au lieu de 617 images | supprimé |
| 8 | AVFoundation refuse un fichier existant | `CodecIndisponibleException` | dossier temporaire + `deleteIfExists` |
| 9 | « Lancer » cliquable pendant un rendu | capture d'écran de l'IHM | liaison `missingFile.or(running)` |
| 10 | Dossier interdit vu seulement à la fin | « ffmpeg a échoué (code 254) » | vérification avant le rendu |
| 11 | La voix ne suit pas un texte serré | 8 phrases sur 9 retardées | vitesse conseillée calculée (20 px/s) |
| 12 | Son mono baissé de 3 dB par le mixage | mesure RMS : −35 au lieu de −32 dB | recopie mono → stéréo avec `pan` |
| 13 | Dernière seconde muette après la voix | mesure RMS : −∞ dB | `apad` avant `sidechaincompress` |
| 14 | Dossier temporaire après annulation + fermeture | `ls` du dossier temporaire | `App.stop()` attend le thread |
| 15 | Le GIF pèse presque autant que le MP4 | 11,1 Mo vs 13,7 Mo | normal : pas de prédiction entre images |
| 16 | `strip()` ne retire pas l'espace insécable | relecture + jshell : `"\u00A0Nom".strip()` garde l'espace | remplacement préalable par un espace |

---

## 12. Voix IA : éthique et droit

- On ne clone **que des voix dont la personne a donné son accord** (la sienne, des camarades d'accord).
  L'interface refuse le clonage sans la case « J'ai l'accord de la personne enregistrée », jamais mémorisée ; en
  ligne de commande il faut `--accord`.
- **Pas d'imitation de personnes connues** : en France, la voix est protégée comme un attribut de la personnalité
  (art. 9 du Code civil et jurisprudence) ; imiter et diffuser sans accord est une atteinte, et le dépôt est public.
- **Rien n'est commité** : `voice/refs/` (échantillons) et `voice/models/` sont dans `.gitignore`.
- **Tout est local** : aucune voix ni aucun texte n'est envoyé à un service en ligne.
- Licences : XTTS-v2 est sous licence non commerciale (Coqui Public Model License) : acceptable pour un projet
  d'école, pas pour un produit.

---

## 13. Limites et améliorations

| Limite | Amélioration possible |
|---|---|
| Double écriture disque (OpenCV puis ffmpeg) | envoyer les images à ffmpeg par un *pipe* : H.264 + son en une passe |
| Un seul thread lecture / rendu / écriture | pipeline à 3 threads avec `BlockingQueue` |
| Cadence faussée par OpenCV sur Mac sans ffmpeg | écrire via ffmpeg (même solution que ci-dessus) |
| Codec dépendant de la build d'OpenCV | idem, ou détection + message |
| Perspective « plane », texte du haut vite illisible | vraie projection 3D (caméra), taille minimale lisible |
| Texte illisible sur fond clair | contraste automatique (luminosité moyenne de la zone), contour ou ombre (`GaussianBlur`) |
| Narration : voix plus lente que le texte | ralentir automatiquement pendant la voix ; surligner la ligne lue |
| Clonage de voix non essayé | installer le venv, enregistrer un échantillon, mesurer qualité et temps |
| La vidéo du sujet contient déjà un générique | détecter le meilleur moment de début (fondu au noir, changement de scène) |
| Format du générique simple | colonnes « Rôle …… Nom », logos, sous-titres |

Plus d'idées classées par effort : [idees.md](idees.md).

---

## 14. Questions de révision

<details><summary><b>1. Pourquoi tester <code>isOpened()</code> au lieu d'attraper une exception ?</b></summary>
OpenCV ne lève pas d'exception quand il n'arrive pas à ouvrir un fichier : il renvoie un objet « fermé ».
Sans ce test, on lirait 0 image et on produirait une vidéo vide sans comprendre pourquoi.
</details>

<details><summary><b>2. Pourquoi la boucle s'arrête-t-elle sur <code>read() == false</code> ?</b></summary>
<code>FRAME_COUNT</code> est lu dans l'en-tête du fichier ou estimé (durée × fps) : il peut être faux de quelques
images. <code>read()</code> renvoie <code>false</code> quand il n'y a vraiment plus d'image.
</details>

<details><summary><b>3. Calcule l'instant de départ : 720 px, texte de 1 000 px, 150 px/s, vidéo de 20 s.</b></summary>
Défilement = (720 + 1000) / 150 = 11,47 s ; départ = 20 − 11,47 = 8,53 s.
</details>

<details><summary><b>4. Pourquoi y diminue-t-il quand le texte monte ?</b></summary>
Dans le repère d'une image, y = 0 est en haut et y augmente vers le bas. Monter = y qui diminue.
</details>

<details><summary><b>5. Pourquoi ne pas utiliser <code>Imgproc.putText</code> ?</b></summary>
Polices Hershey « fil de fer » uniquement, pas d'accents (ASCII), pas de mesure fiable. Java2D offre les polices du
système, l'Unicode et l'antialiasing.
</details>

<details><summary><b>6. Que vaut un pixel de texte 200 avec α = 128 sur un fond 0 ?</b></summary>
(128 × 200 + 127 × 0 + 127) / 255 = 100 : à moitié transparent, donc à mi-chemin.
</details>

<details><summary><b>7. Pourquoi faut-il exactement 4 points pour une homographie ?</b></summary>
La matrice 3 × 3 est définie à un facteur près : 8 inconnues. Chaque paire de points donne 2 équations (x et y) :
4 paires = 8 équations.
</details>

<details><summary><b>8. Que se passe-t-il si la largeur du haut vaut 1 ? Et 0 ?</b></summary>
1 : le trapèze est le rectangle, matrice identité, rendu droit. 0 : triangle, le haut du texte s'écrase en un point.
</details>

<details><summary><b>9. Remux ou ré-encodage, quelle différence ?</b></summary>
Remux : on change l'emballage (conteneur) sans toucher aux données compressées, donc rapide et sans perte.
Ré-encodage : on décode puis recompresse, donc lent avec une perte de qualité.
</details>

<details><summary><b>10. À quoi sert le <code>?</code> de <code>-map 1:a?</code> ?</b></summary>
Il rend la piste audio optionnelle : sur une vidéo sans son, ffmpeg n'échoue pas.
</details>

<details><summary><b>11. Pourquoi lire la sortie de ffmpeg même si on ne l'affiche pas ?</b></summary>
Le tuyau entre ffmpeg et Java a une taille limitée. S'il est plein, ffmpeg attend qu'on le vide, et Java attend
que ffmpeg finisse : interblocage.
</details>

<details><summary><b>12. Pourquoi la fenêtre se fige-t-elle sans <code>Task</code> ?</b></summary>
Le thread JavaFX dessine la fenêtre et traite les clics. S'il fait le rendu, il ne peut plus rien faire d'autre
pendant ce temps.
</details>

<details><summary><b>13. Sur quel thread s'exécutent <code>call()</code>, <code>updateProgress()</code> et <code>setOnSucceeded</code> ?</b></summary>
<code>call()</code> s'exécute sur le thread de fond. <code>updateProgress()</code> est appelé depuis le thread de
fond mais transmet la valeur au thread JavaFX. Le gestionnaire de <code>setOnSucceeded</code> s'exécute sur le
thread JavaFX.
</details>

<details><summary><b>14. Pourquoi des exceptions vérifiées ?</b></summary>
Un mauvais fichier choisi par l'utilisateur est un cas prévu et normal : le compilateur oblige l'appelant à le
traiter et à afficher un message.
</details>

<details><summary><b>15. Pourquoi <code>release()</code> si Java a un ramasse-miettes ?</b></summary>
Les pixels d'un <code>Mat</code> sont en mémoire native (C++). Le ramasse-miettes ne voit que le petit objet Java
et ne sait pas qu'il faut se dépêcher de le libérer.
</details>

<details><summary><b>16. Pourquoi assombrir avant d'incruster ?</b></summary>
Sinon le texte serait assombri lui aussi.
</details>

<details><summary><b>17. Comment la voix est-elle synchronisée avec le texte ?</b></summary>
Avec la fonction inverse du défilement : <code>t = tStart + (H − yLecture + yLigne) / v</code>. Les
<code>yLigne</code> sont mesurés par le <code>TextRenderer</code>, donc le texte et la voix utilisent la même
géométrie.
</details>

<details><summary><b>18. Zero-shot ou fine-tuning ?</b></summary>
Zero-shot (XTTS, F5) : un modèle déjà entraîné imite une voix à partir de 10–30 s d'écoute, sans réentraînement.
Fine-tuning (Piper) : on continue l'entraînement sur 30–60 min de la voix ; plus long à préparer, mais ensuite rapide
et fidèle.
</details>

<details><summary><b>19. Qu'est-ce que le ducking ?</b></summary>
Baisser automatiquement le son d'origine quand la voix parle. Ici avec <code>sidechaincompress</code> : la voix
commande un compresseur appliqué au son d'origine. Mesuré : −8 dB pendant la voix.
</details>

<details><summary><b>20. Pourquoi le rendu est-il plus rapide que le temps réel ?</b></summary>
Le texte n'est dessiné qu'une fois, la matrice de perspective n'est calculée qu'une fois, seule la bande visible est
mélangée, et le son est recopié sans ré-encodage. Il reste à décoder, mélanger et encoder chaque image.
</details>

---

## 15. Glossaire

| Terme | Définition |
|---|---|
| **Frame / image** | une des images qui composent la vidéo (25 ou 30 par seconde) |
| **fps** | *frames per second*, images par seconde |
| **`Mat`** | matrice d'OpenCV qui contient une image (pixels en mémoire native) |
| **BGR / BGRA** | ordre des canaux dans OpenCV (bleu, vert, rouge, alpha) |
| **Canal alpha** | opacité d'un pixel : 0 = transparent, 255 = opaque |
| **Alpha blending** | mélange d'un pixel de texte et d'un pixel de fond selon l'alpha |
| **ROI** | *region of interest*, zone d'une image (`rowRange`, `submat`) qui partage sa mémoire |
| **Homographie** | transformation qui envoie un quadrilatère sur un autre (matrice 3 × 3) |
| **Interpolation bilinéaire** | calcul d'un pixel à une position non entière à partir de ses 4 voisins |
| **Codec / fourcc** | méthode de compression vidéo (H.264 = `avc1`) et son code à 4 lettres |
| **Conteneur** | « emballage » du fichier (MP4, MOV, AVI, WebM) qui contient les pistes |
| **Remux** | changer de conteneur sans recompresser |
| **ffprobe** | outil de ffmpeg qui décrit un fichier (pistes, codecs, durée) |
| **Thread daemon** | thread qui ne retient pas la fermeture de la JVM |
| **`Task`** | classe JavaFX pour un travail de fond avec progression, message et annulation |
| **TTS** | *text-to-speech*, synthèse vocale |
| **Zero-shot** | imiter une voix sans réentraîner le modèle |
| **Ducking** | baisse automatique d'un son quand un autre (la voix) est présent |
| **RMS (dB)** | mesure du volume moyen d'un son |

---

## 16. Index des documents

| Document | Contenu |
|---|---|
| [README](../README.md) | présentation, prérequis, commandes |
| [ROADMAP](ROADMAP.md) | toutes les étapes et leur état |
| [architecture.md](architecture.md) | pipeline et rôle de chaque classe |
| Fiches d'étape [00](00-setup.md) · [01](01-lire-video.md) · [02](02-lire-generique.md) · [03](03-recopier-video.md) · [04](04-defilement.md) · [05](05-rendu-texte.md) · [06](06-incrustation-droite.md) · [07](07-perspective.md) · [08](08-bande-son.md) · [09](09-interface-javafx.md) · [10](10-erreurs.md) · [11](11-options.md) · [12](12-voix-ia.md) · [13](13-oral.md) | code expliqué, essais, questions d'oral |
| [tests.md](tests.md) | jeux d'essai avec résultats |
| Notions : [Mat](notions/mat-et-images.md) · [VideoCapture/Writer](notions/videocapture-videowriter.md) · [alpha](notions/alpha-blending.md) · [homographie](notions/homographie-perspective.md) · [ffmpeg](notions/ffmpeg-remux.md) · [Task JavaFX](notions/javafx-task-thread.md) · [TTS](notions/tts-local-et-clonage.md) | cours courts |
| [idees.md](idees.md) | pistes d'amélioration |
| [voice/README.md](../voice/README.md) | installer et utiliser la voix clonée |
