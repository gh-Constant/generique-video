# 03 — Recopier une vidéo frame par frame ✅

## Objectif
`copy entree.mp4 out/copie.mp4` produit une vidéo visuellement identique, de même durée.
C'est le « squelette » de la boucle de rendu : lecture → (traitement plus tard) → écriture.

## Notions
- [VideoCapture et VideoWriter](notions/videocapture-videowriter.md) — fourcc, codecs, `isOpened()`

## Fichiers
- `video/VideoProcessor.java` → `copy(...)` (+ une méthode privée `openWriter(...)` à créer)

## Checklist
- [x] **03.1** Ouvrir l'entrée (réutiliser ce que fait `probe`)
- [x] **03.2** `openWriter(output, fps, width, height)` : essayer `FOURCC_CANDIDATES` dans l'ordre jusqu'à ce que
      `writer.isOpened()` soit vrai ; aucun ne marche → `CodecIndisponibleException`. Logguer le codec retenu.
- [x] Dossier de sortie inexistant → le créer (`Files.createDirectories`) ou `SortieImpossibleException`
- [x] **03.3** Boucle `while (capture.read(frame))` → `writer.write(frame)` + `progress.onProgress(i, total, "Copie")`
- [x] **03.4** `release()` de la capture, du writer et du `Mat` dans un `finally`
- [x] Vérifier la durée et le nombre d'images avec ffprobe

## Indices
- `VideoWriter.fourcc('m','p','4','v')` → un `int`. Le constructeur : `new VideoWriter(chemin, fourcc, fps, new Size(w, h), true)`.
- La taille passée au writer doit être **exactement** celle des frames écrites, sinon il écrit… rien, sans erreur.
- Si seul `MJPG` marche, il faut une extension `.avi`.
- Réutiliser **un seul** `Mat frame` pour toute la boucle (pas un `new Mat()` par image).

## Vérifier
```bash
mvn -q compile exec:java -Dexec.args="copy samples/videos/test.mp4 out/copie.mp4"
ffprobe -v error -count_frames -show_entries stream=codec_name,nb_read_frames,duration out/copie.mp4
open out/copie.mp4
```

## Questions possibles à l'oral
- Pourquoi la vidéo copiée est-elle plus lourde / plus légère que l'originale ?
- Quel codec ton OpenCV a-t-il réussi à utiliser sur ta machine, et pourquoi pas `avc1` ?

---

## Solution expliquée (pour l'oral)

Code : [`VideoProcessor.copy`, `openWriter`, `checkWrittenFps`](../src/main/java/fr/constant/generique/video/VideoProcessor.java).
Tests : [`VideoProcessorCopyTest`](../src/test/java/fr/constant/generique/video/VideoProcessorCopyTest.java) (6 tests).
Essai : `mvn -q compile exec:java -Dexec.args="copy demo-video-out-2.mp4 out/copie.mp4"`

### 1. La boucle, cœur de tout le projet
```java
VideoCapture capture = open(input);          // étape 01
OpenedWriter out = openWriter(input, output, info);
Mat frame = new Mat();                        // UN seul Mat, réutilisé
while (capture.read(frame)) {                 // false = plus d'image → fin
    out.writer().write(frame);                // (à l'étape 06 : incruster le texte avant d'écrire)
    progress.onProgress(++written, info.frameCount(), "Copie (avc1)");
}
```
- **On s'arrête sur `read() == false`**, pas après `frameCount` images (estimation, voir étape 01).
- **Un seul `Mat`** : `read()` écrit dans le `Mat` qu'on lui donne. Un `new Mat()` par tour allouerait ~2,7 Mo
  de mémoire native par image en 720p (1280 × 720 × 3 octets), que le ramasse-miettes ne libère pas vite.
- `ProgressListener` : le moteur annonce son avancement **sans savoir qui écoute** (console aujourd'hui, barre de
  progression JavaFX à l'étape 09). J'y ai ajouté `onWarning(...)` pour les avertissements non bloquants.

### 2. `openWriter` : préparer la sortie puis trouver un codec
1. **Sortie = entrée ?** On refuse : on écraserait la vidéo pendant qu'on la lit (`normalize()` pour que
   `./a.mp4` et `a.mp4` soient reconnus comme le même fichier).
