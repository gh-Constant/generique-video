# 12 — Voix IA locale : le générique lu par ta voix (bonus) ✅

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
- [x] **12.1** `SayVoiceEngine` : `say -v Thomas -o 001.wav --data-format=LEI16@22050 "texte"` ; durée avec
      `AudioSystem.getAudioInputStream(f).getFrameLength() / format.getFrameRate()`
- [x] **12.4** `ScrollCalculator.timeWhenAt` (test `fonctionInverse`) puis `NarrationPlanner.plan` : début de chaque clip
      = instant où le centre de la ligne passe la ligne de lecture
- [x] **12.5** Chevauchements : si un clip démarre avant la fin du précédent → le décaler et calculer la vitesse
      maximale qui éviterait tout chevauchement (« ralentir à 45 px/s pour que tout soit lu »)
- [x] **12.6–12.8** `NarrationMixer` : `adelay` + `amix`, ducking du son d'origine, `-c:v copy`
- [x] Brancher dans `VideoProcessor.process` après le remux (étape 08) quand `settings.narration()` est vrai
- [x] IHM : case « Narration IA » + `ComboBox` des moteurs **disponibles** (`isAvailable()`)

### B. Ta voix clonée (niveau 1)
- [ ] Créer le venv et installer les dépendances (voir `voice/README.md`) — *à faire par toi : plusieurs Go (torch + modèle)*
- [ ] S'enregistrer : 10–30 s, pièce calme, phrases variées → `voice/refs/moi.wav` (mono 22,05 kHz) — *à faire par toi*
- [x] **12.2** Compléter `voice/speak.py` (XTTS-v2, F5-TTS, + moteur `test` sans IA) et le tester seul en ligne de commande
- [x] **12.2** `CloneVoiceEngine` : écrire `lignes.json`, lancer le script **une fois** (`ProcessBuilder`), relire les WAV
- [x] IHM : choix du fichier de référence + case « J'ai l'accord de la personne enregistrée » (obligatoire pour activer)
- [ ] Mesurer le temps de synthèse par ligne sur ta machine (pour l'oral) — *après l'installation*

### C. Entraînement (niveau 2, optionnel)
- [ ] Enregistrer un corpus (≈ 300–600 phrases lues, voir la fiche notions) et le découper en clips + transcription
- [ ] Fine-tuner une voix Piper française existante (Colab GPU), exporter en `.onnx` dans `voice/models/`
- [x] **12.3** `PiperVoiceEngine` écrit (non testé : Piper non installé) ; comparer qualité / vitesse avec XTTS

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

---

## Solution expliquée (pour l'oral)

![Synthèse vocale pendant le rendu](images/etape12-ihm-synthese.png)

### Ce qui marche, ce qui est testé
| Moteur | État | Testé ? |
|---|---|---|
| `SayVoiceEngine` (macOS) | complet | ✅ rendus réels, test JUnit (sauté hors Mac) |
| `CloneVoiceEngine` + `speak.py --engine test` (bips) | complet | ✅ JUnit, y compris en CI Linux |
| `CloneVoiceEngine` + `speak.py --engine xtts` | code écrit d'après l'API de coqui-tts | ❌ pas installé (torch + modèle ≈ 2–3 Go) |
| `CloneVoiceEngine` + `speak.py --engine f5` | code écrit d'après l'API de f5-tts | ❌ pas installé ; modèle de base surtout anglais |
| `PiperVoiceEngine` | code écrit d'après la doc de Piper | ❌ pas installé |

Honnêteté pour l'oral : toute la chaîne (synthèse → planification → mixage → vidéo) est prouvée avec `say` et
avec le moteur `test`. Le clonage est **branché** mais il faut installer le venv et enregistrer ta voix pour le
démontrer. Le moteur `test` existe justement pour tester le dialogue Java ↔ Python sans ces gigaoctets.

### Découpage choisi
```
credits.spokenLines() ──► VoiceEngine.synthesize ──► List<SpokenLine>  (un WAV + sa durée par ligne)
                                                          │
rendered.lineCenterY() + ScrollCalculator ──► NarrationPlanner.plan ──► NarrationPlan (clips + avertissements)
                                                          │
vidéo finalisée (étape 08) ──► NarrationMixer.mix (ffmpeg adelay + amix + sidechaincompress) ──► sortie
```
| Classe | Rôle | Pourquoi séparée |
|---|---|---|
| `VoiceEngine` (interface) | « transforme des lignes en WAV » | patron **Stratégie** : `VideoProcessor` ne connaît que l'interface |
| `SayVoiceEngine`, `CloneVoiceEngine`, `PiperVoiceEngine` | les 3 implémentations | ajouter un moteur ne touche à rien d'autre |
| `VoiceSupport` | lancer un programme, durée d'un WAV, JSON | code commun, une seule fois |
| `NarrationPlanner` | **quand** lire chaque ligne | 100 % calcul → testé sans son ni vidéo |
| `NarrationMixer` | assembler les sons avec ffmpeg | même principe que `AudioRemuxer` (étape 08) |

### 12.1 — Le moteur `say` et la durée d'un WAV
```java
// Le texte passe par un FICHIER (-f) : une ligne commençant par « - » serait prise pour une option.
VoiceSupport.run(List.of("/usr/bin/say", "-v", voice, "-f", txt.toString(), "-o", wav.toString(),
        "--file-format=WAVE", "--data-format=LEI16@22050"), line -> { }, progress, "say");
...
try (AudioInputStream in = AudioSystem.getAudioInputStream(wav.toFile())) {
    return in.getFrameLength() / (double) in.getFormat().getFrameRate();   // échantillons / (échantillons/s)
}
```
- `LEI16@22050` = entiers 16 bits *little-endian* à 22 050 Hz : le format WAV le plus simple, que `javax.sound`
  (inclus dans le JDK) sait lire. Tous les moteurs produisent ce format, `speak.py` compris.
- `isAvailable()` vérifie que la voix existe dans `say -v '?'` : une voix inconnue donne sinon l'erreur obscure
  `Opening output file failed: fmt?` (vu pendant les essais).
- Mesuré : ≈ 1 s par ligne, surtout le lancement de `say`.

### 12.2 — Dialogue Java ↔ Python
1. Java écrit `lignes.json` (`["Réalisation", "Alice", …]`) — un fichier plutôt que des arguments : accents,
   guillemets et longueur ne posent aucun problème. L'échappement JSON est fait à la main (`"` → `\"`, `\` → `\\`),
   testé par `jsonEchappeGuillemetsEtAntislash`.
2. Java lance **une seule fois** `python speak.py --engine xtts --ref moi.wav --in lignes.json --out-dir …`.
   Le modèle XTTS met plusieurs secondes à se charger : le recharger pour chaque ligne multiplierait le temps.
3. Pendant ce temps Java lit la sortie **ligne par ligne** : chaque `3/12 Réalisation` fait avancer la barre ; si
   l'utilisateur annule, `destroyForcibly()` tue Python immédiatement.
4. Python écrit `001.wav`, `002.wav`… Java les relit dans l'ordre et mesure leur durée lui-même : pas besoin de
   bibliothèque JSON côté Java.

Côté Python (`voice/speak.py`), les `import torch` / `from TTS.api import TTS` sont **dans** `load_engine` : le moteur
`test` fonctionne ainsi sans rien installer, et une bibliothèque manquante donne un message en français
(« bibliothèque manquante (No module named 'torch'). Installer : … »), vérifié.

### 12.4 — Quand lire chaque ligne : la fonction inverse
Le défilement donne la position en fonction du temps : `offsetY(t) = H − v·(t − tStart)`. Pour la voix on veut
l'inverse : **à quel instant** le centre de la ligne `yTexte` passe la ligne de lecture `yLecture` (70 % de la
hauteur) ? On résout `offsetY(t) + yTexte = yLecture` :

