# 12 — Voix IA locale : le générique lu par ta voix (bonus)

## Objectif
Case « Narration IA » cochée → chaque ligne du générique est **lue au moment où elle passe au milieu de l'écran**,
avec une voix synthétisée **en local** (aucun service en ligne), idéalement **ta propre voix clonée**.
Le son d'origine baisse automatiquement pendant la voix.

## Notions
- [TTS local et clonage de voix](notions/tts-local-et-clonage.md) — modèles, licences, **éthique et droit**
- [`voice/README.md`](../voice/README.md) — installation du script Python

## ⚠️ Règle du projet
Uniquement des voix dont la personne a **donné son accord** : la tienne, celle de camarades d'accord.
Pas d'imitation de voix d'acteurs ou de personnes connues (droit à la voix / droit de la personnalité,
et le repo est public). Les échantillons (`voice/refs/`) et modèles (`voice/models/`) ne sont **jamais commités**.
Pour un effet « voix de bande-annonce », jouer sur le style : voix grave d'un camarade consentant,
débit lent, réverbération ffmpeg (`aecho`), baisse de hauteur (`asetrate` + `atempo`).

## Fichiers
- `voice/VoiceEngine.java` (interface) + `SayVoiceEngine`, `CloneVoiceEngine`, `PiperVoiceEngine`
- `voice/NarrationPlanner.java`, `audio/NarrationMixer.java`, `render/ScrollCalculator.timeWhenAt`
- `voice/speak.py` (Python), `voice/requirements.txt`

## Trois niveaux, du plus simple au plus ambitieux

| Niveau | Moteur | Ta voix ? | Données | Temps de mise en place |
|---|---|---|---|---|
| 0 | `say` macOS | non | aucune | 10 min |
| 1 | XTTS-v2 ou F5-TTS (clonage *zero-shot*) | **oui** | 10–30 s d'enregistrement | 1–2 h |
| 2 | Piper *fine-tuné* (vrai entraînement) | **oui**, très rapide ensuite | 30–60 min d'enregistrements | une journée (GPU / Colab conseillé) |

Commence par le niveau 0 pour construire toute la chaîne (planification + mixage), puis branche le niveau 1.
Le niveau 2 est une piste d'amélioration à présenter, pas une obligation.

## Checklist

### A. Chaîne complète avec `say` (niveau 0)
- [ ] **12.1** `SayVoiceEngine` : `say -v Thomas -o 001.wav --data-format=LEI16@22050 "texte"` ; durée avec
      `AudioSystem.getAudioInputStream(f).getFrameLength() / format.getFrameRate()`
- [ ] **12.4** `ScrollCalculator.timeWhenAt` (test `fonctionInverse`) puis `NarrationPlanner.plan` : début de chaque clip
      = instant où le centre de la ligne passe la ligne de lecture
- [ ] **12.5** Chevauchements : si un clip démarre avant la fin du précédent → le décaler et calculer la vitesse
      maximale qui éviterait tout chevauchement (« ralentir à 45 px/s pour que tout soit lu »)
- [ ] **12.6–12.8** `NarrationMixer` : `adelay` + `amix`, ducking du son d'origine, `-c:v copy`
- [ ] Brancher dans `VideoProcessor.process` après le remux (étape 08) quand `settings.narration()` est vrai
- [ ] IHM : case « Narration IA » + `ComboBox` des moteurs **disponibles** (`isAvailable()`)

### B. Ta voix clonée (niveau 1)
- [ ] Créer le venv et installer les dépendances (voir `voice/README.md`)
- [ ] S'enregistrer : 10–30 s, pièce calme, phrases variées → `voice/refs/moi.wav` (mono 22,05 kHz)
- [ ] **12.2** Compléter `voice/speak.py` (XTTS-v2) et le tester seul en ligne de commande
- [ ] **12.2** `CloneVoiceEngine` : écrire `lignes.json`, lancer le script **une fois** (`ProcessBuilder`), lire `manifest.json`
- [ ] IHM : choix du fichier de référence + case « J'ai l'accord de la personne enregistrée » (obligatoire pour activer)
- [ ] Mesurer le temps de synthèse par ligne sur ta machine (pour l'oral)

### C. Entraînement (niveau 2, optionnel)
- [ ] Enregistrer un corpus (≈ 300–600 phrases lues, voir la fiche notions) et le découper en clips + transcription
- [ ] Fine-tuner une voix Piper française existante (Colab GPU), exporter en `.onnx` dans `voice/models/`
- [ ] **12.3** `PiperVoiceEngine` avec ton modèle ; comparer qualité / vitesse avec XTTS

## Indices
- La synthèse est longue : elle se fait dans la `RenderTask` (thread de fond), avec `updateMessage("Synthèse vocale 3/12")`.
- Mettre les WAV dans un dossier temporaire (`Files.createTempDirectory`) supprimé à la fin.
- `adelay` prend des **millisecondes** et une valeur par canal : `adelay=1500|1500`.
- Ducking simple : `[0:a]volume=0.3[fond]` ; plus propre : `sidechaincompress` avec la voix comme signal de contrôle.
- Une ligne de titre peut être lue avec une pause plus longue avant (ajouter 300 ms au planning).

## Vérifier
```bash
scripts/check-env.sh --voice
voice/.venv/bin/python voice/speak.py --engine xtts --ref voice/refs/moi.wav --in /tmp/lignes.json --out-dir /tmp/voix
```
Puis un rendu complet avec narration de `generique-court.txt` sur `test-long-720p.mp4`.

## Questions possibles à l'oral
- Différence entre clonage *zero-shot* et *fine-tuning* ? Combien de données pour chacun ?
- Comment synchronises-tu la voix avec le défilement ? *(fonction inverse de `offsetY`)*
- Pourquoi un processus Python séparé plutôt que du Java ? Pourquoi en mode batch ?
- Quelles précautions éthiques et légales as-tu prises ?
