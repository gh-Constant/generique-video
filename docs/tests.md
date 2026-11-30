# Jeux d'essai

Exigés par le sujet : une vidéo courte, ≥ 2 fichiers texte, générique droit, générique en perspective,
conservation de la bande son, vidéo sans piste audio. Remplir au fur et à mesure.

## Données
| Fichier | Contenu | Pourquoi |
|---|---|---|
| `samples/videos/test.mp4` | 640×360, 25 fps, 5 s, **sans audio** | vidéo courte, cas sans son |
| `samples/videos/test-audio.mp4` | 640×360, 25 fps, 5 s, bip 440 Hz | conservation du son |
| `samples/videos/test-long-720p.mp4` | 1280×720, 30 fps, 20 s, audio | cas réaliste |
| `demo-video-out-2.mp4` | vidéo du sujet, 29,97 fps | fps non entier |
| `samples/credits/generique-court.txt` | 12 lignes | générique qui tient dans 5 s à vitesse élevée |
| `samples/credits/generique-long.txt` | titres `#`, lignes vides multiples | rendu des titres, troncature |
| `samples/credits/generique-accents.txt` | accents, ligne trop longue, emoji | robustesse du rendu |

(Regénérer les vidéos : `scripts/make-test-videos.sh`)

## Tests fonctionnels
Rejoués automatiquement par **`scripts/jeux-essai.sh`** (CLI + `ffprobe`), résultats du 30/11 sur un Mac M-series.
Temps = commande complète (lancement de Java compris).

| # | Vidéo | Texte | Mode | Son | Attendu | Obtenu | OK |
|---|---|---|---|---|---|---|---|
| T1 | test.mp4 | court | droit, 300 px/s | non | défilement complet sur la fin, 5 s, 125 frames | h264, 125 images, 25 fps, 5,00 s, pas de piste audio — 1,7 s | ✅ |
| T2 | test-long-720p.mp4 | long | droit, 160 px/s | oui | générique finit avec la vidéo, son présent | h264 + aac, 600 images, 30 fps, 20,00 s, aucun avertissement — 3,1 s | ✅ |
| T3 | test-long-720p.mp4 | long | perspective, 160 px/s | oui | trapèze, fondu en haut, son présent | h264 + aac, 600 images, 20,00 s ; trapèze et fondu visibles ([capture](images/etape07-perspective.png)) — 4,0 s | ✅ |
| T4 | test-audio.mp4 | court | perspective, 300 px/s | oui | bip audible dans la sortie (ffprobe : video + audio) | h264 + aac, 125 images, 5,00 s — 1,8 s | ✅ |
| T5 | test.mp4 | court | droit | oui (coché) | pas d'erreur, info « pas de piste audio » | vidéo produite + ⚠ « La vidéo d'origine n'a pas de piste audio : la vidéo finale sera muette. » | ✅ |
| T6 | test.mp4 | long | droit, 60 px/s | non | avertissement « générique coupé » | ⚠ « … sa fin sera coupée. Augmentez la vitesse à au moins 404 px/s. » | ✅ |
| T7 | demo-video-out-2.mp4 | accents | perspective, 80 px/s | oui | accents corrects, ligne longue gérée | h264 + aac, **617 images, 30000/1001 fps, 20,59 s** (cadence 29,97 conservée) ; « Ægir Ðoe-Çàrlès », « œuvre », « « » » et « ’ » corrects, ligne longue sur 2 lignes, emoji 🎬 dessiné par la police emoji de macOS — 4,3 s | ✅ |
| T8 | test-long-720p.mp4 | court | perspective, 60 px/s | narration `say` | voix synchronisée, son d'origine baissé | h264 + aac, 600 images, 20,00 s ; voix présente de 6 s à la fin, son d'origine intact avant (−32 dB) ; ⚠ « 8 phrase(s) retardée(s)… ralentissez à 20 px/s au plus » — 11,3 s | ✅ (voir remarque) |

Remarques :
- **T7** : la vidéo du sujet contient **déjà** un générique incrusté par le professeur ; le nôtre s'y superpose
  (normal : on traite la vidéo telle quelle). Pour une démo propre, utiliser `test-long-720p.mp4`.
- **T8** : la voix est bien placée et le ducking mesuré (fiche 12), mais avec des lignes serrées la voix ne peut pas
  suivre un texte qui défile à 60 px/s : l'application le signale et donne la vitesse conseillée.