```
t = tStart + (H − yLecture + yTexte) / v          → ScrollCalculator.timeWhenAt(yTexte, yLecture)
```
Les `yTexte` viennent de `TextRenderer` (étape 05), qui note le centre de chaque ligne du fichier pendant le rendu :
le texte affiché et la voix utilisent **la même géométrie**, ils ne peuvent pas se désynchroniser.

En perspective, la ligne de lecture est mesurée dans le calque **avant** déformation : à l'écran elle apparaît un
peu plus haut (la perspective tasse le haut). C'est une approximation assumée.

### 12.5 — Chevauchements
```java
double ideal = scroll.timeWhenAt(centers.get(i), yReading);
double start = Math.max(ideal, previousEnd + GAP_SECONDS);   // on ne coupe jamais une phrase : on attend
...
max = Math.min(max, dy / (spoken.get(i - 1).durationSeconds() + GAP_SECONDS));   // v ≤ dy / (d + pause)
```
Deux lignes séparées de `dy` pixels passent la ligne de lecture à `dy / v` secondes d'écart. Pour que la phrase
précédente (durée `d`) ait fini : `dy / v ≥ d + pause`, donc `v ≤ dy / (d + pause)`. La vitesse conseillée est le
minimum sur toutes les paires de lignes.

**Surprise des essais** : avec `generique-court.txt` (lignes serrées, ≈ 43 px d'écart) et `say` (≈ 2 s par
phrase), la vitesse maximale est **20 px/s** ! Le texte défile bien plus vite qu'une voix ne lit : 8 phrases sur 9
sont retardées. L'application le dit clairement (« ralentissez à 20 px/s au plus ») ; les solutions sont de
ralentir, d'espacer le texte (lignes vides) ou de n'activer la narration que pour des génériques courts.

