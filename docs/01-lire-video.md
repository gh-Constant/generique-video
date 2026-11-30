# 01 — Lire une vidéo ✅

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
- [x] **01.1** Si le fichier n'existe pas → `FichierIntrouvableException` avec le chemin dans le message
- [x] **01.2** Ouvrir avec `new VideoCapture(chemin)` ; si `!isOpened()` → `VideoIllisibleException`
- [x] **01.3** Lire les 4 propriétés avec `capture.get(Videoio.CAP_PROP_...)` et construire un `VideoInfo`
- [x] **01.4** Implémenter `VideoInfo.durationSeconds()` et activer `VideoInfoTest` (retirer `@Disabled`)
- [x] **01.5** `capture.release()` dans un `finally`
- [x] Tester avec `test.mp4`, `demo-video-out-2.mp4`, un fichier absent, et un `.txt` renommé en `.mp4`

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

---

## Solution expliquée (pour l'oral)

Code : [`VideoProcessor.probe` et `open`](../src/main/java/fr/constant/generique/video/VideoProcessor.java),
[`VideoInfo.durationSeconds`](../src/main/java/fr/constant/generique/model/VideoInfo.java).
Tests : `VideoInfoTest`, `VideoProcessorProbeTest`.

### 1. Le découpage : `open()` + `probe()`
- `open(path)` fait **uniquement** l'ouverture sécurisée : vérifier le fichier, créer le `VideoCapture`, vérifier
  `isOpened()`. Elle renvoie une capture **prête à lire**, que l'appelant doit libérer.
- `probe(path)` appelle `open()`, lit les 4 propriétés, et referme.
- Pourquoi séparer ? Les étapes 03 (copie) et 06 (rendu) ont besoin d'ouvrir la vidéo **et de la garder ouverte**
  pour lire les images. Elles réutiliseront `open()` : les vérifications et les messages d'erreur sont écrits une seule fois.

### 2. Pourquoi vérifier le fichier nous-mêmes
`new VideoCapture(...)` **ne lève jamais d'exception**. Fichier absent, dossier, texte… on obtient toujours un objet,
simplement « non ouvert ». Si on se contentait de `isOpened()`, on afficherait le même message pour « le fichier
n'existe pas » et « le fichier n'est pas une vidéo ». En testant d'abord `Files.isRegularFile` (vrai seulement pour un
vrai fichier, pas un dossier) et `Files.isReadable` (droits de lecture), on peut dire **précisément** ce qui ne va pas.

### 3. Les propriétés
```java
int width  = (int) capture.get(Videoio.CAP_PROP_FRAME_WIDTH);   // get() renvoie toujours un double
double fps =       capture.get(Videoio.CAP_PROP_FPS);           // on garde le double !
```
- `get(id)` est **une seule méthode générique** : on lui passe un identifiant de propriété, elle renvoie un `double`.
  D'où les casts en `int` pour les valeurs entières.
- Le fps reste en `double` : la vidéo de démo est à 29,97 fps. Arrondi à 30, le générique serait décalé
  de 0,02 s toutes les 20 s… et surtout la durée calculée serait fausse.

### 4. Ce que les tests ont révélé (bons exemples à raconter)

| Cas | Résultat | Explication |
|---|---|---|
| `test.mp4` | 640×360, 25 fps, 125 images | conforme à ffprobe |
| `demo-video-out-2.mp4` | 1280×720, **29.969999313354492** fps, 617 images | ffprobe dit `2997/100` = 29,97. OpenCV fait transiter la valeur par un `float` (32 bits), d'où ce bruit après la 7e décimale. Sur 617 images, l'erreur est de ~0,00002 s : négligeable. |
| fichier absent, dossier | « introuvable ou n'est pas lisible » | `FichierIntrouvableException`, levée avant même d'appeler OpenCV |
| texte renommé `.mp4` | « ce n'est pas une vidéo reconnue » | `isOpened()` faux → `VideoIllisibleException` |
| **image PNG renommée `.mp4`** | « s'ouvre mais sa taille d'image est inconnue » | **Piège** : `isOpened()` est **vrai** ! Faute de décodeur vidéo, OpenCV essaie un autre *backend*, celui des **séquences d'images** (`image%01d.png`…), qui accepte le fichier. On obtient une capture « ouverte » mais avec largeur = hauteur = 0. D'où la vérification supplémentaire `width <= 0 \|\| height <= 0`. |

Les lignes `OpenCV: Couldn't read video stream…` et `[ WARN:0@…]` dans la console viennent de la librairie native
C++ elle-même (pas de notre code) : elle écrit directement sur la sortie d'erreur.

### 5. `release()` et `finally`
```java
VideoCapture capture = open(video);
try {
    ... return new VideoInfo(...);   // sortie normale
} finally {
    capture.release();               // exécuté aussi en cas d'exception ou de return
}
```
Un `VideoCapture` Java n'est qu'une **petite enveloppe** autour d'un objet C++ (JNI). Le ramasse-miettes Java voit
quelques octets et ne se presse pas de le supprimer, alors que l'objet natif garde le **fichier ouvert** et des
**tampons de décodage** (plusieurs Mo en 720p). `release()` libère tout ça immédiatement. Dans `open()`, on appelle
aussi `release()` quand `isOpened()` échoue : l'objet natif a été créé même si l'ouverture a raté.

`VideoCapture` n'implémente pas `AutoCloseable` en Java, d'où `try/finally` au lieu de `try (...)`.

### 6. `durationSeconds()`
```java
if (fps <= 0) return 0.0;      // OpenCV renvoie 0 quand il ne connaît pas le fps
return frameCount / fps;        // int / double → division réelle
```
Sans le garde-fou, `125 / 0.0` donne `Infinity` (pas d'exception en `double` !), valeur qui casserait sans bruit
tous les calculs de défilement de l'étape 04.

### Réponses aux questions d'oral
- **FRAME_COUNT imprécis ?** Il est lu dans l'**en-tête** du conteneur (ou estimé = durée × fps), pas compté.
  Fichiers mal finalisés, fps variable → écart de quelques images. Notre boucle de lecture (étape 03) s'arrêtera donc
  sur `read() == false`, et `frameCount` ne sert qu'à la barre de progression.
- **Oublier `release()` ?** Fichier qui reste verrouillé, fuite de mémoire native ; dans une IHM qui lance plusieurs
  rendus, la mémoire grimpe à chaque rendu.
