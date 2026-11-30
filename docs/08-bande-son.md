# 08 — Bande son avec ffmpeg ✅

## Objectif
La vidéo finale contient le son d'origine. Une vidéo sans piste audio fonctionne aussi. ffmpeg absent → message clair.

## Notions
- [ffmpeg et remux](notions/ffmpeg-remux.md)

## Fichiers
- `audio/FfmpegRunner.java`, `audio/AudioRemuxer.java`, `video/VideoProcessor.java`

## Principe (sujet)
1. OpenCV écrit une vidéo **temporaire** muette
2. ffmpeg recopie la piste audio de l'originale dans la vidéo finale
3. le fichier temporaire est supprimé

## Checklist
- [x] **08.1** `isAvailable()` : lancer `ffmpeg -version`, vrai si code 0 (et `false` sur `IOException`)
- [x] **08.2** `run(args)` : `ProcessBuilder` avec `redirectErrorStream(true)`
- [x] **08.3** Lire toute la sortie (`process.getInputStream()`), garder les ~20 dernières lignes
- [x] **08.4** `waitFor()` ; code ≠ 0 → `FfmpegException` avec la fin du log
- [x] **08.5** « Cannot run program » → `FfmpegException("ffmpeg n'est pas installé (brew install ffmpeg)")`
- [x] **08.6** `hasAudio(video)` via ffprobe (pour afficher « la vidéo n'a pas de son » au lieu d'échouer)
- [x] **08.7** `AudioRemuxer.remux` : la commande de l'annexe ; si codec `mp4v`/`MJPG`, option ré-encodage
      `-c:v libx264 -pix_fmt yuv420p` (lecture partout, fichier plus léger)
- [x] **08.8 Corriger le fps** : sur Mac, OpenCV écrit 29 fps au lieu de 29,97 (voir l'étape 03, §4). Si
      `probe(temporaire).fps()` diffère du fps d'origine, ajouter **avant** `-i temporaire` l'option
      `-itsscale <fpsÉcrit / fpsOrigine>` (ex. `0.967633`) : les horodatages sont corrigés sans réencodage
- [x] Dans `process` : si `keepAudio` → écrire dans `Files.createTempFile("generique-", ".mp4")`, remuxer vers la
      sortie, supprimer le temporaire dans un `finally` ; sinon écrire directement la sortie
- [x] Jeux d'essai : `test-audio.mp4` (son conservé), `test.mp4` (pas de son, pas d'erreur), ffmpeg introuvable
      (simuler avec `new FfmpegRunner("ffmpeg-absent")`)

## Indices
- Dans un terminal **zsh** (macOS), `1:a?` doit être entre guillemets (`'1:a?'`) sinon zsh l'interprète comme un motif
  de fichier ; depuis Java (`ProcessBuilder`) il n'y a pas de shell, donc pas de guillemets.
- Passer les arguments sous forme de **liste** (`List.of("-y", "-i", chemin, ...)`), jamais une seule chaîne :
  les chemins avec espaces fonctionnent sans guillemets.
- Sur macOS lancé depuis un IDE, le `PATH` peut ne pas contenir `/opt/homebrew/bin` : prévoir un chemin configurable.
- Vérifier : `ffprobe -v error -show_entries stream=codec_type -of csv=p=0 out/final.mp4` → `video` puis `audio`.

## Vérifier
```bash
mvn -q compile exec:java -Dexec.args="render samples/videos/test-audio.mp4 samples/credits/generique-court.txt out/son.mp4 --speed 120"
ffprobe -v error -show_entries stream=codec_type -of csv=p=0 out/son.mp4
mvn -q compile exec:java -Dexec.args="render samples/videos/test.mp4 samples/credits/generique-court.txt out/sans-son.mp4 --speed 120"
```

