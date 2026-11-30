# 03 — Recopier une vidéo frame par frame

## Objectif
`copy entree.mp4 out/copie.mp4` produit une vidéo visuellement identique, de même durée.
C'est le « squelette » de la boucle de rendu : lecture → (traitement plus tard) → écriture.

## Notions
- [VideoCapture et VideoWriter](notions/videocapture-videowriter.md) — fourcc, codecs, `isOpened()`

## Fichiers
- `video/VideoProcessor.java` → `copy(...)` (+ une méthode privée `openWriter(...)` à créer)

## Checklist
- [ ] **03.1** Ouvrir l'entrée (réutiliser ce que fait `probe`)
- [ ] **03.2** `openWriter(output, fps, width, height)` : essayer `FOURCC_CANDIDATES` dans l'ordre jusqu'à ce que
      `writer.isOpened()` soit vrai ; aucun ne marche → `CodecIndisponibleException`. Logguer le codec retenu.
- [ ] Dossier de sortie inexistant → le créer (`Files.createDirectories`) ou `SortieImpossibleException`
- [ ] **03.3** Boucle `while (capture.read(frame))` → `writer.write(frame)` + `progress.onProgress(i, total, "Copie")`
- [ ] **03.4** `release()` de la capture, du writer et du `Mat` dans un `finally`
- [ ] Vérifier la durée et le nombre d'images avec ffprobe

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
