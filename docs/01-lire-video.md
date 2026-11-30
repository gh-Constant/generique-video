# 01 — Lire une vidéo

## Objectif
`info samples/videos/test.mp4` affiche : `VideoInfo[width=640, height=360, fps=25.0, frameCount=125]`
et un message clair si le fichier n'existe pas ou n'est pas une vidéo.

## Notions
- [VideoCapture et VideoWriter](notions/videocapture-videowriter.md)

## Fichiers
- `video/VideoProcessor.java` → `probe(Path)`
- `model/VideoInfo.java` → `durationSeconds()`
- `test/.../model/VideoInfoTest.java`

## Checklist
- [ ] **01.1** Si le fichier n'existe pas → `FichierIntrouvableException` avec le chemin dans le message
- [ ] **01.2** Ouvrir avec `new VideoCapture(chemin)` ; si `!isOpened()` → `VideoIllisibleException`
- [ ] **01.3** Lire les 4 propriétés avec `capture.get(Videoio.CAP_PROP_...)` et construire un `VideoInfo`
- [ ] **01.4** Implémenter `VideoInfo.durationSeconds()` et activer `VideoInfoTest` (retirer `@Disabled`)
- [ ] **01.5** `capture.release()` dans un `finally`
- [ ] Tester avec `test.mp4`, `demo-video-out-2.mp4`, un fichier absent, et un `.txt` renommé en `.mp4`

## Indices
- `capture.get(...)` renvoie un `double` : caster largeur/hauteur/frames en `int`.
- `new VideoCapture(path.toString())` — OpenCV veut une `String`, pas un `Path`.
- `CAP_PROP_FRAME_COUNT` est **lu dans l'en-tête** du fichier : il peut être faux de quelques frames. On s'en
  sert pour la barre de progression, mais la boucle de lecture (étape 03) s'arrêtera sur `read() == false`.
- La vidéo de démo est à 29,97 fps (`30000/1001`) : ne pas arrondir le fps en `int` !

## Vérifier
```bash
mvn -q compile exec:java -Dexec.args="info samples/videos/test.mp4"
mvn -q compile exec:java -Dexec.args="info demo-video-out-2.mp4"
mvn -q compile exec:java -Dexec.args="info nexiste-pas.mp4"
ffprobe -v error -show_entries stream=width,height,r_frame_rate,nb_frames samples/videos/test.mp4   # comparer
```

## Questions possibles à l'oral
- Pourquoi `FRAME_COUNT` peut-il être imprécis ? Comment ton programme s'en accommode-t-il ?
- Que se passe-t-il si on oublie `release()` ?
