# 09 — Interface JavaFX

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
- [ ] **09.1** `App.start` : `stage.setScene(new Scene(new MainView(stage).build()))`
- [ ] **09.2** `GridPane` avec une ligne par réglage, `Insets`/`hgap`/`vgap` pour aérer
- [ ] **09.3** `FileChooser` : filtres `*.mp4, *.avi, *.mov` / `*.txt` ; `showSaveDialog` pour la sortie ;
      proposer un nom de sortie par défaut (`film.mp4` → `film-generique.mp4`)
- [ ] **09.4** `Slider` vitesse (20–300) et police (12–120) + `Label` lié à la valeur
- [ ] **09.5** `RadioButton` ×2 dans un `ToggleGroup`, `CheckBox` son
- [ ] **09.6** Bouton Lancer : construire un `RenderSettings` → `new RenderTask(settings)` → `new Thread(task)` daemon → `start()`
- [ ] **09.7** `RenderTask.call()` : appeler le moteur avec un `ProgressListener` qui fait `updateProgress`/`updateMessage`
- [ ] `progressBar.progressProperty().bind(task.progressProperty())`, idem pour le label d'état
- [ ] Pendant le rendu : désactiver les contrôles (`disableProperty().bind(task.runningProperty())`)
- [ ] `setOnSucceeded` → « Terminé » + bouton « Ouvrir la vidéo » (`getHostServices().showDocument(...)`)
- [ ] `setOnFailed` → `Alert` avec `task.getException().getMessage()`
- [ ] Bouton Annuler → `task.cancel()` ; le moteur s'arrête via `isCancelled()` et supprime le fichier partiel
- [ ] Test : pendant un rendu long, déplacer/redimensionner la fenêtre → elle doit rester fluide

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
