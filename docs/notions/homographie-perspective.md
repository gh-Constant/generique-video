# Homographie et effet de perspective

L'effet « Star Wars » donne l'impression que le texte s'éloigne sur un plan incliné. On l'obtient
en déformant une image plate : le **rectangle** de l'écran devient un **trapèze** dont le haut est
plus étroit.

## Qu'est-ce qu'une homographie ?

C'est une transformation qui envoie un plan sur un autre plan, comme une photo d'une feuille posée
sur une table. Elle se représente par une matrice **3×3** `H` appliquée en coordonnées homogènes :

```
| x' * w |       | x |
| y' * w | = H × | y |        puis on divise par w → (x', y')
|   w    |       | 1 |
```

La division par `w` est ce qui crée la perspective (les objets « lointains » rétrécissent).
`H` a 9 coefficients mais est définie à un facteur près → **8 degrés de liberté**. Chaque couple
(point source → point destination) donne 2 équations, donc il faut **exactement 4 couples de points**
(dont 3 jamais alignés).

## Avec OpenCV

```java
MatOfPoint2f src = new MatOfPoint2f(
        new Point(0, 0), new Point(w, 0), new Point(w, h), new Point(0, h));
MatOfPoint2f dst = new MatOfPoint2f( /* 4 points du trapèze, MÊME ORDRE */ );
Mat H = Imgproc.getPerspectiveTransform(src, dst);

Mat sortie = new Mat();
Imgproc.warpPerspective(calque, sortie, H, new Size(w, h),
        Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, new Scalar(0, 0, 0, 0));
```

- `Size` : taille de l'image produite (ici celle de la vidéo).
- `INTER_LINEAR` : interpolation bilinéaire, bon compromis qualité/vitesse (le texte reste lisse).
- `BORDER_CONSTANT` + `Scalar(0,0,0,0)` : les zones hors du trapèze sont remplies de pixels
  **totalement transparents** (alpha = 0) → elles ne masqueront pas la vidéo.

## Choisir les 4 points

```
   source : l'écran                    destination : le trapèze
 (0,0) ─────────────── (w,0)            (xL,yT) ───── (xR,yT)
   │                     │                 /               \
   │      texte plat     │      ──►       /  texte incliné   \
   │                     │               /                     \
 (0,h) ─────────────── (w,h)        (0,h) ───────────────────── (w,h)
```

- **Bas inchangé** : le texte qui apparaît en bas garde sa taille normale (il est « proche »).
- **Haut rétréci et centré** : largeur du haut = `w * topWidthRatio`, donc
  `xL = (w - w*topWidthRatio) / 2` et `xR = xL + w*topWidthRatio`.
- **`topWidthRatio`** : 1.0 = pas d'effet ; 0.3–0.4 = effet marqué comme dans la démo ; trop petit
  (< 0.15) = texte illisible en haut.
- **`yT`** : 0 pour utiliser toute la hauteur ; une petite valeur positive (ex. 5 % de `h`) éloigne
  le point de fuite du bord.

À l'oral, il faut savoir justifier ces choix : on fixe le bas pour garder la lisibilité, on centre
le haut pour que le point de fuite soit dans l'axe de l'image.

## Calculer la matrice une seule fois

`H` ne dépend que de la taille de l'image et des paramètres, pas du temps. On la calcule dans le
constructeur et on la réutilise à chaque frame. Ce qui bouge, c'est le **contenu** du calque (le
texte qui défile), pas la déformation.

## Le fondu vers le haut

Dans la démo, le texte disparaît progressivement en s'éloignant. On multiplie le canal alpha du
calque déformé par un dégradé vertical :

```
alpha_facteur(y) = 0                     si y = 0 (tout en haut)
                 = y / (fadeRatio * h)   entre les deux
                 = 1                     si y ≥ fadeRatio * h
```

## Tester ses points sans regarder une vidéo

`Core.perspectiveTransform` applique `H` à des points : on vérifie que chaque coin arrive où prévu.

```java
MatOfPoint2f coin = new MatOfPoint2f(new Point(0, 0));
MatOfPoint2f res = new MatOfPoint2f();
Core.perspectiveTransform(coin, res, H);
System.out.println(res.toArray()[0]);   // doit afficher (xL, yT)
```

C'est ce que fait `PerspectiveWarperTest` (étape [07](../07-perspective.md)).

## Pour aller plus loin

- [Javadoc OpenCV 4.9 — `Imgproc` (getPerspectiveTransform, warpPerspective)](https://docs.opencv.org/4.9.0/javadoc/org/opencv/imgproc/Imgproc.html)
- [Tutoriel OpenCV — Geometric transformations](https://docs.opencv.org/4.9.0/da/d6e/tutorial_py_geometric_transformations.html)
- [Tutoriel OpenCV — Basic concepts of the homography](https://docs.opencv.org/4.9.0/d9/dab/tutorial_homography.html)
