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
| # | Vidéo | Texte | Mode | Son | Attendu | Obtenu | OK |
|---|---|---|---|---|---|---|---|
| T1 | test.mp4 | court | droit | non | défilement complet sur la fin, 5 s, 125 frames | | [ ] |
| T2 | test-long-720p.mp4 | long | droit | oui | générique finit avec la vidéo, son présent | | [ ] |
| T3 | test-long-720p.mp4 | long | perspective | oui | trapèze, fondu en haut, son présent | | [ ] |
| T4 | test-audio.mp4 | court | perspective | oui | bip audible dans la sortie (ffprobe : video + audio) | | [ ] |
| T5 | test.mp4 | court | droit | oui (coché) | pas d'erreur, info « pas de piste audio » | | [ ] |
| T6 | test.mp4 | long | droit | non | avertissement « générique coupé » | | [ ] |
| T7 | demo-video-out-2.mp4 | accents | perspective | oui | accents corrects, ligne longue gérée | | [ ] |
| T8 | test-long-720p.mp4 | court | perspective | narration IA | voix synchronisée, son d'origine baissé | | [ ] |

## Tests d'erreur
| # | Situation | Attendu | Obtenu | OK |
|---|---|---|---|---|
| E1 | vidéo absente | message « introuvable » | | [ ] |
| E2 | `.txt` renommé en `.mp4` | message « vidéo illisible » | | [ ] |
| E3 | générique vide | message clair | | [ ] |
| E4 | sortie dans un dossier non accessible en écriture | message « sortie impossible » | | [ ] |
| E5 | ffmpeg introuvable | proposition de continuer sans son | | [ ] |
| E6 | annulation pendant le rendu | arrêt rapide, pas de fichier partiel | | [ ] |

## Tests unitaires (JUnit)
| Classe de test | Ce qu'elle vérifie | Vert ? |
|---|---|---|
| `OpenCvSmokeTest` | OpenCV se charge | ✅ |
| `VideoInfoTest` | calcul de la durée | ✅ |
| `VideoProcessorProbeTest` | propriétés d'une vidéo, fichier absent, dossier, faux .mp4 | ✅ |
| `VideoProcessorCopyTest` | copie image par image, dossier créé, sortie = entrée refusée, dossier impossible | ✅ |
| `CreditsReaderTest` | format du fichier (titres, vides, BOM, CRLF), erreurs (absent, vide, pas UTF-8) | ✅ |
| `TextRendererTest` | calque transparent, centres de lignes, marges, retour à la ligne, ABGR → BGRA | ✅ |
| `CompositorTest` | alpha 0 / 255 / 128, texte qui entre, qui sort, hors image | ✅ |
| `VideoProcessorRenderTest` | rendu complet : texte seulement sur la fin, avertissement si coupé | ✅ |
| `FfmpegRunnerTest` | ffmpeg absent, détection de piste audio, erreur ffmpeg, arguments du remux | ✅ |
| `VideoProcessorAudioTest` | son conservé + cadence 29,97 rétablie, vidéo sans son, ffmpeg absent, réécriture | ✅ |
| `MainViewTest` | validation des champs, nom de sortie proposé, messages d'erreur | ✅ |
| `ScrollCalculatorTest` | position en fonction du temps, visibilité, troncature, vitesse minimale, valeurs absurdes, inverse | ✅ |
| `PerspectiveWarperTest` | coins du trapèze, zone transparente hors trapèze, fondu, paramètres invalides | ✅ |
| `SettingsStoreTest` | réglages enregistrés puis relus à l'identique, clés absentes/invalides → défauts | ✅ |
| `VideoProcessorOptionsTest` | aperçu + assombrissement, export WebM (vp9 + opus), export GIF (sans son) | ✅ |
| `NarrationPlannerTest` | instant de lecture de chaque ligne, chevauchements, vitesse max, lignes après la fin | ✅ |
| `VoiceEnginesTest` | JSON, moteur `test` Python, clonage sans échantillon, annulation, `say`, Piper absent | ✅ |
| `NarrationMixerTest` | graphe de filtres ffmpeg (avec/sans son, mono), Opus en WebM, mixage réel à la bonne durée | ✅ |
| `VideoProcessorNarrationTest` | rendu complet avec voix, refus sans moteur, GIF sans narration | ✅ |

## Commandes utiles
```bash
ffprobe -v error -show_entries stream=codec_type,codec_name,width,height,r_frame_rate -of compact out/x.mp4
ffprobe -v error -count_frames -show_entries stream=nb_read_frames -of csv=p=0 out/x.mp4
ffmpeg -v error -ss 3 -i out/x.mp4 -frames:v 1 out/capture.png      # capture d'une image pour le rapport
```
