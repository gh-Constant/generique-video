# 05 — Rendu du texte en image ✅

## Objectif
Le générique complet dessiné dans **une seule** grande image transparente, convertie en `Mat` BGRA.
Visible en l'écrivant en PNG (`Imgcodecs.imwrite("out/credits.png", mat)`).

## Notions
- [Mat et images](notions/mat-et-images.md) — BufferedImage ABGR vs Mat BGRA, pourquoi Java2D et pas JavaFX

## Fichiers
- `render/TextRenderer.java`, `render/RenderedCredits.java`, `render/ImageConverter.java`

## Checklist
- [x] **05.1** Polices : `new Font(fontFamily, Font.PLAIN, fontSize)` et une police titre (gras, ×1,3)
- [x] **05.2** Mesure : `FontMetrics fm = g.getFontMetrics(font)` ; hauteur d'une ligne = `fm.getHeight()` ;
      une ligne vide = une demi-hauteur ou une hauteur (ton choix) ; ajouter une marge en haut et en bas
      (astuce : il faut un `Graphics2D` pour mesurer → crée une petite image 1×1 temporaire)
- [x] **05.3** `new BufferedImage(width, hauteurTotale, BufferedImage.TYPE_4BYTE_ABGR)` (fond transparent par défaut)
- [x] **05.4** Antialiasing : `g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, VALUE_TEXT_ANTIALIAS_ON)`
      (+ `KEY_ANTIALIASING`, `KEY_RENDERING` qualité) ; chaque ligne centrée : `x = (width − fm.stringWidth(txt)) / 2`,
      `y = haut_de_ligne + fm.getAscent()`
- [x] **05.5** Mémoriser le centre de chaque ligne non vide → `RenderedCredits` ; `g.dispose()`
- [x] **05.6/05.7** `ImageConverter.toMat` : copier les octets, réordonner ABGR → BGRA
- [x] Test visuel : écrire le `Mat` en PNG et l'ouvrir (le fond doit être transparent, les accents corrects)
- [x] Gérer une ligne plus large que l'image (`generique-accents.txt`) : réduire la police de cette ligne, ou couper en deux

## Indices
- Les octets d'un `TYPE_4BYTE_ABGR` : pour chaque pixel `[A, B, G, R]`. Un `Mat CV_8UC4` attend `[B, G, R, A]`.
  Une boucle de 4 en 4 sur le tableau suffit. Alternative OpenCV : `Core.mixChannels` avec `fromTo = {0,3, 1,0, 2,1, 3,2}`.
- `Imgcodecs.imwrite` garde la transparence en PNG si le `Mat` a 4 canaux.
- Les emojis ne sont pas dans la plupart des polices : `font.canDisplayUpTo(texte)` permet de le détecter.

## Vérifier
Ajoute temporairement dans `CliMain` (ou dans un test) : lire `generique-long.txt`, rendre, `imwrite`, ouvrir le PNG.

## Questions possibles à l'oral
- Pourquoi ne dessiner le texte qu'une fois, et pas à chaque frame ?
- Pourquoi Java2D plutôt que `Imgproc.putText` ? *(polices système, accents, antialiasing, mesure du texte)*

---

## Solution expliquée (pour l'oral)

Code : [`TextRenderer`](../src/main/java/fr/constant/generique/render/TextRenderer.java),
[`ImageConverter`](../src/main/java/fr/constant/generique/render/ImageConverter.java),
[`RenderedCredits`](../src/main/java/fr/constant/generique/render/RenderedCredits.java).
Tests : [`TextRendererTest`](../src/test/java/fr/constant/generique/render/TextRendererTest.java) (6 tests).
Essai : `mvn -q compile exec:java -Dexec.args="text samples/credits/generique-accents.txt 1280 48 out/texte.png"`

![Rendu de generique-accents.txt (fond sombre ajouté pour la lisibilité)](images/etape05-texte-accents.png)

### 1. L'idée : un grand calque transparent, dessiné une seule fois
Tout le générique est dessiné dans **une** image aussi large que la vidéo et aussi haute que le texte
(ex. 1280 × 2242 px pour `generique-long.txt`). À chaque image de la vidéo, on n'aura plus qu'à **découper** la
bonne bande de ce calque et la **mélanger** avec l'image (étape 06). Dessiner du texte est coûteux (mise en forme,
lissage) : le faire 600 fois pour un générique qui ne change pas serait du gaspillage.

### 2. Pourquoi Java2D
| Option | Problème |
|---|---|
| `Imgproc.putText` (OpenCV) | une poignée de polices « fil de fer », pas d'accents (é → ??), pas de mesure fiable |
| `Text` JavaFX + `snapshot()` | `snapshot()` doit s'exécuter sur le **thread JavaFX**, or le rendu tourne en arrière-plan |
| **`Graphics2D` sur une `BufferedImage`** | polices du système, Unicode, lissage, mesure exacte, utilisable dans **n'importe quel thread** ✅ |