## Questions possibles à l'oral
- Différence entre **remux** et **ré-encodage** ? Pourquoi `-c:a copy` est-il quasi instantané ?
- À quoi sert le `?` de `-map 1:a?` ? Et `-shortest` ?
- Pourquoi faut-il lire la sortie du processus ffmpeg même si on ne l'affiche pas ?

---

## Solution expliquée (pour l'oral)

Code : [`FfmpegRunner`](../src/main/java/fr/constant/generique/audio/FfmpegRunner.java),
[`AudioRemuxer`](../src/main/java/fr/constant/generique/audio/AudioRemuxer.java),
[`VideoProcessor.process` / `finishWithFfmpeg`](../src/main/java/fr/constant/generique/video/VideoProcessor.java).
Tests : [`FfmpegRunnerTest`](../src/test/java/fr/constant/generique/audio/FfmpegRunnerTest.java) (4),
[`VideoProcessorAudioTest`](../src/test/java/fr/constant/generique/video/VideoProcessorAudioTest.java) (4).
La CI installe ffmpeg pour exécuter ces tests ; en local, ils sont ignorés si ffmpeg est absent.

### 1. Le déroulé complet d'un rendu
```
1. lire le générique, sonder la vidéo                         (échec immédiat si un fichier manque)
2. ffmpeg disponible ?  non + « conserver le son » → erreur AVANT le rendu (pas après 2 minutes de calcul)
3. OpenCV écrit une vidéo MUETTE temporaire  (dossier temporaire/video-muette.mp4)
4. ffmpeg : -itsscale (cadence) + son d'origine + copie de l'image → vraie sortie
5. suppression du temporaire et de son dossier, dans un finally (succès, erreur ou annulation)
```
Sans ffmpeg et sans son demandé, OpenCV écrit directement la sortie (et l'avertissement de cadence s'affiche).

### 2. La commande ffmpeg finale
```bash
ffmpeg -hide_banner -nostdin -y -itsscale 0.967633 -i video-muette.mp4 -i originale.mp4 \
       -map 0:v:0 -map 1:a? -c:v copy -c:a copy -movflags +faststart finale.mp4
```
| Option | Rôle |
|---|---|
| `-y` | écraser la sortie si elle existe |
| `-itsscale 0.967633` | option **d'entrée** (avant son `-i`) : multiplie les horodatages de la vidéo muette. 29/29,97 : chaque image dure moins longtemps → on retrouve 29,97 images/s (n'apparaît que si la cadence écrite est fausse) |
| `-i … -i …` | entrée 0 = image traitée, entrée 1 = vidéo d'origine (pour son audio) |
| `-map 0:v:0` | prendre la 1re piste **v**idéo de l'entrée 0 |
| `-map 1:a?` | + les pistes **a**udio de l'entrée 1 ; le `?` = « si elles existent » (pas d'erreur sinon) |
| `-c:v copy -c:a copy` | **remux** : on recopie les données compressées sans les décoder → quasi instantané, aucune perte |
| `-movflags +faststart` | index du MP4 placé au début : la vidéo démarre tout de suite (lecture web) |

Si la copie du son échoue (format audio non accepté par le conteneur de sortie), on réessaie avec `-c:a aac`.
Si OpenCV n'a pu écrire qu'en `mp4v` (Linux, Windows), on ré-encode l'image en H.264 (`libx264`) pour la compatibilité.

### 3. Pourquoi pas `-shortest` (pourtant dans le sujet)
Mesuré sur la vidéo de démo : la piste audio dure 20,586 s, l'image 20,587 s. Avec `-shortest` (« s'arrêter au flux
le plus court »), ffmpeg **supprimait la dernière image** (616 au lieu de 617). Le son et l'image venant de la même
vidéo, leurs durées sont déjà égales : l'option n'apporte rien ici et fait perdre une image. Résultat final :

| | Image | Son |
|---|---|---|
| Original | 617 images, 2997/100 fps, 20,587 s | 20,586 s |
| Rendu final | **617 images, 30000/1001 fps, 20,587 s** | 20,586 s |

