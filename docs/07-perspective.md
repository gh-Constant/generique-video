# 07 — Effet de perspective ✅

## Objectif
Avec `--perspective`, le générique défile dans un **trapèze** (haut plus étroit que le bas) et s'efface en
approchant du haut — comme dans la vidéo de démonstration. Effet **visible, stable et paramétrable**.

## Notions
- [Homographie et perspective](notions/homographie-perspective.md) — obligatoire avant de commencer

## Fichiers
- `render/PerspectiveWarper.java`, `video/VideoProcessor.java`, `test/.../render/PerspectiveWarperTest.java`

## Le choix des 4 points (à savoir expliquer)
On imagine le texte posé **à plat sur un sol** qui s'éloigne. Ce qui est loin (haut de l'image) paraît plus petit.

```
 source = l'image entière             destination = trapèze
 (0,0)──────────────(w,0)             ((w−wh)/2, yh)──((w+wh)/2, yh)      wh = w × topWidthRatio
   │                  │                     /                  \
   │                  │                    /                    \
 (0,h)──────────────(w,h)             (0,h)──────────────────────(w,h)
```
- les coins **du bas** ne bougent pas : le texte qui entre est à taille normale ;
- les coins **du haut** se rapprochent du centre : `topWidthRatio` règle la force de l'effet (1 = aucun effet) ;
- `yh` (option) : descendre un peu le haut du trapèze laisse de l'air en haut de l'écran.