Java2D fait partie d'AWT ; on active le mode **headless** (`java.awt.headless=true` dans `App.main`, `CliMain.main`
et les tests) : AWT dessine en mémoire sans jamais ouvrir de fenêtre, ce qui évite un conflit avec JavaFX sur macOS.

### 3. Mesurer avant de dessiner
Pour créer l'image il faut connaître sa hauteur, et pour la connaître il faut mesurer le texte… avec un
`Graphics2D`. On en crée donc un sur une image « brouillon » de 1 × 1 px, juste pour obtenir des `FontMetrics` :
- `fm.getHeight()` : hauteur d'une ligne (= ascent + descent + interligne) ;
- `fm.stringWidth(texte)` : largeur en pixels, pour centrer et détecter les lignes trop longues ;
- `fm.getAscent()` : hauteur au-dessus de la **ligne de base**. `drawString(texte, x, y)` attend `y` = ligne de base,
  pas le haut de la ligne : d'où `baseline = haut + ascent`.

Mise en page : titres en gras ×1,3 ; une ligne vide = une hauteur de ligne ; marge d'une demi-ligne en haut et en
bas (sinon le lissage des lettres serait coupé au bord du calque) ; centrage `x = (largeur − largeurTexte) / 2`.

### 4. Lignes trop larges : réduire un peu, sinon couper entre les mots
Marge de 5 % de chaque côté. Puis :
1. la ligne tient → telle quelle ;
2. elle dépasse d'au plus 25 % → on réduit **sa** police (`font.deriveFont(taille × ratio)`) ;
3. au-delà → **retour à la ligne glouton** : on ajoute les mots un par un tant que ça tient ;
4. cas extrême (un seul « mot » plus large que l'image) → ce morceau seul est réduit.

Le test `ligneTropLongueNeDepassePasLesMarges` a d'ailleurs **révélé un bug** dans ma première version (réduction
avec une taille minimale de 8 px) : une ligne de 300 caractères débordait quand même. D'où ce découpage en trois cas.
Une ligne du fichier coupée en plusieurs morceaux garde **un seul centre** (milieu du groupe), utile à l'étape 12.

### 5. Antialiasing
`KEY_TEXT_ANTIALIASING = ON` : les pixels du bord des lettres reçoivent un **alpha intermédiaire** (ex. 120/255)
au lieu d'être tout ou rien. Sans lui, les bords en escalier « scintillent » quand le texte bouge d'un pixel à
l'autre. Ces alphas intermédiaires seront exploités par l'alpha blending de l'étape 06.

### 6. Caractères impossibles à dessiner
`keepDisplayable` retire les caractères que la police ne sait pas dessiner (`font.canDisplay(codePoint)`), sinon
Java dessine un carré vide. On travaille en **code points** et non en `char` : un emoji occupe deux `char` en Java
(paire de substitution UTF-16). Surprise à l'essai : sur Mac, l'emoji 🎬 est **affiché en couleur**, car la police
logique `SansSerif` se rabat automatiquement sur *Apple Color Emoji*. Sur un PC sans cette police, il serait retiré.

### 7. Conversion vers OpenCV : ABGR → BGRA
```java
byte[] src = ((DataBufferByte) image.getRaster().getDataBuffer()).getData(); // accès direct, sans copie
for (int i = 0; i < src.length; i += 4) {     // un pixel = 4 octets
    dst[i] = src[i+1];  dst[i+1] = src[i+2];  dst[i+2] = src[i+3];  dst[i+3] = src[i];
}   //   B             G                     R                     A
mat.put(0, 0, dst);                           // copie vers la mémoire native du Mat CV_8UC4
```
Même information, ordre différent : Java2D range A,B,G,R ; OpenCV attend B,G,R,A. Le test `conversionAbgrVersBgra`
vérifie un pixel connu (R=10, G=20, B=30, A=200 → `[30, 20, 10, 200]`). Attention : en Java les `byte` sont
**signés** (200 est stocké −56), d'où le `(byte) 200` dans le test.

`ImageConverter.toFxImage` fait le chemin inverse (Mat → image JavaFX) pour l'aperçu de l'étape 11.

### Réponses aux questions d'oral
- **Pourquoi dessiner une seule fois ?** Le texte ne change pas, seule sa position change : on paie le coût de la
  typographie une fois, puis chaque image ne coûte qu'un découpage + un mélange.
- **Pourquoi pas `putText` ?** Polices limitées, pas d'accents, rendu peu soigné ; Java2D offre les polices du
  système, l'Unicode complet, le lissage et la mesure du texte.