2. **Dossier de sortie** créé s'il manque (`Files.createDirectories`) ; impossible → `SortieImpossibleException`.
3. **Le codec dépend du conteneur** (l'extension) :

   | Extension | Codecs essayés | Remarque |
   |---|---|---|
   | `.mp4` / `.mov` | `avc1` (H.264) puis `mp4v` (MPEG-4 Part 2) | H.264 = petit fichier, lisible partout |
   | `.avi` | `MJPG` (Motion-JPEG) | intégré à OpenCV, marche partout, mais chaque image est un JPEG → très lourd |

4. Pour chaque codec : `new VideoWriter(chemin, fourcc, fps, taille, true)` puis **`isOpened()`**. Comme
   `VideoCapture`, `VideoWriter` ne lève jamais d'exception : `isOpened()` faux = codec indisponible.
   Aucun ne marche → `CodecIndisponibleException` qui suggère le `.avi`.

**fourcc** (*four character code*) : 4 lettres qui identifient un codec, rangées dans un `int`
(`VideoWriter.fourcc('a','v','c','1')`). La **taille** passée au writer doit être exactement celle des images,
sinon `write()` les ignore… sans aucune erreur.

### 3. Le `finally` et le fichier à moitié écrit
- `release()` sur le **writer** ne fait pas que libérer la mémoire : c'est lui qui **finalise** le MP4 (écrit
  l'index à la fin du fichier). Sans lui, la vidéo est illisible.
- Si une erreur survient au milieu (`success` resté à `false`), on supprime la sortie partielle.

### 4. La grande découverte : OpenCV ne respecte pas le fps sur Mac
Résultats mesurés (Mac Apple Silicon, OpenCV 4.9 openpnp) :

| Copie de | Codec obtenu | fps écrit | Durée | Taille |
|---|---|---|---|---|
| `test.mp4` (25 fps) | avc1 | 25 ✅ | 5,00 s | 878 Ko (original : 468 Ko) |
| `demo-video-out-2.mp4` (29,97 fps, 20,59 s) | avc1 | **29** ❌ | **21,28 s** | 14 Mo (original : 5,3 Mo) |
| même vidéo vers `.avi` | MJPG | **30** ❌ | 20,57 s | 44 Mo |

Explication, vérifiée par un essai de chaque *backend* d'écriture :
- Ce build d'OpenCV pour Mac n'a **pas** le backend FFmpeg en écriture : les MP4 passent par **AVFoundation**
  (le framework vidéo d'Apple). Il n'accepte que `avc1`… et **tronque le fps en entier** (29,97 → 29).
- Le writer AVI interne d'OpenCV **arrondit** (29,97 → 30).
- Conséquence : 617 images à 29 fps = 21,28 s au lieu de 20,59 s. Le son (étape 08) serait décalé de 0,7 s à la fin.

Ce qu'on a fait : `checkWrittenFps` relit la sortie et **avertit** s'il y a un écart. La correction se fait avec
ffmpeg, en changeant l'horloge de la vidéo **sans la réencoder** (vérifié : on retrouve 30000/1001 fps et 20,587 s) :
```bash
ffmpeg -itsscale 0.967633 -i copie.mp4 ...   # 0.967633 = 29 / 29.97 : chaque image dure un peu moins longtemps
```
Pistes plus radicales (voir [idees.md](idees.md)) : envoyer les images directement à ffmpeg par un *pipe*.

**Pourquoi la copie est plus lourde** : on **décode** puis on **réencode** chaque image, avec les réglages par
défaut d'AVFoundation (qualité élevée), alors que l'original avait été compressé finement. Une copie OpenCV n'est
jamais une copie à l'identique des octets.

### 5. Ce que les tests couvrent
Le test fabrique lui-même une petite vidéo de 10 images (64 × 48, MJPG) : il marche partout, même en CI sans
vidéo d'exemple. Il vérifie : nombre d'images, taille, fps, dossier de sortie créé, refus d'écraser l'entrée,
dossier impossible (un *fichier* utilisé comme dossier), progression appelée pour chaque image, et la copie MP4
de `test.mp4` (si elle a été générée).

### Réponses aux questions d'oral
- **Pourquoi la copie est-elle plus lourde ?** Décodage + réencodage avec d'autres réglages (voir §4).
- **Quel codec sur ta machine, et pourquoi pas `mp4v` ?** `avc1`, via AVFoundation, qui ne propose que H.264 ;
  `mp4v` n'existe que si OpenCV est compilé avec FFmpeg (souvent le cas sous Linux/Windows).
- **Le son ?** Perdu : OpenCV ne manipule que des images. C'est l'objet de l'étape 08.
