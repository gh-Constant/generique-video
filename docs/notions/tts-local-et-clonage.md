# Synthèse vocale locale et clonage de voix

Objectif de l'étape [12](../12-voix-ia.md) : faire **lire le générique** par une voix générée sur la
machine, sans service en ligne, idéalement **ta propre voix**.

## Comment fonctionne un TTS moderne

```
texte ──► normalisation ──► phonèmes ──► modèle acoustique ──► spectrogramme ──► vocodeur ──► WAV
"3e année"  "troisième année"  /tʁwa.zjɛm/   (réseau de neurones)   (image du son)    (réseau)
```

- **Normalisation** : nombres, abréviations, sigles → mots.
- **Phonèmes** : la prononciation (outil type *espeak-ng*).
- **Modèle acoustique** : prédit un spectrogramme (énergie par fréquence au cours du temps).
- **Vocodeur** : transforme le spectrogramme en forme d'onde audible.

Les modèles récents fusionnent certaines étapes, mais l'idée reste la même.

## Trois façons d'obtenir « sa » voix

| Approche | Principe | Données nécessaires | Effort |
|---|---|---|---|
| **Clonage zero-shot** (XTTS-v2, F5-TTS) | un gros modèle imite une voix à partir d'un court extrait, **sans entraînement** | 10–30 s de voix propre | faible |
| **Fine-tuning** (entraîner Piper) | on ré-entraîne un petit modèle sur ta voix | 30 min à 1 h+ d'enregistrements transcrits | élevé (heures de calcul, GPU conseillé) |
| **Conversion de voix** (RVC) | une voix TTS quelconque est « repeinte » avec le timbre cible | ~10 min+ de voix | moyen |

Pour ce projet : **niveau 1 = clonage zero-shot** (rapide à obtenir), **niveau 2 = fine-tuning Piper**
si tu veux un modèle léger et rapide qui est vraiment « toi ».

## Ce qu'il faut attendre sur un Mac M-series (à vérifier chez toi)

Ordres de grandeur indicatifs, très variables selon le modèle, la version et la machine :

- **XTTS-v2 / F5-TTS** : chargement du modèle de quelques secondes à plusieurs dizaines de secondes ;
  génération plutôt de l'ordre de la seconde (ou plus) par phrase sur CPU, parfois mieux avec le
  backend MPS (GPU Apple) quand il est supporté. D'où le **mode batch** : on charge le modèle une seule
  fois pour toutes les lignes.
- **Piper** : très rapide (souvent plus rapide que le temps réel) même sur CPU.
- **Entraîner Piper** : réaliste sur un GPU NVIDIA (ou Google Colab), long et fragile sur Mac.

Mesure toi-même et note les temps dans `docs/tests.md` : c'est un bon argument à l'oral.

## Licences

- **XTTS-v2** : poids sous *Coqui Public Model License* → usage **non commercial** (OK pour un projet
  d'école). Le code est maintenu dans le paquet `coqui-tts`.
- **F5-TTS** : code sous licence MIT, mais les **poids** pré-entraînés sont en **CC-BY-NC** (non commercial).
- **Piper** : le projet d'origine (`rhasspy/piper`) est sous licence MIT ; sa suite maintenue
  (`OHF-Voice/piper1-gpl`) est sous GPL-3.0. Chaque voix pré-entraînée a **sa propre licence**
  (vérifier la fiche du modèle avant usage).

## Éthique & droit

- On ne clone **que des voix dont on a le consentement explicite** : la tienne, ou celle de camarades
  qui ont accepté (idéalement par écrit, pour cet usage précis).
- Imiter la voix d'un **acteur connu** (ou de toute personne) sans son autorisation est une **atteinte
  au droit de la personnalité** en France (la voix est un attribut de la personnalité, au même titre
  que l'image). Ce projet **ne prévoit pas** et **ne documente pas** ce cas, et le repo est public.
- Pour une « voix de bande-annonce », utiliser une voix pré-entraînée sous licence libre ou une voix
  consentante, et jouer sur le débit, la hauteur, la réverbération.
- **Jamais** d'échantillon de voix ni de modèle dans git : `voice/refs/` et `voice/models/` sont
  ignorés (`.gitignore`). Une voix clonée est une donnée personnelle.
- À l'oral et dans la vidéo : **indiquer que la voix est synthétique**.

## Intégration dans le projet

Java ne fait pas tourner le modèle lui-même : `CloneVoiceEngine` lance `voice/speak.py` avec
`ProcessBuilder` (comme ffmpeg), lit `manifest.json`, puis `NarrationPlanner` place chaque clip
et `NarrationMixer` mixe le tout avec ffmpeg. Voir [voice/README.md](../../voice/README.md).

## Pour aller plus loin

- [coqui-tts (XTTS-v2) — dépôt et documentation](https://github.com/idiap/coqui-ai-TTS)
- [F5-TTS — dépôt officiel](https://github.com/SWivid/F5-TTS)
- [Piper — TTS local rapide (projet d'origine, voix et doc d'entraînement)](https://github.com/rhasspy/piper)
