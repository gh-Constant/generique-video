# 09 — Interface JavaFX ✅


> **Mise à jour : interface refaite.** Les captures ci-dessous montrent l'interface de cette étape. Depuis, la fenêtre a
> été réorganisée : aperçu toujours visible et recalculé tout seul (plus de bouton « Calculer »), durée du générique
> au lieu d'une vitesse, disposition de logiciel de montage (sources, inspecteur, frise, export à part). Voir
> [notions/interface-ergonomie.md](notions/interface-ergonomie.md). Le moteur (`Task`, liaisons, annulation) n'a pas
> changé.

## Objectif
Une fenêtre simple qui permet de tout régler et lancer le rendu, avec une barre de progression,
**sans jamais figer** la fenêtre.

## Notions
- [Thread JavaFX et Task](notions/javafx-task-thread.md) — obligatoire avant de commencer

## Fichiers
- `ui/MainView.java`, `ui/RenderTask.java`, `App.java`

## Maquette
```
┌ Générique vidéo ───────────────────────────────────────────┐
│ Vidéo d'entrée   [ /…/film.mp4                ] [Choisir…] │
│ Générique (.txt) [ /…/generique.txt           ] [Choisir…] │
│ Vidéo de sortie  [ /…/film-generique.mp4      ] [Choisir…] │
│ Vitesse          ──────●──────────  80 px/s                │
│ Taille police    ────●────────────  36 px                  │
│ Forme            (•) Droit   ( ) Perspective               │
│ Son              [x] Conserver la bande son d'origine      │
│                                                            │
│ [ Lancer ]  [ Annuler ]                                    │
│ ████████████░░░░░░░░░░░░  45 %   Incrustation 512/1140     │
└────────────────────────────────────────────────────────────┘
```

## Checklist
- [x] **09.1** `App.start` : `stage.setScene(new Scene(new MainView(stage).build()))`
- [x] **09.2** `GridPane` avec une ligne par réglage, `Insets`/`hgap`/`vgap` pour aérer
- [x] **09.3** `FileChooser` : filtres `*.mp4, *.avi, *.mov` / `*.txt` ; `showSaveDialog` pour la sortie ;
      proposer un nom de sortie par défaut (`film.mp4` → `film-generique.mp4`)
- [x] **09.4** `Slider` vitesse (20–300) et police (12–120) + `Label` lié à la valeur
- [x] **09.5** `RadioButton` ×2 dans un `ToggleGroup`, `CheckBox` son
- [x] **09.6** Bouton Lancer : construire un `RenderSettings` → `new RenderTask(settings)` → `new Thread(task)` daemon → `start()`
- [x] **09.7** `RenderTask.call()` : appeler le moteur avec un `ProgressListener` qui fait `updateProgress`/`updateMessage`
- [x] `progressBar.progressProperty().bind(task.progressProperty())`, idem pour le label d'état
- [x] Pendant le rendu : désactiver les contrôles (`disableProperty().bind(task.runningProperty())`)
- [x] `setOnSucceeded` → « Terminé » + bouton « Ouvrir la vidéo » (`getHostServices().showDocument(...)`)
- [x] `setOnFailed` → `Alert` avec `task.getException().getMessage()`
- [x] Bouton Annuler → `task.cancel()` ; le moteur s'arrête via `isCancelled()` et supprime le fichier partiel
- [x] Test : pendant un rendu long, déplacer/redimensionner la fenêtre → elle doit rester fluide

## Indices
- Tout ce qui touche un contrôle doit se faire sur le thread JavaFX. Dans `call()`, on n'a droit qu'aux `updateXxx()`.
- `updateProgress` peut être appelé à chaque frame : JavaFX regroupe les mises à jour, pas de souci de performance.
- Valider les champs **avant** de lancer (fichiers choisis, sortie ≠ entrée…) → étape 10.

## Vérifier
`mvn javafx:run`, faire un rendu de `test-long-720p.mp4` en perspective avec son, annuler un rendu en cours.

## Questions possibles à l'oral
- Pourquoi la fenêtre se fige-t-elle si on lance le traitement directement dans le gestionnaire du bouton ?
- Sur quel thread s'exécutent `call()`, `updateProgress()`, `setOnSucceeded` ?
- Comment fonctionne l'annulation ? Que se passe-t-il pour le fichier à moitié écrit ?

---

## Solution expliquée (pour l'oral)

Code : [`MainView`](../src/main/java/fr/constant/generique/ui/MainView.java),
[`RenderTask`](../src/main/java/fr/constant/generique/ui/RenderTask.java),
[`App`](../src/main/java/fr/constant/generique/App.java).
Lancer : `mvn javafx:run`.

| Pendant le rendu | Terminé | Annulé à 30 % |
|---|---|---|
| ![IHM pendant le rendu](images/etape09-ihm-rendu.png) | ![IHM rendu terminé](images/etape09-ihm-termine.png) | ![IHM rendu annulé](images/etape09-ihm-annule.png) |

### 1. Le problème : un seul thread pour dessiner la fenêtre
JavaFX dessine la fenêtre, gère les clics et les animations sur **un seul thread**, le *JavaFX Application Thread*.
Si le gestionnaire du bouton lançait directement le rendu (5 s à plusieurs minutes), ce thread serait occupé : plus
de redessin, plus de clics → fenêtre figée (« ne répond pas »). Il faut donc faire le rendu **dans un autre thread**,
et ne toucher à l'interface **que** depuis le thread JavaFX.

