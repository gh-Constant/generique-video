# 11 — Fonctionnalités optionnelles du sujet

Chacune est indépendante : choisis selon le temps restant. ⭐ = effort.

## Checklist
- [ ] **11.1 Couleur du texte** ⭐ — `ColorPicker` → `java.awt.Color` (`new Color((float) c.getRed(), …)`) → `RenderSettings`
- [ ] **11.2 Choix de la police** ⭐ — `ComboBox` rempli avec `javafx.scene.text.Font.getFamilies()` ; vérifier que Java2D connaît
      la même police (`GraphicsEnvironment.getAvailableFontFamilyNames()`)
- [ ] **11.3 Fondu vidéo → générique** ⭐⭐ — pendant N secondes avant `tStart`, assombrir progressivement la vidéo
      (`frame.convertTo(frame, -1, facteur, 0)` avec `facteur` de 1 à 0,4) pour faire ressortir le texte ;
      et/ou fondu d'apparition du texte (alpha global qui monte de 0 à 1)
- [ ] **11.4 Export plusieurs formats** ⭐⭐ — `ComboBox` MP4 (H.264) / AVI (MJPG) / WebM (VP9 via ffmpeg) / GIF
      (ffmpeg `palettegen` + `paletteuse`) ; l'extension de sortie suit le format choisi
- [ ] **11.5 Sauvegarde / rechargement des réglages** ⭐ — `SettingsStore` avec `java.util.Properties` ;
      chargement automatique au démarrage, sauvegarde à chaque rendu ; menu « Enregistrer sous… / Ouvrir… »
- [ ] **11.6 Barre de progression avec annulation** ⭐ — fait à l'étape 09 si tu as suivi la checklist ✔
- [ ] **11.7 Aperçu** ⭐⭐ (hors sujet mais très apprécié à l'oral) — un `Slider` de temps + `ImageView` qui affiche
      la frame à l'instant choisi avec le générique incrusté (`ImageConverter.toFxImage`) ; calcul dans une `Task`

## Indices
- 11.3 : faire le fondu **avant** l'incrustation, sinon on assombrit aussi le texte.
- 11.4 : le plus simple est de toujours produire un MP4 avec OpenCV, puis de convertir avec ffmpeg.
- 11.7 : `capture.set(Videoio.CAP_PROP_POS_FRAMES, n)` pour sauter à une frame.

## Questions possibles à l'oral
- Quelle option as-tu choisie et pourquoi ? Comment s'intègre-t-elle sans casser le moteur ?