## Checklist
- [x] **07.1** `sourcePoints()` : les 4 coins dans l'ordre HG, HD, BD, BG
- [x] **07.2** `destinationPoints()` : même ordre, trapèze centré
- [x] **07.3** Constructeur : `matrix = Imgproc.getPerspectiveTransform(src, dst)` (une seule fois !)
- [x] Activer `PerspectiveWarperTest` → vert
- [x] **07.4** `warp` : `Imgproc.warpPerspective` avec bord transparent (`Scalar(0,0,0,0)`)
- [x] **07.5** Fondu : multiplier l'alpha par une rampe 0 → 1 sur la hauteur `fadeRatio × h` (pré-calculer la rampe)
- [x] Dans `process` : en mode perspective, à chaque frame
      1. créer un calque transparent de la taille de l'image (réutilisé, remis à zéro avec `setTo`)
      2. y copier la partie visible du générique (même calcul d'intersection qu'à l'étape 06)
      3. `warp` puis `Compositor.blend(frame, calqueDéformé)`
- [x] Ajuster la vitesse : en perspective le texte « ralentit » visuellement en haut → tester 60–120 px/s
- [x] Captures avant / après pour l'oral (`ffmpeg -ss 15 -i out/persp.mp4 -frames:v 1 out/persp.png`)

## Indices
- `MatOfPoint2f` se construit avec `new MatOfPoint2f(new Point(x, y), ...)`.
- Si le texte apparaît retourné ou en « nœud papillon », l'ordre des points n'est pas le même dans les deux listes.
- `warpPerspective` sur une image 1280×720 à chaque frame coûte cher : ne pas recalculer la matrice, réutiliser les `Mat`.
- Inverser les rôles (déformer un calque **plus haut** que l'écran) permet de voir le texte arriver de plus loin : piste d'amélioration.

## Vérifier
```bash
mvn test -Dtest=PerspectiveWarperTest
mvn -q compile exec:java -Dexec.args="render samples/videos/test-long-720p.mp4 samples/credits/generique-long.txt out/persp.mp4 --perspective --no-audio --speed 90"
open out/persp.mp4
```
Comparer avec `demo-video-out-2.mp4`.

## Questions possibles à l'oral
- Combien de points faut-il au minimum pour une homographie ? Pourquoi ?
- Que se passe-t-il avec `topWidthRatio = 1` ? Et `0` ?
- Pourquoi le texte en haut paraît-il défiler moins vite ?

---

## Solution expliquée (pour l'oral)

Code : [`PerspectiveWarper`](../src/main/java/fr/constant/generique/render/PerspectiveWarper.java),
[`Compositor.copyAt`](../src/main/java/fr/constant/generique/render/Compositor.java),
[`CreditsOverlay.apply`](../src/main/java/fr/constant/generique/render/CreditsOverlay.java).
Tests : [`PerspectiveWarperTest`](../src/test/java/fr/constant/generique/render/PerspectiveWarperTest.java) (4).
Essai :
```bash
mvn -q compile exec:java -Dexec.args="render samples/videos/test-long-720p.mp4 samples/credits/generique-long.txt out/persp.mp4 --perspective --no-audio --speed 120"
```

![Trois instants du rendu en perspective (6 s, 10 s, 14 s)](images/etape07-perspective.png)

Même instant (10 s), même position du texte, à gauche droit, à droite perspective :

![Droit vs perspective à t = 10 s](images/etape07-avant-apres.png)

### 1. Le pipeline par image en mode perspective
```java
viewport.setTo(new Scalar(0, 0, 0, 0));          // 1. calque « écran » remis à transparent
Compositor.copyAt(viewport, layer, offsetY);     // 2. on y COPIE la bande visible du générique (pas de mélange)
Mat warped = warper.warp(viewport);              // 3. rectangle → trapèze + fondu en haut
Compositor.blend(frame, warped);                 // 4. alpha blending sur toute l'image (étape 06)
```
On déforme un calque **de la taille de l'écran** (et pas tout le générique de 1700 px de haut) : la matrice est
définie pour l'écran, et c'est 2 à 3 fois moins de pixels à traiter. `viewport` et le résultat de `warp` sont
**réutilisés** d'une image à l'autre (pas de nouvelle allocation de 3,6 Mo par image).

### 2. L'homographie et le choix des 4 points
Une **homographie** est une transformation du plan décrite par une matrice 3 × 3 ; elle transforme les droites en
droites et peut simuler n'importe quel point de vue sur une surface plane. Elle a 8 degrés de liberté, d'où
**4 couples de points** (4 × 2 coordonnées = 8 équations) : `Imgproc.getPerspectiveTransform(src, dst)` résout
ce système.

| Coin | Source (écran) | Destination (trapèze) | Pourquoi |
|---|---|---|---|
| haut-gauche | (0, 0) | ((w − w·r)/2, 0) | le loin est plus petit : on rapproche du centre |
| haut-droit | (w, 0) | ((w + w·r)/2, 0) | idem, symétrique → trapèze centré |
| bas-droit | (w, h) | (w, h) | le texte entre à **taille normale** |
| bas-gauche | (0, h) | (0, h) | idem |

`r = topWidthRatio` (0,35 par défaut, réglable dans `RenderSettings`) : 1 = aucun effet, plus petit = effet plus fort.
L'ordre des points doit être **le même** dans les deux listes, sinon l'image est retournée ou « en nœud papillon ».
La matrice est calculée **une fois** dans le constructeur : les points ne changent pas pendant le rendu.

### 3. `warpPerspective`
```java
Imgproc.warpPerspective(src, dst, matrice, new Size(w, h),
        Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, new Scalar(0, 0, 0, 0));
```
- OpenCV parcourt chaque pixel de la **destination** et calcule, avec la matrice **inverse**, d'où il vient dans la
  source (c'est pour ça qu'il n'y a pas de « trous » dans l'image déformée) ;
- `INTER_LINEAR` : la position calculée tombe entre 4 pixels → moyenne pondérée → bords lisses ;
- `BORDER_CONSTANT` + `Scalar(0,0,0,0)` : ce qui vient de l'extérieur de la source (coins du haut, hors trapèze)
  devient **transparent**.

Découverte du test : au **bord exact** du trapèze, l'interpolation mélange le texte avec ce bord transparent, d'où
un alpha partiel (104 au lieu de 255). C'est voulu : les bords obliques sont lissés, pas en escalier.

### 4. Pourquoi le texte « ralentit » et monte plus vite au milieu
Sur la comparaison, à offsetY égal, « Outils » est plus haut en perspective. Une homographie n'est pas une simple
mise à l'échelle : elle **étire le bas et tasse le haut** (comme une route qui file vers l'horizon). Conséquence :
le texte paraît rapide et grand en bas, lent et petit en haut — exactement l'effet recherché. C'est aussi pour ça
qu'en perspective on peut augmenter un peu la vitesse.

### 5. Le fondu vers le haut
Sans fondu, le texte tassé en haut devient une bouillie illisible collée au bord. On multiplie l'alpha des lignes du
haut par une rampe pré-calculée (0 sur la 1re ligne → 256 à `fadeRatio × h`, 25 % par défaut) :
```java
px[i] = (byte) ((alpha * facteur) >> 8);   // >> 8 = division par 256, rapide
```
Seule la bande du haut est lue et réécrite (`rowRange(0, lignesDeFondu)`).

### 6. Ce que vérifient les tests
Avec `Core.perspectiveTransform` (la même matrice appliquée à des points) : les coins du bas ne bougent pas, le
haut mesure 40 % de la largeur et est centré. Avec un calque entièrement opaque : bas couvert, coin haut-gauche
transparent (hors trapèze), première ligne à alpha 0, ligne à mi-fondu partiellement transparente ; et rejet des
paramètres invalides (`r = 0`, fondu de 100 %).

**Coût** : 600 images 720p en 4,8 s comme en mode droit — `warpPerspective` est très optimisé (code C++ vectorisé).

### Réponses aux questions d'oral
- **Combien de points ?** 4 : l'homographie a 8 inconnues (matrice 3 × 3 définie à un facteur près), chaque
  couple de points donne 2 équations.
- **`topWidthRatio = 1` ?** Le trapèze est le rectangle : matrice identité, rendu droit. **Proche de 0 ?** Triangle :
  le haut est réduit à un point, texte illisible ; d'où la validation `]0, 1]`.
- **Pourquoi le texte en haut paraît plus lent ?** L'homographie tasse les lignes du haut : un même déplacement
  dans la source fait moins de pixels à l'écran.