### 2. La solution : `Task<Path>` (javafx.concurrent)
```java
RenderTask task = new RenderTask(settings, new VideoProcessor(), this::addMessage);
progressBar.progressProperty().bind(task.progressProperty());   // la barre SUIT la tâche
statusLabel.textProperty().bind(task.messageProperty());
form.disableProperty().bind(task.runningProperty());            // formulaire grisé pendant le rendu
task.setOnSucceeded(e -> …);  task.setOnFailed(e -> …);  task.setOnCancelled(e -> …);
Thread t = new Thread(task, "rendu-video");  t.setDaemon(true);  t.start();
```
| Code | Thread | Peut toucher l'IHM ? |
|---|---|---|
| `RenderTask.call()` → tout le moteur | thread « rendu-video » | **non** |
| `updateProgress`, `updateMessage` (appelés dans `call`) | thread « rendu-video » | oui : ils transmettent eux-mêmes au thread JavaFX |
| `Platform.runLater(() -> …)` | exécuté plus tard sur le thread JavaFX | oui |
| `setOnSucceeded / Failed / Cancelled` | thread JavaFX | oui |

- **Le moteur ne connaît pas JavaFX** : `RenderTask` lui passe un `ProgressListener` qui traduit ses appels en
  `updateProgress`/`updateMessage`. Les avertissements passent par `Platform.runLater` (pas de méthode `updateXxx` pour ça).
- `updateProgress(-1, -1)` → barre **indéterminée** (animée) pendant l'étape ffmpeg, dont on ne connaît pas l'avancement.
- **Daemon** : un thread daemon ne retient pas la JVM ; fermer la fenêtre arrête l'application même si un rendu tourne.
  Revers découvert à l'étape 13 : la JVM le tue **sans exécuter ses `finally`** (fichiers temporaires restants) ;
  `App.stop()` annule donc le rendu et attend son thread 3 s au plus (`MainView.shutdown`).
- Les **liaisons** (`bind`) font le travail de mise à jour automatiquement. À la fin, `finish()` les défait (`unbind`)
  pour remettre l'interface dans son état normal.

### 3. L'annulation
1. Le bouton Annuler appelle `task.cancel()` → l'état de la tâche passe à CANCELLED et le thread est interrompu.
2. À l'image suivante, le moteur voit `progress.isCancelled()` vrai et lève `RenduAnnuleException`.
3. L'exception traverse les `finally` : capture, writer et calque libérés, fichier partiel et dossier temporaire supprimés.

Essai automatisé : annulation à 30 % → arrêt à l'image 179/600, **aucun fichier de sortie, aucun temporaire restant**.
Pendant l'étape ffmpeg, l'interruption tue le processus ffmpeg (`destroyForcibly`, étape 08).

### 4. Détails d'ergonomie
- Champs de chemin **non éditables** : on passe par « Choisir… » → pas de chemin mal tapé.
- Après le choix de la vidéo, la sortie est proposée automatiquement : `film.mp4` → `film-generique.mp4`.
- Les sélecteurs s'ouvrent dans le dossier de la vidéo déjà choisie.
- Curseurs avec leur valeur à côté, par **liaison** : `label.textProperty().bind(slider.valueProperty().asString("%.0f px/s"))`.
- « Lancer » est grisé tant qu'un fichier manque **et** pendant un rendu (défaut trouvé grâce à la capture d'écran :
  il était cliquable pendant le rendu, ce qui aurait lancé deux rendus en parallèle).
- Bouton « Ouvrir la vidéo » à la fin : `HostServices.showDocument` ouvre le lecteur par défaut du système.

### 5. Comment l'interface a été testée
Les tests JUnit ne peuvent pas cliquer. La classe [`DevRun`](../src/main/java/fr/constant/generique/ui/DevRun.java)
pilote la vraie fenêtre : elle remplit les champs, clique sur Lancer, éventuellement annule à 30 %, et enregistre des
captures (`scene.snapshot`) — ce sont les images ci-dessus.
```bash
mvn javafx:run -Djavafx.args="--fill samples/videos/test-long-720p.mp4 samples/credits/generique-long.txt out/ihm.mp4 --run --snapshot-mid mi.png --snapshot fin.png"
```
Note : la console affiche `can't fully enable headless mode` au démarrage : JavaFX a initialisé l'application macOS
avant qu'AWT (utilisé pour dessiner le texte) ne démarre. C'est sans conséquence, le texte est bien dessiné.

### Réponses aux questions d'oral
- **Pourquoi la fenêtre se fige-t-elle sans Task ?** Le thread JavaFX serait occupé par le rendu et ne pourrait plus
  redessiner ni traiter les clics.
- **Sur quel thread s'exécutent `call()`, `updateProgress()`, `setOnSucceeded` ?** `call()` sur le thread de fond ;
  `updateProgress` est appelé depuis le thread de fond mais transmet la valeur au thread JavaFX ; `setOnSucceeded`
  sur le thread JavaFX.
- **L'annulation ?** `cancel()` change l'état et interrompt ; le moteur vérifie `isCancelled()` à chaque image et
  sort par une exception ; les `finally` suppriment le fichier à moitié écrit.

### Ajout : thèmes AtlantaFX
L'apparence utilise maintenant AtlantaFX avec nos propres couleurs (thème clair/sombre/système), voir
[notions/atlantafx-themes.md](notions/atlantafx-themes.md).
Principe, code et piège du fond blanc : [notions/atlantafx-themes.md](notions/atlantafx-themes.md).
