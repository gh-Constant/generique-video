# 11 — Fonctionnalités optionnelles du sujet ✅

Chacune est indépendante : choisis selon le temps restant. ⭐ = effort.


> **Mise à jour : interface refaite.** Les captures ci-dessous montrent l'interface de cette étape. Depuis, la fenêtre a
> été réorganisée : aperçu toujours visible et recalculé tout seul (plus de bouton « Calculer »), durée du générique
> au lieu d'une vitesse, disposition de logiciel de montage (sources, inspecteur, frise, export à part). Voir
> [notions/interface-ergonomie.md](notions/interface-ergonomie.md). Le moteur (`Task`, liaisons, annulation) n'a pas
> changé.

## Checklist
- [x] **11.1 Couleur du texte** ⭐ — `ColorPicker` → `java.awt.Color` (`new Color((float) c.getRed(), …)`) → `RenderSettings`
- [x] **11.2 Choix de la police** ⭐ — `ComboBox` rempli avec `javafx.scene.text.Font.getFamilies()` ; vérifier que Java2D connaît
      la même police (`GraphicsEnvironment.getAvailableFontFamilyNames()`)
- [x] **11.3 Fondu vidéo → générique** ⭐⭐ — pendant N secondes avant `tStart`, assombrir progressivement la vidéo
      (`frame.convertTo(frame, -1, facteur, 0)` avec `facteur` de 1 à 0,4) pour faire ressortir le texte ;
      et/ou fondu d'apparition du texte (alpha global qui monte de 0 à 1)
- [x] **11.4 Export plusieurs formats** ⭐⭐ — `ComboBox` MP4 (H.264) / AVI (MJPG) / WebM (VP9 via ffmpeg) / GIF
      (ffmpeg `palettegen` + `paletteuse`) ; l'extension de sortie suit le format choisi
- [x] **11.5 Sauvegarde / rechargement des réglages** ⭐ — `SettingsStore` avec `java.util.Properties` ;
      chargement automatique au démarrage, sauvegarde à chaque rendu ; menu « Enregistrer sous… / Ouvrir… »
