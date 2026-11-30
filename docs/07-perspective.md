# 07 — Effet de perspective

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
- [ ] **07.1** `sourcePoints()` : les 4 coins dans l'ordre HG, HD, BD, BG
- [ ] **07.2** `destinationPoints()` : même ordre, trapèze centré
- [ ] **07.3** Constructeur : `matrix = Imgproc.getPerspectiveTransform(src, dst)` (une seule fois !)
- [ ] Activer `PerspectiveWarperTest` → vert
- [ ] **07.4** `warp` : `Imgproc.warpPerspective` avec bord transparent (`Scalar(0,0,0,0)`)
- [ ] **07.5** Fondu : multiplier l'alpha par une rampe 0 → 1 sur la hauteur `fadeRatio × h` (pré-calculer la rampe)
- [ ] Dans `process` : en mode perspective, à chaque frame
      1. créer un calque transparent de la taille de l'image (réutilisé, remis à zéro avec `setTo`)
      2. y copier la partie visible du générique (même calcul d'intersection qu'à l'étape 06)
      3. `warp` puis `Compositor.blend(frame, calqueDéformé)`
- [ ] Ajuster la vitesse : en perspective le texte « ralentit » visuellement en haut → tester 60–120 px/s
- [ ] Captures avant / après pour l'oral (`ffmpeg -ss 15 -i out/persp.mp4 -frames:v 1 out/persp.png`)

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
