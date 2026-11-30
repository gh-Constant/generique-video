# 06 — Incrustation droite → premier rendu complet 🎉 ✅

## Objectif
`render video.mp4 generique.txt out/rendu.mp4 --straight --no-audio` produit une vidéo où le générique
défile sur les dernières secondes.

## Notions
- [Alpha blending](notions/alpha-blending.md)
- ROI (`submat`) dans [Mat et images](notions/mat-et-images.md) : une sous-matrice **partage** la mémoire de la matrice mère

## Fichiers
- `render/Compositor.java`, `video/VideoProcessor.java` → `process(...)`

## Checklist
- [x] **06.1** `overlayAt` : calculer les lignes visibles. Calque décalé de `offsetY` : il couvre
      `[offsetY, offsetY + hCalque[` ; l'image couvre `[0, H[` ; l'intersection donne
      `yDebutImage`, `yFinImage`, et les lignes correspondantes dans le calque (`yDebutImage − offsetY`…)
- [x] **06.2** Intersection vide → rien ; sinon `frame.rowRange(a, b)` et `calque.rowRange(c, d)` (mêmes hauteurs !)
- [x] **06.3/06.4** `blend` : `out = (a·texte + (255 − a)·fond) / 255` pour chaque canal B, G, R
- [x] **06.5** Dans `process` : lire le générique, le rendre (largeur = largeur vidéo), convertir en `Mat` — **avant** la boucle
- [x] **06.6** Créer le `ScrollCalculator` avec la hauteur du calque ; prévenir si `isTruncated()`
- [x] **06.7** Boucle (copie de l'étape 03) : `t = i / fps` ; si `isVisible(t)` → `overlayAt(frame, calque, (int) Math.round(offsetY(t)))`
- [x] Rendre avec `test.mp4` + `generique-court.txt`, puis `test-long-720p.mp4` + `generique-long.txt`
- [x] Mesurer le temps de rendu (à citer à l'oral)

## Indices
- Commencer par la version « boucle sur `byte[]` » de `blend` : `zone.get(0, 0, tableau)`, calcul, `zone.put(0, 0, tableau)`.
  Plus lent mais facile à déboguer. Optimiser ensuite (voir la fiche).
- Attention aux `byte` Java signés : `b & 0xFF` pour obtenir 0..255.
- Ne rien faire quand `alpha == 0` (la grande majorité des pixels) : gros gain.

## Vérifier
```bash
mvn -q compile exec:java -Dexec.args="render samples/videos/test-long-720p.mp4 samples/credits/generique-long.txt out/droit.mp4 --straight --no-audio --speed 80"
open out/droit.mp4
```
Le texte doit entrer par le bas, sortir par le haut, finir pile à la fin, sans saccade ni bord dur.

## Questions possibles à l'oral
- Explique l'alpha blending avec un pixel concret (alpha = 128).
- Que se passe-t-il si `submat` dépasse de l'image ? Comment l'évites-tu ?

---

## Solution expliquée (pour l'oral)

Code : [`Compositor`](../src/main/java/fr/constant/generique/render/Compositor.java),
[`CreditsOverlay`](../src/main/java/fr/constant/generique/render/CreditsOverlay.java),
[`VideoProcessor.process` et `encode`](../src/main/java/fr/constant/generique/video/VideoProcessor.java).
Tests : [`CompositorTest`](../src/test/java/fr/constant/generique/render/CompositorTest.java) (4),
[`VideoProcessorRenderTest`](../src/test/java/fr/constant/generique/video/VideoProcessorRenderTest.java) (2).
Essai :
```bash
mvn -q compile exec:java -Dexec.args="render samples/videos/test-long-720p.mp4 samples/credits/generique-long.txt out/droit.mp4 --straight --no-audio --speed 120"
```

![Trois instants du rendu droit (9 s, 13 s, 17 s)](images/etape06-droit.png)

### 1. Organisation : préparer une fois, appliquer à chaque image
```java
CreditsText credits = new CreditsReader().read(...);          // 02 — lu AVANT la vidéo : échec immédiat si absent
VideoInfo info = probe(video);                                  // 01
try (CreditsOverlay overlay = new CreditsOverlay(settings, info, credits)) {   // 05 + 04 : texte → calque → trajectoire
    encode(input, output, progress, "Incrustation", overlay::apply);           // 03 : la boucle, avec un « filtre »
}
```
- **`CreditsOverlay`** regroupe tout ce qui ne change pas pendant le rendu : le texte rendu, son `Mat`, le
  `ScrollCalculator` (construit avec la hauteur **réelle** du texte rendu). Il implémente `AutoCloseable` : le
  `try (...)` appelle `close()` (qui libère le `Mat`) même en cas d'exception.
- **`encode`** est la boucle de l'étape 03, devenue commune : `lire → filtre.apply(image, t) → écrire`. La copie
  passe un filtre qui ne fait rien (`(frame, t) -> { }`), le rendu passe `overlay::apply`. Une seule boucle à
  maintenir, une seule gestion des `release()` et des erreurs. `FrameFilter` est une **interface fonctionnelle** :
  une lambda ou une référence de méthode peut la remplacer.
- `t = index / fps` : l'instant vient du numéro d'image (rendu déterministe, voir étape 04).

### 2. `CreditsOverlay.apply` : le travail par image
```java
if (!scroll.isVisible(t)) return;                     // avant le générique : 0 calcul
int offsetY = (int) Math.round(scroll.offsetY(t));    // arrondi au pixel seulement maintenant
Compositor.overlayAt(frame, layer, offsetY);
```

### 3. `overlayAt` : ne traiter que la bande visible
Le calque (ex. 1280 × 1700) est bien plus haut que l'image (1280 × 720). Il couvre les lignes
`[offsetY, offsetY + hCalque[` de l'image ; on calcule l'intersection avec `[0, 720[` :
```java
int yStart = Math.max(0, offsetY);
int yEnd   = Math.min(frame.rows(), offsetY + layer.rows());
if (yStart >= yEnd) return;                                   // aucun recouvrement
Mat frameRoi = frame.rowRange(yStart, yEnd);                 // zone de l'image
Mat layerRoi = layer.rowRange(yStart - offsetY, yEnd - offsetY);   // MÊMES lignes, dans le repère du calque
```
`rowRange` crée une **vue** (ROI, *region of interest*) qui **partage la mémoire** de la matrice d'origine :
modifier `frameRoi` modifie directement l'image, sans copie. Les tests couvrent les trois cas : texte qui entre par
le bas (offsetY = 3 sur 5 lignes), qui sort par le haut (offsetY = −2), et entièrement hors de l'image.

### 4. `blend` : l'alpha blending
Pour chaque pixel et chaque canal (B, G, R) :
```
résultat = (α × texte + (255 − α) × fond) / 255        avec α ∈ [0, 255]
```
- α = 0 : pixel transparent → le fond reste (c'est le cas de l'immense majorité : on saute ces pixels) ;
- α = 255 : cœur d'une lettre → le texte remplace le fond ;
- α = 128 : bord lissé d'une lettre → moitié texte, moitié fond (test : 200 sur noir → 100).

C'est ce qui rend les bords de lettres propres sur n'importe quel fond : l'antialiasing de l'étape 05 produit des
α intermédiaires, le blending les transforme en dégradé.

Implémentation « tableaux Java » : `get` copie les pixels dans un `byte[]`, on calcule, `put` les recopie.
Deux pièges : les `byte` Java sont **signés** (`& 0xFF` pour obtenir 0..255) et la division entière **tronque**
(`+ 127` pour arrondir). Une version 100 % OpenCV (`Core.split`, `multiply`, `add`, `merge` en `CV_32F`) serait
plus rapide mais bien moins lisible ; ici la vitesse est largement suffisante.

### 5. Mesures
| Vidéo | Images | Temps total (JVM + Maven compris) |
|---|---|---|
| `test-long-720p.mp4` (1280 × 720, 20 s), générique long | 600 | 4,8 s |
| `demo-video-out-2.mp4` (1280 × 720, 20,6 s), générique court | 617 | 4,1 s |

Le rendu est **4 fois plus rapide que le temps réel**. Sur la vidéo de démo, l'avertissement de fps de l'étape 03
apparaît toujours (corrigé à l'étape 08). Le test `avertitSiLeGeneriqueEstTropLong` vérifie le message
« sa fin sera coupée. Augmentez la vitesse à au moins X px/s » (utilise `minimumSpeed()` de l'étape 04).

### Réponses aux questions d'oral
- **Alpha blending avec α = 128 ?** Texte 200, fond 0 : (128 × 200 + 127 × 0 + 127) / 255 = 100 → gris moyen.
- **Et si `submat` dépassait de l'image ?** OpenCV lèverait une exception (`CvException`). On l'évite en calculant
  l'intersection avant ; et si elle est vide on sort tout de suite.
