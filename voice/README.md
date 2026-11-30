# voice/ — voix IA locale (étape 12)

Ce dossier contient la partie **Python** de la narration : un petit script, `speak.py`, qui transforme
une liste de lignes en fichiers WAV avec une voix **clonée localement** (XTTS-v2 ou F5-TTS).
Le programme Java (`CloneVoiceEngine`) l'appelle comme il appelle ffmpeg.

> `speak.py` est un **squelette** : la lecture des arguments, du JSON et l'écriture du manifeste
> fonctionnent ; le chargement du modèle et la synthèse sont des `TODO` à écrire à l'étape 12
> (voir [docs/12-voix-ia.md](../docs/12-voix-ia.md) et
> [docs/notions/tts-local-et-clonage.md](../docs/notions/tts-local-et-clonage.md)).

## Règle de consentement

On ne clone **que** des voix dont on a l'accord explicite : la tienne, ou celle de camarades qui ont
accepté. Pas de voix d'acteurs ou de personnalités. Les échantillons (`refs/`) et modèles (`models/`)
ne sont **jamais commités** (déjà dans `.gitignore`).

## Installation

```bash
brew install python@3.11            # les bibliothèques TTS suivent mal les Python trop récents
python3.11 -m venv voice/.venv
voice/.venv/bin/pip install --upgrade pip
voice/.venv/bin/pip install -r voice/requirements.txt
scripts/check-env.sh --voice
```

Le premier lancement télécharge les poids du modèle (plusieurs centaines de Mo à quelques Go) et
peut demander d'accepter la licence (XTTS-v2 : usage non commercial).

## Enregistrer un bon échantillon de référence

- 10 à 30 secondes de parole **naturelle** et variée (pas une liste de mots).
- Pièce calme, sans écho ni musique ; micro à 15–20 cm ; pas de saturation.
- Une seule voix, pas de silence long au début / à la fin.
- Convertir en WAV mono :

```bash
ffmpeg -i enregistrement.m4a -ac 1 -ar 22050 voice/refs/moi.wav
```

(22,05 kHz ou 24 kHz selon le modèle ; le script peut rééchantillonner.)

## Contrat d'appel de `speak.py` (mode batch)

Entrée : un fichier JSON contenant **une liste de chaînes** (les lignes non vides du générique) :

```json
["Projet programmation multimédia", "Réalisation", "Votre nom ici"]
```

Commande :

```bash
voice/.venv/bin/python voice/speak.py --engine xtts --ref voice/refs/moi.wav \
    --lang fr --in work/lignes.json --out-dir work/
```

Sortie dans `--out-dir` : `001.wav`, `002.wav`, ... et `manifest.json` :

```json
[
  {"text": "Projet programmation multimédia", "wav": "work/001.wav", "duration": 2.41},
  {"text": "Réalisation", "wav": "work/002.wav", "duration": 0.92}
]
```

Code de retour `0` = succès ; sinon message d'erreur en français sur la sortie d'erreur.
Le modèle est chargé **une seule fois** pour toutes les lignes (c'est l'intérêt du mode batch).

## Côté Java

`CloneVoiceEngine` écrit `lignes.json`, lance la commande ci-dessus avec `ProcessBuilder`
(en lisant la sortie pour éviter tout blocage), vérifie le code de retour puis lit `manifest.json`
pour construire les `SpokenLine`.

## Alternatives

- **Piper** (`PiperVoiceEngine`) : voix neuronales pré-entraînées très rapides, ou ton propre modèle
  après fine-tuning. Installation : `pip install piper-tts` dans le venv (ou binaire de la page du
  projet), puis télécharger un modèle `fr_FR-*.onnx` + son `.onnx.json` dans `voice/models/`.
  Test : `echo "Bonjour" | piper --model voice/models/fr_FR-xxx.onnx --output_file test.wav`.
- **macOS `say`** (`SayVoiceEngine`) : aucune installation, repli toujours disponible sur Mac.
  Voix françaises : `say -v '?' | grep fr_`.