- [x] **11.6 Barre de progression avec annulation** ⭐ — fait à l'étape 09 si tu as suivi la checklist ✔
- [x] **11.7 Aperçu** ⭐⭐ (hors sujet mais très apprécié à l'oral) — un `Slider` de temps + `ImageView` qui affiche
      la frame à l'instant choisi avec le générique incrusté (`ImageConverter.toFxImage`) ; calcul dans une `Task`

## Indices
- 11.3 : faire le fondu **avant** l'incrustation, sinon on assombrit aussi le texte.
- 11.4 : le plus simple est de toujours produire un MP4 avec OpenCV, puis de convertir avec ffmpeg.
- 11.7 : `capture.set(Videoio.CAP_PROP_POS_FRAMES, n)` pour sauter à une frame.

## Questions possibles à l'oral
- Quelle option as-tu choisie et pourquoi ? Comment s'intègre-t-elle sans casser le moteur ?

---

## Solution expliquée (pour l'oral)

![Options et aperçu dans l'IHM](images/etape11-ihm-apercu.png)

### Découpage choisi
Toutes les options passent par **le même objet** : le record `RenderSettings` a gagné 3 champs
(`fontFamily`, `textColor`, `darkenVideo`). Le moteur ne sait rien de l'IHM : la CLI (`--color`, `--font-family`,
`--darken`) et l'IHM remplissent le même record. C'est la réponse à « comment l'option s'intègre sans casser le
moteur » : **un champ de plus dans le record, une ligne de plus dans `CreditsOverlay`**.

| Option | Où | Idée clé |
|---|---|---|
| 11.1 Couleur | `MainView.toAwt/toFx` | `javafx.scene.paint.Color` (composantes 0..1) ↔ `java.awt.Color` (0..255) |
| 11.2 Police | `MainView.fontFamilies()` | la liste vient de **Java2D** (c'est lui qui dessine), pas de JavaFX |
| 11.3 Fondu | `CreditsOverlay.darkenFactor` + `convertTo` | assombrir **avant** d'incruster |
| 11.4 Formats | `AudioRemuxer.arguments` | OpenCV produit toujours MP4/AVI, ffmpeg convertit |
| 11.5 Réglages | `SettingsStore` | `Properties` en UTF-8, valeur par défaut si clé absente ou fausse |
| 11.6 Annulation | `RenderTask` (étape 09) | déjà fait |
| 11.7 Aperçu | `VideoProcessor.preview` + `Task<Image>` | `CAP_PROP_POS_FRAMES` pour sauter à une image |

### 11.1 / 11.2 — Deux mondes graphiques
```java
// JavaFX : rouge, vert, bleu entre 0 et 1 (double). AWT : entre 0 et 255 (int) ou 0 et 1 (float).
static java.awt.Color toAwt(Color c) {
    return new java.awt.Color((float) c.getRed(), (float) c.getGreen(), (float) c.getBlue());
}
static Color toFx(java.awt.Color c) {
    return Color.rgb(c.getRed(), c.getGreen(), c.getBlue());
}
```
Le **cast en `float`** est obligatoire : `new java.awt.Color(double, double, double)` n'existe pas, et
`new Color(int,int,int)` avec 0 ou 1 donnerait du noir presque pur.

Pour la police, on liste `GraphicsEnvironment.getAvailableFontFamilyNames()` (Java2D) et non
`Font.getFamilies()` (JavaFX) : c'est **Java2D qui dessine le texte** (étape 05), donc proposer une police que
Java2D ne connaît pas donnerait silencieusement la police par défaut. On masque les polices « .XXX » internes de
macOS et on met en tête les 3 familles logiques `SansSerif / Serif / Monospaced`, présentes partout.

### 11.3 — Fondu : assombrir la vidéo avant le générique
```java
double darkenFactor(double t) {
    double fadeStart = scroll.startTime() - DARKEN_SECONDS;                 // 1,5 s avant le début du texte
    double progress = Math.min(1, Math.max(0, (t - fadeStart) / DARKEN_SECONDS)); // borné à [0, 1]
    return 1 - (1 - DARKEN_TO) * progress;                                   // 1 → 0,5
}
...
frameBgr.convertTo(frameBgr, -1, factor, 0);  // pixel = factor × pixel + 0, même type (-1)
```
- `convertTo(dst, type, alpha, beta)` applique `alpha·x + beta` à **chaque canal de chaque pixel**, avec
  saturation (jamais de valeur < 0 ou > 255). C'est la transformation affine de luminosité vue en TP.
- **Ordre** : on assombrit *puis* on incruste, sinon le texte jaune serait aussi assombri.
- Même modèle « fonction du temps » que le défilement (étape 04) : une rampe linéaire bornée avec `min/max`.

### 11.4 — Formats d'export
OpenCV ne sait écrire ni WebM ni GIF de façon fiable. Plutôt que d'ajouter des cas dans la boucle d'encodage, on
garde **un seul chemin** : OpenCV écrit toujours une vidéo temporaire (MP4, ou AVI si demandé), puis ffmpeg fait la
conversion pendant le remux de l'étape 08. Seuls les arguments changent selon l'extension de sortie :

| Sortie | Vidéo | Audio | Pourquoi |
|---|---|---|---|
| `.mp4` `.mov` | copie (ou `libx264` si mp4v) | copie / aac | lisible partout, rapide |
| `.avi` | MJPG (OpenCV) | aac | sans ffmpeg possible |
| `.webm` | `libvpx-vp9 -crf 34 -b:v 0 -deadline realtime` | `libopus` | le WebM n'accepte que VP8/VP9/AV1 + Vorbis/Opus |
| `.gif` | `fps=12,scale=…,split[a][b];[a]palettegen[p];[b][p]paletteuse` | **aucun** (un GIF est muet) | 256 couleurs max : on calcule une palette adaptée |

Le filtre GIF : `split` duplique le flux, une copie sert à **calculer la palette optimale** (`palettegen`),
l'autre est **convertie avec cette palette** (`paletteuse`). Sans ça, ffmpeg utilise une palette générique et le
dégradé de fond devient « en escalier ».

Mesures (`test-long-720p.mp4`, 20 s en 1280×720, générique long, `--perspective --darken`, temps mesuré avec
`time`, démarrage de Maven compris) :

| Format | Taille | Temps total | Codecs (ffprobe) |
|---|---|---|---|
| MP4 | 13,7 Mo | 6,1 s | h264 + aac |
| MOV | 13,8 Mo | 5,9 s | h264 + aac |
| WebM | 4,7 Mo | 7,5 s | vp9 + opus |
| GIF | 11,1 Mo | 11,7 s | gif (pas d'audio) |

Surprises : le WebM est **3 fois plus léger** que le MP4 (VP9 compresse mieux qu'H.264, au prix d'un encodage plus
lent) ; le GIF pèse presque autant que le MP4 alors qu'il n'a que 12 images/s, 640 px de large et pas de son :
un GIF compresse chaque image presque indépendamment (LZW), sans la prédiction entre images d'H.264/VP9.

### 11.5 — Sauvegarde des réglages
```java
p.setProperty("couleur", String.format("#%06X", s.textColor().getRGB() & 0xFFFFFF));
try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
    p.store(w, "Réglages de Générique vidéo");
}
```
- Fichier `~/.generique-video/reglages.properties` : rechargé au démarrage, réécrit à chaque rendu ; boutons
  « Enregistrer / Charger des réglages… » pour en garder plusieurs.
- `getRGB()` renvoie `0xAARRGGBB` : le masque `& 0xFFFFFF` enlève l'alpha pour écrire `#FFD43B`.
- Writer UTF-8 : avec un `OutputStream`, `Properties.store` écrit les accents en `\u00e9` (illisible à la main).
- `load` est **tolérant** : clé absente ou valeur fausse (`vitesse=abc`) → valeur par défaut. Un fichier abîmé
  ne doit jamais empêcher l'application de démarrer (testé par `valeursAbsentesOuInvalidesGardentLeDefaut`).

### 11.7 — Aperçu sans lancer le rendu
```java
long index = Math.max(0, Math.min(info.frameCount() - 1, Math.round(t * info.fps())));
capture.set(Videoio.CAP_PROP_POS_FRAMES, index);   // sauter directement à l'image voulue
capture.read(frame);
overlay.apply(frame, index / info.fps());           // EXACTEMENT le même code que le rendu
```
- Réutiliser `CreditsOverlay` garantit que l'aperçu = le rendu final (pas un second code qui pourrait diverger).
- Le calcul est fait dans une `Task<Image>` : ouvrir la vidéo et rendre le texte prend ~0,3 s, ce qui gèlerait
  la fenêtre sur le thread JavaFX. Une `Image` JavaFX peut être *créée* hors du thread FX ; seul
  `imageView.setImage` doit s'y faire (`setOnSucceeded` s'exécute sur le thread FX).
- Le slider va de 0 à la durée, placé par défaut à 80 % (là où le générique est visible).
- Le `Mat` renvoyé est libéré (`frame.release()`) juste après la conversion en `Image`.

### Ce que les tests ont révélé
| Cas | Résultat | Leçon |
|---|---|---|
| Capture d'écran de l'aperçu | panneau à moitié ouvert sur l'image | `TitledPane` est **animé** : `setAnimated(false)` pour les captures |
| Fenêtre trop petite avec l'aperçu ouvert | boutons du bas coupés | toute la vue est dans un `ScrollPane` |
| Export WebM, test automatique | log ffmpeg tronqué, codec non trouvé | on interroge `ffprobe` directement dans le test |
| Fichier de réglages avec `vitesse=abc` | défaut 60 px/s utilisé | tolérance voulue, testée |
| Aperçu demandé à t = durée exacte (précaution) | l'index vaudrait frameCount, image inexistante | on borne l'index à `frameCount − 1` |

Tests ajoutés : `SettingsStoreTest` (aller-retour, valeurs invalides) et `VideoProcessorOptionsTest`
(aperçu + assombrissement mesuré, export WebM avec son Opus, export GIF sans son).

![Options dans l'IHM](images/etape11-options.png)

### Réponses aux questions d'oral
- **Quelle option et pourquoi ?** Toutes celles du sujet ; l'aperçu en plus car il permet de régler vitesse,
  couleur et police sans attendre un rendu complet.
- **Comment s'intègre-t-elle sans casser le moteur ?** Un champ dans `RenderSettings` (record immuable,
  méthodes `withXxx`), lu par `CreditsOverlay` ou `AudioRemuxer`. Les anciens tests passent sans modification.

### Questions de vérification
1. Pourquoi assombrir la vidéo **avant** d'incruster le texte, et que ferait `convertTo(frame, -1, 0.5, 0)` à un
   pixel (200, 100, 40) ?
2. Pourquoi la conversion GIF a-t-elle besoin de deux passes (`palettegen` puis `paletteuse`) ?
3. Que se passe-t-il si le fichier de réglages contient `couleur=rouge` ? Où est-ce géré ?
