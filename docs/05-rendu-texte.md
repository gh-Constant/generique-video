# 05 — Rendu du texte en image

## Objectif
Le générique complet dessiné dans **une seule** grande image transparente, convertie en `Mat` BGRA.
Visible en l'écrivant en PNG (`Imgcodecs.imwrite("out/credits.png", mat)`).

## Notions
- [Mat et images](notions/mat-et-images.md) — BufferedImage ABGR vs Mat BGRA, pourquoi Java2D et pas JavaFX

## Fichiers
- `render/TextRenderer.java`, `render/RenderedCredits.java`, `render/ImageConverter.java`

## Checklist
- [ ] **05.1** Polices : `new Font(fontFamily, Font.PLAIN, fontSize)` et une police titre (gras, ×1,3)
- [ ] **05.2** Mesure : `FontMetrics fm = g.getFontMetrics(font)` ; hauteur d'une ligne = `fm.getHeight()` ;
      une ligne vide = une demi-hauteur ou une hauteur (ton choix) ; ajouter une marge en haut et en bas
      (astuce : il faut un `Graphics2D` pour mesurer → crée une petite image 1×1 temporaire)
- [ ] **05.3** `new BufferedImage(width, hauteurTotale, BufferedImage.TYPE_4BYTE_ABGR)` (fond transparent par défaut)
- [ ] **05.4** Antialiasing : `g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, VALUE_TEXT_ANTIALIAS_ON)`
      (+ `KEY_ANTIALIASING`, `KEY_RENDERING` qualité) ; chaque ligne centrée : `x = (width − fm.stringWidth(txt)) / 2`,
      `y = haut_de_ligne + fm.getAscent()`
- [ ] **05.5** Mémoriser le centre de chaque ligne non vide → `RenderedCredits` ; `g.dispose()`
- [ ] **05.6/05.7** `ImageConverter.toMat` : copier les octets, réordonner ABGR → BGRA
- [ ] Test visuel : écrire le `Mat` en PNG et l'ouvrir (le fond doit être transparent, les accents corrects)
- [ ] Gérer une ligne plus large que l'image (`generique-accents.txt`) : réduire la police de cette ligne, ou couper en deux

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