### 12.6–12.8 — Mixage ffmpeg (et deux bugs trouvés par la mesure)
Graphe produit pour 2 phrases et un son d'origine mono :
```
[1:a]aresample=48000,aformat=channel_layouts=mono,adelay=4000[c1];
[2:a]aresample=48000,aformat=channel_layouts=mono,adelay=6500[c2];
[c1][c2]amix=inputs=2:normalize=0,pan=stereo|c0=c0|c1=c0,apad,asplit=2[v1][v2];
[0:a]aresample=48000,pan=stereo|c0=c0|c1=c0[orig];
[orig][v1]sidechaincompress=threshold=0.02:ratio=8:attack=20:release=400[fond];
[fond][v2]amix=inputs=2:normalize=0:duration=first,apad,atrim=end=20.000[out]
```
| Filtre | Rôle |
|---|---|
| `adelay=4000` | décale le clip de 4 000 **ms** (unité piège : millisecondes, pas secondes) |
| `amix normalize=0` | additionne sans diviser le volume par le nombre d'entrées |
| `pan=stereo\|c0=c0\|c1=c0` | mono → stéréo en recopiant le canal (sans perte) |
| `asplit=2` | la voix sert deux fois : commande du compresseur + son à mélanger |
| `sidechaincompress` | **ducking** : le son d'origine baisse quand la voix dépasse le seuil |
| `apad,atrim=end=…` | durée exacte de la vidéo (plutôt que `-shortest`, qui avait coupé une image à l'étape 08) |

Pour vérifier, j'ai mesuré le volume (RMS) toutes les 0,5 s avec `astats` :

| Mesure | Avant correction | Après |
|---|---|---|
| son d'origine hors voix | −35 dB au lieu de −32 dB | −32 dB ✅ |
| dernière seconde (après la dernière phrase) | **silence** (−∞ dB) | −32 dB ✅ |
| bande 220 Hz (son d'origine) pendant la voix | — | −40 dB au lieu de −32 : baissé de 8 dB ✅ |

- **Bug 1, −3 dB partout** : la conversion automatique mono → stéréo de ffmpeg baisse chaque côté de 3 dB (loi de
  panoramique). Correction : `ffprobe` donne le nombre de canaux, et un son mono est recopié avec `pan`.
- **Bug 2, fin muette** : `sidechaincompress` s'arrête quand sa 2ᵉ entrée (la voix) se termine, emportant le son
  d'origine. Correction : `apad` sur la voix (silence infini) avant `asplit`.
- **Preuve du ducking** : avec le moteur `test` (bips à 660 Hz) on peut séparer les sons par fréquence :
  la bande 660 Hz passe de −58 à −13 dB pendant un bip, et la bande 220 Hz (son d'origine) descend en même temps
  de −32 à −40 dB, puis remonte entre deux bips.

### Intégration dans le moteur
Dans `VideoProcessor.process` : vérifications **avant** le rendu (moteur choisi et disponible, ffmpeg présent ;
GIF → narration ignorée avec un avertissement), synthèse **avant** l'incrustation (un moteur en panne est découvert
en quelques secondes, pas après tout le rendu), puis étape 08 vers un fichier intermédiaire et mixage vers la vraie
sortie. Tout (vidéo muette, WAV, intermédiaire) est dans **un** dossier temporaire supprimé dans le `finally`.

### Consentement (éthique et droit)
- L'IHM refuse de lancer un clonage sans échantillon **et** sans la case « J'ai l'accord de la personne
  enregistrée » ; cette case n'est **jamais mémorisée** (à recocher à chaque session). En ligne de commande, il faut
  l'option `--accord`.
- `voice/refs/` et `voice/models/` sont dans `.gitignore` : aucun échantillon ni modèle sur le dépôt public.
- Pas d'imitation de personnes connues : le droit à la voix fait partie du droit de la personnalité (art. 9 du
  Code civil), et diffuser une imitation sans accord est une atteinte.

### Tests ajoutés
| Classe | Ce qu'elle vérifie |
|---|---|
| `NarrationPlannerTest` | instant de lecture (calcul à la main), retard si chevauchement, vitesse max, lignes après la fin, incohérences |
| `VoiceEnginesTest` | JSON échappé, moteur `test` Python (durées), clonage sans échantillon refusé, annulation, `say`, Piper absent |
| `NarrationMixerTest` | graphe sans son / avec son mono, Opus pour WebM, mixage réel coupé pile à la durée |
| `VideoProcessorNarrationTest` | vidéo muette + narration → piste audio ajoutée, temporaires supprimés ; refus sans moteur ; GIF |
| `MainViewTest.narrationClonageExigeEchantillonEtAccord` | règles de l'IHM |

Commandes :
```bash
mvn -q compile exec:java -Dexec.args="render samples/videos/test-long-720p.mp4 samples/credits/generique-court.txt out/voix.mp4 --narration say"
mvn -q compile exec:java -Dexec.args="render … --narration test"                      # bips, sans IA
mvn -q compile exec:java -Dexec.args="render … --narration xtts:voice/refs/moi.wav --accord"  # après installation
```

### Réponses aux questions d'oral
- **Zero-shot ou fine-tuning ?** Zero-shot (XTTS, F5) : le modèle déjà entraîné imite une voix à partir de
  10–30 s d'écoute, sans rien réentraîner ; rapide à mettre en place, ressemblance correcte. Fine-tuning (Piper) :
  on continue l'entraînement sur 30–60 min de ta voix ; plus long (GPU), mais ensuite très rapide et fidèle.
- **Synchronisation ?** Avec la fonction inverse de `offsetY` (`timeWhenAt`) et les centres de lignes mesurés par
  le `TextRenderer` : même géométrie pour le texte et la voix.
- **Pourquoi Python séparé, en batch ?** Les modèles TTS n'existent qu'en Python ; un processus séparé isole
  ses gros besoins (torch) du programme Java, qui reste léger. Batch = le modèle est chargé une fois.
- **Précautions éthiques ?** Voir « Consentement » : accord obligatoire, rien de commité, pas de voix célèbres.

### Questions de vérification
1. Une ligne est à 300 px du haut du texte, l'image fait 720 px, la ligne de lecture est à 70 %, v = 60 px/s,
   tStart = 8 s. À quel instant est-elle lue ?
2. Pourquoi `adelay=1.5` ne décale-t-il pas le clip d'une seconde et demie ?
3. Que se passerait-il sans `normalize=0` avec un générique de 20 lignes ?