### 4. `FfmpegRunner` : lancer un programme externe proprement
```java
ProcessBuilder pb = new ProcessBuilder(List.of("ffmpeg", "-i", chemin, ...)).redirectErrorStream(true);
Process p = pb.start();                                  // IOException → « ffmpeg est introuvable… »
try (BufferedReader r = p.inputReader(UTF_8)) { lire toutes les lignes, garder les 15 dernières }
int code = p.waitFor();                                  // 0 = succès ; sinon FfmpegException + fin du journal
```
- **Une liste d'arguments, pas une chaîne** : aucun shell n'intervient, donc les chemins avec espaces fonctionnent
  sans guillemets (et `1:a?` n'a pas besoin d'être protégé, contrairement au terminal zsh).
- **Lire la sortie est obligatoire** : ffmpeg écrit beaucoup (sur stderr, fusionnée ici avec stdout). Le tuyau entre
  les deux programmes a une capacité limitée (~64 Ko) ; si Java ne le vide pas, ffmpeg se bloque en écrivant et
  `waitFor()` attend pour toujours : un **interblocage** (*deadlock*).
- `-nostdin` : ffmpeg ne doit jamais attendre de réponse au clavier (« écraser ? [y/N] »).
- **Trouver ffmpeg** : une appli lancée depuis le Finder ou un IDE n'a pas toujours le `PATH` du terminal ;
  `locate()` cherche aussi dans `/opt/homebrew/bin` et `/usr/local/bin`.
- `hasAudio` utilise **ffprobe** (installé avec ffmpeg) : une ligne par piste audio, rien s'il n'y en a pas.
- Interruption (bouton Annuler, étape 09) : `waitFor` lève `InterruptedException` → on tue ffmpeg
  (`destroyForcibly`) et on remet le drapeau d'interruption.

### 5. Deux découvertes en route
- **AVFoundation refuse d'écrire dans un fichier qui existe déjà**, même vide. `Files.createTempFile` (qui crée
  le fichier) provoquait donc « aucun codec disponible » ! Corrigé : le temporaire est un fichier *pas encore créé*
  dans un dossier temporaire, et `openWriter` supprime une ancienne sortie avant d'écrire (sinon un 2e rendu dans le
  même fichier échouait aussi — test `reRendreDansLeMemeFichierLEcrase`).
- `String.format("%f")` utilise la **langue du système** : sur un Mac français, `0,967633` avec une virgule, que
  ffmpeg refuse. D'où `String.format(Locale.ROOT, ...)`.

### 6. Jeux d'essai
| Cas | Résultat |
|---|---|
| `demo-video-out-2.mp4`, son conservé, perspective | vidéo + audio, 617 images, cadence et durée d'origine |
| `test.mp4` (sans piste audio), son demandé | ⚠ « La vidéo d'origine n'a pas de piste audio : la vidéo finale sera muette. » |
| ffmpeg introuvable + son demandé | erreur immédiate « … décochez « Conserver la bande son » », **aucun fichier écrit** |
| ffmpeg qui échoue (entrée absente) | `FfmpegException` avec la fin du journal de ffmpeg |
| 2 rendus de suite dans le même fichier | le 2e écrase le 1er |

### Réponses aux questions d'oral
- **Remux ou ré-encodage ?** Remux = changer d'emballage (conteneur) sans toucher au contenu compressé : rapide,
  sans perte. Ré-encodage = décompresser puis recompresser : lent et avec perte. `-c:a copy` recopie les paquets
  audio tels quels, d'où la vitesse.
- **Le `?` de `-map 1:a?`** : rend la piste optionnelle ; sans lui, ffmpeg échoue sur une vidéo sans son.
  **`-shortest`** : coupe au flux le plus court ; on l'a retiré (voir §3).
- **Pourquoi lire la sortie de ffmpeg ?** Pour éviter l'interblocage du tuyau plein, et pour afficher la fin du
  journal en cas d'erreur.
