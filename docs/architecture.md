# Architecture

## Le principe en une phrase

Une vidéo est une **suite d'images** : on lit chaque image, on calcule **où** doit être le générique à cet
instant, on le **dessine** dessus, on **écrit** l'image dans une nouvelle vidéo ; ffmpeg remet ensuite le **son**.

## Pipeline

```mermaid
flowchart TD
  subgraph Préparation["Préparation (une seule fois)"]
    TXT[generique.txt] --> CR[CreditsReader] --> CT[CreditsText]
    CT --> TR[TextRenderer<br/>Java2D] --> BI[BufferedImage ABGR<br/>tout le générique]
    BI --> IC[ImageConverter] --> LAYER[Mat BGRA<br/>calque du texte]
    VIN[vidéo d'entrée] --> PROBE[VideoProcessor.probe] --> VI[VideoInfo<br/>w, h, fps, frames]
    VI --> SC[ScrollCalculator]
    VI --> PW[PerspectiveWarper<br/>matrice 3×3]
  end

  subgraph Boucle["Boucle (pour chaque frame)"]
    READ[VideoCapture.read] --> T["t = index / fps"]
    T --> Y["y = ScrollCalculator.offsetY(t)"]
    Y --> MODE{mode ?}
    MODE -- droit --> OV[Compositor.overlayAt]
    MODE -- perspective --> CROP[calque à la taille de l'image] --> WARP[PerspectiveWarper.warp] --> BL[Compositor.blend]
    OV --> WRITE[VideoWriter.write]
    BL --> WRITE
  end

  LAYER --> OV
  LAYER --> CROP
  WRITE --> TMP[vidéo muette temporaire]
  TMP --> RMX[AudioRemuxer<br/>ffmpeg] --> OUT[vidéo finale]
  VIN --> RMX

  subgraph Bonus["Bonus étape 12 (synthèse AVANT la boucle, mixage APRÈS ffmpeg)"]
    CT --> VE[VoiceEngine] --> NP[NarrationPlanner] --> NM[NarrationMixer<br/>ffmpeg]
  end
  RMX -. si narration .-> NM
```

## Rôle de chaque classe

| Package | Classe | Rôle | Étape |
|---|---|---|---|
| racine | `App` | Point d'entrée JavaFX | 00 / 09 |
| | `Launcher` | `main` sans `Application` (jar, IDE) | 00 |
| | `CliMain` | Tester le moteur sans IHM | 01→08 |
| | `OpenCvLoader` | Charge la librairie native une fois | 00 |
| `model` | `VideoInfo` | Largeur, hauteur, fps, frames, durée | 01 |
| | `CreditLine`, `CreditsText` | Contenu du générique | 02 |
| | `RenderSettings`, `CreditsMode` | Tous les réglages (immuable) | 06 / 09 |
| `io` | `CreditsReader` | Lit le .txt UTF-8 | 02 |
| `render` | `ScrollCalculator` | Position du texte en fonction du temps (Java pur), et l'inverse (`timeWhenAt`) | 04 / 12 |
| | `TextRenderer`, `RenderedCredits` | Dessine le générique dans une image | 05 |
| | `ImageConverter` | BufferedImage ↔ Mat ↔ Image JavaFX | 05 |
| | `Compositor` | Alpha blending du texte sur la frame | 06 |
| | `PerspectiveWarper` | Homographie rectangle → trapèze + fondu | 07 |
| | `CreditsOverlay` | Tout ce qui est préparé une fois + `apply(image, t)` (assombrir, incruster) | 06 / 07 / 11 |
| `video` | `VideoProcessor` | Chef d'orchestre : boucle lecture/incrustation/écriture | 01 / 03 / 06 |
| | `ProgressListener` | Avancement + annulation, sans dépendre de JavaFX | 06 / 09 |
| `audio` | `FfmpegRunner` | Lance ffmpeg/ffprobe (ProcessBuilder) | 08 |
| | `AudioRemuxer` | Recopie l'audio d'origine, corrige la cadence, convertit (WebM, GIF) | 08 / 11 |
| | `NarrationMixer` | Mixe la voix IA avec le son | 12 |
| `voice` | `VoiceEngine` + `Say/Piper/CloneVoiceEngine` | Synthèse vocale locale (patron Stratégie) | 12 |
| | `NarrationPlanner`, `NarrationPlan`, `SpokenLine`, `NarrationClip` | Synchronise la voix avec le défilement | 12 |
| | `VoiceSupport` | Lancer un programme, durée d'un WAV, écrire du JSON | 12 |
| `ui` | `MainView` | Fenêtre et contrôles | 09 |
| | `Workspace`, `DockPanel`, `AppMenus` | Panneaux redimensionnables / repliables / fermables, barre de menus | ergonomie |
| | `MediaCard`, `Thumbnails` | Médias avec vignettes OpenCV (image du film, page de texte), glisser-déposer | ergonomie |
| | `PlayerTab`, `EditorTab` | Onglets : lecteur vidéo (javafx-media), éditeur du texte (enregistrement UTF-8) | ergonomie |
| | `Timeline`, `ExportSheet` | Frise multipiste (images du film), feuille d'export | ergonomie |
| | `AppTheme` + `generique.css` | Thème clair/sombre/système, couleurs maison par-dessus AtlantaFX | ergonomie |
| | `RenderTask` | `Task<Path>` : rendu hors thread JavaFX | 09 |
| | `Dialogs`, `Snapshot`, `DevRun` | Boîtes de dialogue, captures d'écran, pilotage automatique pour les essais | 09 / 10 |
| `settings` | `SettingsStore` | Sauvegarde des réglages | 11 |
| `error` | `GeneriqueException` + 6 sous-classes | Erreurs métier avec message lisible | 10 |

## Choix d'architecture à défendre à l'oral

1. **Moteur indépendant de l'IHM** : `video/`, `render/`, `audio/` n'importent jamais JavaFX. L'IHM passe un
   `ProgressListener`. Bénéfices : testable en CLI et en JUnit, réutilisable, pas de piège de thread.
2. **Rendu du texte une seule fois** : le texte ne change pas d'une frame à l'autre, seule sa position change.
   On le dessine une fois dans un grand calque, puis on ne fait que **découper** (ROI) et **mélanger** à chaque frame.
3. **Matrice de perspective calculée une fois** : les 4 points ne changent pas pendant le rendu.
4. **Java2D pour le texte** (pas `snapshot()` JavaFX) : utilisable depuis le thread de fond.
5. **Le temps vient de l'index de frame** (`t = i / fps`), pas d'une horloge : rendu déterministe, indépendant
   de la vitesse de la machine.
6. **ffmpeg en processus externe** pour l'audio : OpenCV ne gère pas le son ; on encapsule l'appel dans
   `FfmpegRunner` pour centraliser les erreurs.
7. **Voix IA = Stratégie** : `VoiceEngine` avec plusieurs implémentations ; l'appli marche même sans IA installée.

Synthèse complète pour l'oral : [DOSSIER-TECHNIQUE.md](DOSSIER-TECHNIQUE.md).
