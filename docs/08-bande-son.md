# 08 — Bande son avec ffmpeg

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
- [ ] **08.1** `isAvailable()` : lancer `ffmpeg -version`, vrai si code 0 (et `false` sur `IOException`)
- [ ] **08.2** `run(args)` : `ProcessBuilder` avec `redirectErrorStream(true)`
- [ ] **08.3** Lire toute la sortie (`process.getInputStream()`), garder les ~20 dernières lignes
- [ ] **08.4** `waitFor()` ; code ≠ 0 → `FfmpegException` avec la fin du log
- [ ] **08.5** « Cannot run program » → `FfmpegException("ffmpeg n'est pas installé (brew install ffmpeg)")`
- [ ] **08.6** `hasAudio(video)` via ffprobe (pour afficher « la vidéo n'a pas de son » au lieu d'échouer)
- [ ] **08.7** `AudioRemuxer.remux` : la commande de l'annexe ; si codec `mp4v`/`MJPG`, option ré-encodage
      `-c:v libx264 -pix_fmt yuv420p` (lecture partout, fichier plus léger)
- [ ] **08.8 Corriger le fps** : sur Mac, OpenCV écrit 29 fps au lieu de 29,97 (voir l'étape 03, §4). Si
      `probe(temporaire).fps()` diffère du fps d'origine, ajouter **avant** `-i temporaire` l'option
      `-itsscale <fpsÉcrit / fpsOrigine>` (ex. `0.967633`) : les horodatages sont corrigés sans réencodage
- [ ] Dans `process` : si `keepAudio` → écrire dans `Files.createTempFile("generique-", ".mp4")`, remuxer vers la
      sortie, supprimer le temporaire dans un `finally` ; sinon écrire directement la sortie
- [ ] Jeux d'essai : `test-audio.mp4` (son conservé), `test.mp4` (pas de son, pas d'erreur), ffmpeg introuvable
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
