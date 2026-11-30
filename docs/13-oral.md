# 13 — Préparer l'oral ✅

Le sujet demande de montrer : **organisation du code, principales classes, méthodes OpenCV utilisées, choix de
rendu, limites, pistes d'amélioration**, et de détailler les **jeux d'essai** ([tests.md](tests.md)).

## Trame proposée (≈ 15 min)
1. **Démo** (2 min) — l'IHM, un rendu en perspective avec son (préparé à l'avance : garder une vidéo déjà rendue en secours)
2. **Principe** (1 min) — la vidéo comme suite d'images ; schéma du pipeline ([architecture.md](architecture.md))
3. **Organisation du code** (2 min) — packages, moteur indépendant de l'IHM, CLI, tests
4. **Les étapes clés** (5 min)
   - lecture / écriture (VideoCapture, VideoWriter, fourcc)
   - calcul du défilement (formule + tests)
   - rendu du texte Java2D → Mat, alpha blending
   - perspective : choix des 4 points, schéma, avant/après
   - son : remux ffmpeg, cas sans audio
   - IHM : `Task`, progression, annulation
5. **Jeux d'essai** (2 min) — tableau de [tests.md](tests.md)
6. **Limites et améliorations** (2 min)
7. **Bonus voix IA** (1 min) — démo + éthique

## Méthodes OpenCV réellement utilisées
| Méthode / classe | Où | Pourquoi |
|---|---|---|
| `new VideoCapture(chemin)`, `isOpened()` | `VideoProcessor.open` | ouvrir la vidéo ; OpenCV ne lève **pas** d'exception, il faut tester `isOpened()` |
| `get(Videoio.CAP_PROP_FRAME_WIDTH / HEIGHT / FPS / FRAME_COUNT)` | `VideoProcessor.readInfo` | propriétés (renvoyées en `double`, FRAME_COUNT approximatif) |
| `read(frame)` | `VideoProcessor.encode` | image suivante ; `false` = fin → c'est **lui** qui arrête la boucle |
| `set(Videoio.CAP_PROP_POS_FRAMES, n)` | `VideoProcessor.preview` | sauter directement à une image (aperçu) |
| `new VideoWriter(…)`, `VideoWriter.fourcc('a','v','c','1')`, `write`, `isOpened` | `VideoProcessor.openWriter` | écrire ; essai `avc1` → `mp4v` (MP4) ou `MJPG` (AVI) |
| `release()` | partout, dans des `finally` / `close()` | libérer la mémoire **native** (le ramasse-miettes Java ne la voit pas) |
| `new Mat(h, w, CvType.CV_8UC4, Scalar)` | `ImageConverter`, `PerspectiveWarper` | images BGRA (texte transparent) |
| `Mat.put` / `Mat.get` (tableaux d'octets) | `ImageConverter`, `Compositor` | échange rapide de pixels Java ↔ OpenCV (une copie de tout le tableau, pas pixel par pixel) |
| `rowRange(a, b)` | `Compositor` | zone d'intérêt qui **partage** la mémoire de l'image : modifier la zone modifie l'image |
| `copyTo`, `setTo(Scalar)` | `Compositor`, `CreditsOverlay` | copier un calque, remettre un calque à « transparent » |
| `Imgproc.getPerspectiveTransform(src, dst)` | `PerspectiveWarper` | matrice d'homographie 3×3 à partir de 4 paires de points |
| `Imgproc.warpPerspective(…, INTER_LINEAR, BORDER_CONSTANT, transparent)` | `PerspectiveWarper.warp` | déformer le calque en trapèze |
| `convertTo(dst, -1, alpha, beta)` | `CreditsOverlay` | assombrir la vidéo (`alpha × pixel + beta`) |
| `Imgproc.cvtColor(…, COLOR_BGR2BGRA)` | `ImageConverter.toFxImage` | aperçu : format attendu par JavaFX |
| `Imgcodecs.imwrite` | `CliMain text`, tests | enregistrer un PNG pour vérifier |

L'alpha blending est écrit **à la main** (boucle sur un tableau d'octets, `Compositor.blend`) plutôt qu'avec
`Core.split/multiply/merge` : une seule passe, aucune image intermédiaire, et la formule est visible dans le code.

## Temps mesurés (Mac Apple Silicon, `scripts/jeux-essai.sh`)
| Cas | Temps total |
|---|---|
| 5 s en 640×360, droit | 1,7 s |
| 20 s en 1280×720, droit + son | 3,1 s |
| 20 s en 1280×720, perspective + son | 4,0 s |
| vidéo du sujet (617 images, 29,97 fps), perspective + son | 4,3 s |
| 20 s en 720p, perspective + narration `say` (9 phrases) | 11,3 s (≈ 1 s par phrase de synthèse) |
| export WebM / GIF (20 s, 720p) | 7,5 s / 11,7 s |

