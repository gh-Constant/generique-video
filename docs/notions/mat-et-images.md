# Mat, BufferedImage et représentation des images

Une image n'est qu'un tableau de nombres. Tout le projet consiste à passer d'une représentation à
l'autre sans se tromper d'**ordre des canaux** ni de **type**.

## Le `Mat` OpenCV

Un `Mat` est une matrice 2D dont chaque case (pixel) contient 1 à 4 **canaux**.

| Propriété | Méthode | Exemple pour une frame 1280×720 |
|---|---|---|
| lignes (hauteur) | `rows()` | 720 |
| colonnes (largeur) | `cols()` | 1280 |
| canaux | `channels()` | 3 |
| type | `type()` | `CvType.CV_8UC3` |

Lire le type : `CV_8UC3` = **8** bits par canal, **U**nsigned (0..255), **3** canaux.

- `CV_8UC3` : une frame vidéo lue par `VideoCapture` (B, G, R).
- `CV_8UC4` : une image avec transparence (B, G, R, A) → notre calque de générique.
- `CV_32FC1` : un canal en `float` (pratique pour les calculs d'alpha entre 0.0 et 1.0).

```java
Mat frame = new Mat(720, 1280, CvType.CV_8UC3);       // attention : (rows, cols) = (hauteur, largeur)
byte[] px = new byte[3];
frame.get(10, 20, px);                                 // pixel ligne 10, colonne 20 → {B, G, R}
```

## BGR, pas RGB !

OpenCV range les couleurs en **B, G, R** (héritage historique). Du jaune pur RGB(255, 212, 59)
s'écrit donc `new Scalar(59, 212, 255)` en OpenCV. Se tromper donne du texte… bleu.

## La `BufferedImage` Java2D

On dessine le texte avec Java2D dans une `BufferedImage` de type `TYPE_4BYTE_ABGR`.
Son tableau d'octets interne est rangé **A, B, G, R** pour chaque pixel, ligne par ligne :

```
pixel 0          pixel 1          ...
[A][B][G][R]     [A][B][G][R]     ...
```

On récupère ce tableau **sans copie** :

```java
byte[] data = ((DataBufferByte) img.getRaster().getDataBuffer()).getData();
// data.length == largeur * hauteur * 4
```

Pour obtenir un `Mat` `CV_8UC4` en B, G, R, **A**, il faut déplacer l'octet A de la position 0 à la
position 3 de chaque groupe de 4. Deux solutions : réordonner le tableau en Java avant `mat.put(0, 0, data)`,
ou faire le `put` tel quel puis `Core.mixChannels(...)` pour permuter les canaux.

## Sous-matrice (ROI) : attention, mémoire partagée

```java
Mat bande = frame.submat(100, 200, 0, frame.cols());   // lignes 100..199
```

`submat` ne copie rien : `bande` est une **fenêtre** sur les pixels de `frame`. Modifier `bande`
modifie `frame`. C'est exactement ce qu'on veut pour incruster le texte au bon endroit, et c'est
très rapide. Si on veut une vraie copie : `bande.clone()`.

## `release()` et mémoire native

Les pixels d'un `Mat` vivent dans la mémoire **native** (C++), pas dans le tas Java. Le ramasse-miettes
ne voit qu'un petit objet Java et ne se presse pas de le libérer. Dans une boucle sur des milliers de
frames, il faut :

- **réutiliser** les `Mat` (créer `frame` une fois avant la boucle, `capture.read(frame)` le remplit) ;
- appeler `release()` sur les `Mat` temporaires créés dans la boucle.

Sinon la mémoire grimpe jusqu'au plantage.

## Pourquoi Java2D et pas JavaFX pour dessiner le texte ?

JavaFX sait aussi transformer un `Text` en image avec `snapshot()`, mais cette méthode **doit** être
appelée sur le thread JavaFX. Or le rendu vidéo tourne dans un thread de fond (voir
[javafx-task-thread.md](javafx-task-thread.md)). `Graphics2D` fonctionne dans n'importe quel thread,
avec un antialiasing de bonne qualité :

```java
g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
```

C'est un choix technique à expliquer à l'oral (étape [05](../05-rendu-texte.md)).

## Pour aller plus loin

- [Javadoc OpenCV 4.9 — `Mat`](https://docs.opencv.org/4.9.0/javadoc/org/opencv/core/Mat.html)
- [Tutoriel OpenCV — Mat, the basic image container](https://docs.opencv.org/4.9.0/d6/d6d/tutorial_mat_the_basic_image_container.html)
- [Javadoc Java — `BufferedImage`](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/image/BufferedImage.html)
