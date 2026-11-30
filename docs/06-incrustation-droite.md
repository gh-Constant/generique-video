# 06 — Incrustation droite → premier rendu complet 🎉

## Objectif
`render video.mp4 generique.txt out/rendu.mp4 --straight --no-audio` produit une vidéo où le générique
défile sur les dernières secondes.

## Notions
- [Alpha blending](notions/alpha-blending.md)
- ROI (`submat`) dans [Mat et images](notions/mat-et-images.md) : une sous-matrice **partage** la mémoire de la matrice mère

## Fichiers
- `render/Compositor.java`, `video/VideoProcessor.java` → `process(...)`

## Checklist
- [ ] **06.1** `overlayAt` : calculer les lignes visibles. Calque décalé de `offsetY` : il couvre
      `[offsetY, offsetY + hCalque[` ; l'image couvre `[0, H[` ; l'intersection donne
      `yDebutImage`, `yFinImage`, et les lignes correspondantes dans le calque (`yDebutImage − offsetY`…)
- [ ] **06.2** Intersection vide → rien ; sinon `frame.rowRange(a, b)` et `calque.rowRange(c, d)` (mêmes hauteurs !)
- [ ] **06.3/06.4** `blend` : `out = (a·texte + (255 − a)·fond) / 255` pour chaque canal B, G, R
- [ ] **06.5** Dans `process` : lire le générique, le rendre (largeur = largeur vidéo), convertir en `Mat` — **avant** la boucle
- [ ] **06.6** Créer le `ScrollCalculator` avec la hauteur du calque ; prévenir si `isTruncated()`
- [ ] **06.7** Boucle (copie de l'étape 03) : `t = i / fps` ; si `isVisible(t)` → `overlayAt(frame, calque, (int) Math.round(offsetY(t)))`
- [ ] Rendre avec `test.mp4` + `generique-court.txt`, puis `test-long-720p.mp4` + `generique-long.txt`
- [ ] Mesurer le temps de rendu (à citer à l'oral)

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