Le rendu est **plus rapide que le temps réel** (≈ 5× en 720p) parce que le texte n'est dessiné qu'une fois et que la
matrice de perspective n'est calculée qu'une fois.

## Limites (réelles)
- **Cadence sur Mac** : OpenCV (AVFoundation) écrit 29 fps au lieu de 29,97 ; corrigé par ffmpeg (`-itsscale`),
  mais sans ffmpeg la vidéo est légèrement accélérée (avertissement affiché).
- **Codec dépendant de la build d'OpenCV** : `avc1` souvent absent sous Linux/Windows → `mp4v`, ré-encodé en H.264 par ffmpeg.
- **Double écriture disque** : OpenCV écrit une vidéo temporaire, ffmpeg la réécrit avec le son.
- **Perspective « plane »** : homographie d'un rectangle vers un trapèze, pas une vraie caméra 3D ; le texte du
  haut devient vite illisible si la largeur du haut est trop petite.
- **Narration** : une voix lit ≈ 2 s par ligne, alors que des lignes serrées défilent en < 1 s → il faut ralentir
  (l'application calcule la vitesse conseillée). Clonage XTTS/F5/Piper écrit mais non essayé (gros téléchargement).
- **Un seul thread** pour lire, dessiner et écrire.
- La vidéo du sujet contient déjà un générique : le nôtre s'y superpose.

## Améliorations possibles (voir [idees.md](idees.md))
- Envoyer les images directement à ffmpeg par un *pipe* (H.264 + son en une passe, plus de fichier temporaire).
- Pipeline multi-thread lecture / rendu / écriture (`BlockingQueue`).
- Contraste automatique du texte selon la luminosité du fond, contour/ombre.
- Ralentir automatiquement le défilement quand la narration est active ; surligner la ligne lue (karaoké).
- Balisage plus riche du générique (colonnes « Rôle …… Nom », logos).

## Questions probables du jury (et réponses courtes)
- **Pourquoi Java2D pour le texte et pas `Imgproc.putText` ?** `putText` ne gère que l'ASCII (pas d'accents) et des
  polices Hershey ; Java2D gère l'Unicode, les vraies polices et l'antialiasing.
- **Pourquoi pas `Text.snapshot()` de JavaFX ?** Il doit s'exécuter sur le thread JavaFX ; le rendu tourne en fond.
- **Pourquoi dessiner le texte une seule fois ?** Il ne change pas : seule sa position change. 600 dessins → 1.
- **Pourquoi `release()` ?** Les pixels d'un `Mat` sont en mémoire native, invisible pour le ramasse-miettes.
- **Comment garder le son ?** OpenCV ne sait pas l'audio ; ffmpeg recopie la piste de l'original (`-map 1:a?`,
  `-c copy`), sans ré-encodage.
- **Comment l'IHM reste-t-elle fluide ?** `Task` dans un thread séparé, `updateProgress/updateMessage`, liaisons.
- **Comment est testé le projet ?** 87 tests JUnit (calculs purs, rendu sur images synthétiques, vidéos générées
  par ffmpeg) + jeux d'essai rejoués par script.

## Checklist
- [x] Captures d'écran : IHM ([vide](images/etape09-ihm-vide.png), [rendu](images/etape09-ihm-rendu.png),
      [options](images/etape11-ihm-apercu.png), [voix](images/etape12-ihm-synthese.png)), rendu
      [droit](images/etape06-droit.png), [perspective](images/etape07-perspective.png),
      [avant/après](images/etape07-avant-apres.png)
- [x] [tests.md](tests.md) entièrement rempli (`scripts/jeux-essai.sh`)
- [x] Temps de rendu mesurés
- [ ] Répétition chronométrée — *à faire par toi*
- [ ] Vidéos de démo prêtes hors-ligne : lancer `scripts/jeux-essai.sh` la veille et garder `out/essais/` — *à faire par toi*

Synthèse complète pour réviser : [DOSSIER-TECHNIQUE.md](DOSSIER-TECHNIQUE.md).

## Questions de vérification
1. Pourquoi la boucle de lecture s'arrête-t-elle sur `read() == false` et pas sur `FRAME_COUNT` ?
2. Quelle différence entre `rowRange` et une copie, et pourquoi est-ce important dans `Compositor` ?
3. Cite deux limites réelles du projet et l'amélioration qui corrigerait chacune.