## Tests d'erreur
| # | Situation | Attendu | Obtenu | OK |
|---|---|---|---|---|
| E1 | vidéo absente | message « introuvable » | « La vidéo « …/absente.mp4 » est introuvable ou n'est pas lisible. » | ✅ |
| E2 | `.txt` renommé en `.mp4` | message « vidéo illisible » | « Impossible de lire « faux.mp4 » : ce n'est pas une vidéo reconnue, ou le fichier est abîmé. » | ✅ |
| E3 | générique vide | message clair | « Le fichier de générique « vide.txt » est vide : ajoutez au moins une ligne de texte. » | ✅ |
| E4 | sortie dans un dossier non accessible en écriture | message « sortie impossible » | « Impossible de créer le dossier de sortie « /System/interdit ». » — en moins de 2 s, avant tout rendu | ✅ |
| E5 | ffmpeg introuvable | proposition de continuer sans son | moteur : `FfmpegException` « …décochez « Conserver la bande son » » levée **avant** le rendu (test `VideoProcessorAudioTest`, ffmpeg simulé absent) ; IHM : boîte « Continuer sans la bande son ? » puis relance (code `MainView.start`, non démontrable ici car ffmpeg est installé) | ✅ |
| E6 | annulation pendant le rendu | arrêt rapide, pas de fichier partiel | IHM : CANCELLED à l'image 179/600, et pendant la synthèse vocale à la ligne 7/25 ; aucun fichier de sortie, **aucun dossier temporaire** restant ([capture](images/etape13-annulation.png)) | ✅ |

Surprise d'E6 : la première vérification laissait un dossier temporaire. JavaFX passe la tâche à CANCELLED
**immédiatement**, mais le thread de rendu ne s'arrête qu'à sa prochaine vérification ; si l'application se ferme
juste après, la JVM tue ce thread *daemon* sans exécuter son `finally`. Correction : `App.stop()` appelle
`MainView.shutdown()`, qui annule et attend le thread (3 s au plus).

## Tests unitaires (JUnit)
| Classe de test | Ce qu'elle vérifie | Vert ? |
|---|---|---|
| `OpenCvSmokeTest` | OpenCV se charge | ✅ |
| `VideoInfoTest` | calcul de la durée | ✅ |
| `VideoProcessorProbeTest` | propriétés d'une vidéo, fichier absent, dossier, faux .mp4 | ✅ |
| `VideoProcessorCopyTest` | copie image par image, dossier créé, sortie = entrée refusée, dossier impossible | ✅ |
| `CreditsReaderTest` | format du fichier (titres, vides, BOM, CRLF, espaces insécables), erreurs (absent, vide, pas UTF-8) | ✅ |
| `TextRendererTest` | calque transparent, centres de lignes, marges, retour à la ligne, ABGR → BGRA | ✅ |
| `CompositorTest` | alpha 0 / 255 / 128, texte qui entre, qui sort, hors image | ✅ |
| `VideoProcessorRenderTest` | rendu complet : texte seulement sur la fin, avertissement si coupé | ✅ |
| `FfmpegRunnerTest` | ffmpeg absent, détection de piste audio, erreur ffmpeg, arguments du remux | ✅ |
| `VideoProcessorAudioTest` | son conservé + cadence 29,97 rétablie, vidéo sans son, ffmpeg absent, réécriture | ✅ |
| `MainViewTest` | validation des champs, nom de sortie proposé, messages d'erreur, règles du clonage de voix | ✅ |
| `ScrollCalculatorTest` | position en fonction du temps, visibilité, troncature, vitesse minimale, valeurs absurdes, inverse | ✅ |
| `PerspectiveWarperTest` | coins du trapèze, zone transparente hors trapèze, fondu, paramètres invalides | ✅ |
| `SettingsStoreTest` | réglages enregistrés puis relus à l'identique, clés absentes/invalides → défauts | ✅ |
| `VideoProcessorOptionsTest` | aperçu + assombrissement, export WebM (vp9 + opus), export GIF (sans son) | ✅ |
| `NarrationPlannerTest` | instant de lecture de chaque ligne, chevauchements, vitesse max, lignes après la fin | ✅ |
| `VoiceEnginesTest` | JSON, moteur `test` Python, clonage sans échantillon, annulation, `say`, Piper absent | ✅ |
| `NarrationMixerTest` | graphe de filtres ffmpeg (avec/sans son, mono), Opus en WebM, mixage réel à la bonne durée | ✅ |
| `VideoProcessorNarrationTest` | rendu complet avec voix, refus sans moteur, GIF sans narration | ✅ |

**Total : 87 tests JUnit, 0 échec** (`mvn verify`), dont ceux qui s'auto-désactivent sans ffmpeg / python3 / say.
En CI (Linux), 4 tests sont **sautés** : l'OpenCV d'openpnp pour Linux n'a pas de backend ffmpeg ; il ne lit pas le
H.264 et refuse un AVI Motion-JPEG qui contient une piste son. Les vidéos de test sont donc générées en MJPEG/AVI
(`TestVideos`), les sorties mesurées avec `ffprobe`, et le moteur écrit sa vidéo temporaire en AVI si le MP4 est
impossible (ffmpeg la convertit ensuite en H.264).

## Commandes utiles
```bash
scripts/jeux-essai.sh                      # rejoue T1–T8 et E1–E4, résultats dans le terminal
```
```bash
ffprobe -v error -show_entries stream=codec_type,codec_name,width,height,r_frame_rate -of compact out/x.mp4
ffprobe -v error -count_frames -show_entries stream=nb_read_frames -of csv=p=0 out/x.mp4
ffmpeg -v error -ss 3 -i out/x.mp4 -frames:v 1 out/capture.png      # capture d'une image pour le rapport
```
