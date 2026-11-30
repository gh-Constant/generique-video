# Lire et écrire une vidéo : VideoCapture et VideoWriter

Pour OpenCV, une vidéo = une suite d'images (frames) + un rythme (fps). On lit les frames une à une,
on les modifie, on les réécrit.

## Ouvrir et interroger une vidéo

```java
VideoCapture capture = new VideoCapture(path.toString());
if (!capture.isOpened()) {
    // fichier illisible, format non supporté, codec absent...
}
double largeur = capture.get(Videoio.CAP_PROP_FRAME_WIDTH);
double hauteur = capture.get(Videoio.CAP_PROP_FRAME_HEIGHT);
double fps     = capture.get(Videoio.CAP_PROP_FPS);
double nb      = capture.get(Videoio.CAP_PROP_FRAME_COUNT);
```

- `get(...)` renvoie toujours un `double` : convertir en `int` pour largeur, hauteur, nb de frames.
- `isOpened()` faux **ne dit pas pourquoi**. Tester d'abord `Files.exists(path)` pour distinguer
  « fichier absent » de « vidéo illisible » (messages d'erreur différents, voir [étape 10](../10-erreurs.md)).

## La boucle de lecture

```java
Mat frame = new Mat();                 // créé UNE fois, réutilisé
long index = 0;
while (capture.read(frame)) {          // false = plus de frame (ou erreur de décodage)
    double t = index / fps;            // instant de cette frame en secondes
    // ... traitement ...
    index++;
}
```

### Piège : `CAP_PROP_FRAME_COUNT` est approximatif

Pour beaucoup de conteneurs (MP4 à fps variable, fichiers coupés...), ce nombre est **estimé** à
partir de la durée et peut être faux de quelques frames. Conséquences :

- s'en servir pour la barre de progression : oui ;
- s'en servir comme condition d'arrêt `for (i = 0; i < count; i++)` : **non**, boucler sur `read()`.

## Écrire une vidéo

```java
int fourcc = VideoWriter.fourcc('m', 'p', '4', 'v');
VideoWriter writer = new VideoWriter(out.toString(), fourcc, fps, new Size(largeur, hauteur), true);
if (!writer.isOpened()) {
    // codec indisponible OU fichier impossible à créer
}
writer.write(frame);
```

- **FOURCC** = code de 4 caractères qui désigne le codec.
- `true` = images en couleur (3 canaux).
- `Size` doit correspondre **exactement** à la taille des frames écrites. Une frame d'une autre taille
  est ignorée **silencieusement** → vidéo vide ou noire. Ne jamais écrire un `Mat` `CV_8UC4` : repasser en BGR.

### Pourquoi essayer plusieurs codecs ?

Le jeu de codecs disponibles dépend de la façon dont OpenCV a été compilé et de la plateforme :

| FOURCC | Codec | Remarque |
|---|---|---|
| `avc1` | H.264 | idéal (lisible partout) mais souvent **absent** des builds OpenCV Java |
| `mp4v` | MPEG-4 Part 2 | presque toujours disponible en `.mp4`, moins bonne compression |
| `MJPG` | Motion JPEG | très fiable, mais fichiers lourds, plutôt en `.avi` |

Stratégie robuste : essayer dans l'ordre, garder le premier dont `isOpened()` est vrai, et si besoin
ré-encoder en H.264 ensuite avec ffmpeg (voir [ffmpeg-remux.md](ffmpeg-remux.md)).

## Toujours libérer

```java
VideoCapture capture = null;
VideoWriter writer = null;
try {
    // ...
} finally {
    if (capture != null) capture.release();
    if (writer != null) writer.release();   // sans release(), le fichier de sortie peut être corrompu
}
```

`release()` du writer **finalise** le fichier (écriture de l'index MP4). L'oublier = vidéo illisible.

## Vérifier le résultat

```bash
ffprobe -v error -show_entries stream=codec_name,width,height,r_frame_rate,nb_frames -of compact sortie.mp4
```

## Pour aller plus loin

- [Javadoc OpenCV 4.9 — `VideoCapture`](https://docs.opencv.org/4.9.0/javadoc/org/opencv/videoio/VideoCapture.html)
- [Javadoc OpenCV 4.9 — `VideoWriter`](https://docs.opencv.org/4.9.0/javadoc/org/opencv/videoio/VideoWriter.html)
- [Tutoriel OpenCV — Creating a video with OpenCV](https://docs.opencv.org/4.9.0/d7/d9e/tutorial_video_write.html)
