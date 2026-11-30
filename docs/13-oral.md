# 13 — Préparer l'oral

Le sujet demande de montrer : **organisation du code, principales classes, méthodes OpenCV utilisées, choix de
rendu, limites, pistes d'amélioration**, et de détailler les **jeux d'essai** ([tests.md](tests.md)).

## Trame proposée (≈ 15 min)
1. **Démo** (2 min) — l'IHM, un rendu en perspective avec son (préparé à l'avance : garder une vidéo déjà rendue en secours)
2. **Principe** (1 min) — la vidéo comme suite d'images ; schéma du pipeline ([architecture.md](architecture.md))
3. **Organisation du code** (2 min) — packages, moteur indépendant de l'IHM, CLI, tests
4. **Les étapes clés** (5 min)
   - lecture / écriture (VideoCapture, VideoWriter, fourcc)
   - calcul du défilement (formule + tests)
   - rendu du texte Java2D → Mat, alpha blending
   - perspective : choix des 4 points, schéma, avant/après
   - son : remux ffmpeg, cas sans audio
   - IHM : `Task`, progression, annulation
5. **Jeux d'essai** (2 min) — tableau de [tests.md](tests.md)
6. **Limites et améliorations** (2 min)
7. **Bonus voix IA** (1 min) — démo + éthique

## Méthodes OpenCV utilisées (à compléter au fil des étapes)
| Méthode | Où | Pourquoi |
|---|---|---|
| `VideoCapture`, `isOpened`, `get(CAP_PROP_*)`, `read`, `release` | `VideoProcessor` | lecture image par image |
| `VideoWriter`, `VideoWriter.fourcc`, `write` | `VideoProcessor` | écriture |
| `Mat.submat` / `rowRange`, `get`, `put`, `setTo` | `Compositor` | zone d'intérêt, accès aux pixels |
| `Core.split` / `merge` / `multiply` (si utilisés) | `Compositor` | alpha blending |
| `Imgproc.getPerspectiveTransform` | `PerspectiveWarper` | matrice d'homographie |
| `Imgproc.warpPerspective` | `PerspectiveWarper` | déformation du calque |
| `Imgcodecs.imwrite` | tests / debug | sauvegarde d'images |

## Limites (exemples, à adapter à ce que tu as réellement fait)
- Rendu non temps réel : X s pour une vidéo de 20 s en 720p (à mesurer)
- Codec dépendant de la build d'OpenCV (`avc1` souvent indisponible) → ré-encodage ffmpeg
- Une seule passe ffmpeg en plus = double écriture disque
- Perspective « plane » : pas de vraie caméra 3D, le texte loin peut devenir illisible
- Qualité de la voix clonée variable, synthèse lente sur CPU

## Améliorations (voir [idees.md](idees.md))
- Pipe direct vers ffmpeg (h264 + audio en une passe), pipeline multi-thread
- Aperçu en direct, contraste automatique du texte
- Balisage plus riche du générique (colonnes, logos)

## Checklist
- [ ] Captures d'écran : IHM, rendu droit, rendu perspective, schéma des 4 points
- [ ] [tests.md](tests.md) entièrement rempli
- [ ] Temps de rendu mesurés
- [ ] Répétition chronométrée
- [ ] Vidéos de démo prêtes hors-ligne (au cas où)
