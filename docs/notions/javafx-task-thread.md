# JavaFX : ne pas bloquer l'interface avec Task

## Le thread JavaFX

Toute l'interface (dessin, clics, clavier) est gérée par **un seul thread** : le *JavaFX Application
Thread*. Si un clic sur « Lancer » exécute directement un traitement de 2 minutes, ce thread est
occupé pendant 2 minutes : la fenêtre ne se redessine plus, la barre de progression reste figée,
macOS affiche la roue multicolore. C'est explicitement interdit par le sujet.

Règle 1 : **le travail long se fait dans un autre thread**.
Règle 2 : **on ne touche aux contrôles JavaFX que depuis le thread JavaFX**.

## `javafx.concurrent.Task`

`Task<V>` est la classe prévue pour respecter ces deux règles.

```java
Task<Path> task = new Task<>() {
    @Override
    protected Path call() throws Exception {          // tourne dans le thread de fond
        for (int i = 0; i < total; i++) {
            if (isCancelled()) return null;            // bouton Annuler
            // ... travail ...
            updateProgress(i + 1, total);              // thread-safe
            updateMessage("Frame " + (i + 1) + "/" + total);
        }
        return sortie;
    }
};
```

- `updateProgress` / `updateMessage` peuvent être appelés depuis `call()` : JavaFX se charge de
  transmettre les valeurs au thread graphique (et regroupe les appels trop fréquents).
- **Jamais** `label.setText(...)` ou `progressBar.setProgress(...)` dans `call()`.

## Brancher l'interface

```java
progressBar.progressProperty().bind(task.progressProperty());
statusLabel.textProperty().bind(task.messageProperty());

task.setOnSucceeded(e -> { /* thread JavaFX : afficher "Terminé", task.getValue() */ });
task.setOnFailed(e -> { /* task.getException() → Alert d'erreur */ });
task.setOnCancelled(e -> { /* remettre l'IHM dans l'état initial */ });

Thread t = new Thread(task, "rendu-video");
t.setDaemon(true);      // le thread ne bloque pas la fermeture de l'application
t.start();
```

Ces trois callbacks s'exécutent **sur le thread JavaFX** : on peut y modifier les contrôles.
Pensez à `unbind()` avant de remettre une valeur à la main dans une propriété liée.

Pendant le rendu : désactiver les contrôles (`setDisable(true)`) pour éviter de lancer deux rendus.

## Annulation

`task.cancel()` (bouton Annuler) ne tue pas le thread : il positionne un drapeau. C'est au code de
`call()` (et donc au moteur, via `ProgressListener.isCancelled()`) de le consulter régulièrement,
par exemple à chaque frame, puis de s'arrêter **proprement** (`release()` des captures, suppression
du fichier temporaire).

## Et `Platform.runLater` ?

`Platform.runLater(() -> ...)` exécute un bout de code plus tard sur le thread JavaFX. Utile quand
on n'est pas dans une `Task` (ex. un callback d'une autre bibliothèque). Dans ce projet, `Task`
couvre presque tous les besoins ; si vous écrivez beaucoup de `runLater`, c'est souvent qu'il manque
un `bind`.

## Lien avec le moteur

Le moteur (`VideoProcessor`) ne connaît pas JavaFX : il reçoit un `ProgressListener`. `RenderTask`
fait le pont : son listener appelle `updateProgress`/`updateMessage` et renvoie `isCancelled()`.
Le même moteur est ainsi utilisable depuis la CLI (affichage console) et depuis l'IHM.

## Pour aller plus loin

- [Javadoc JavaFX — `Task`](https://openjfx.io/javadoc/25/javafx.graphics/javafx/concurrent/Task.html)
- [Javadoc JavaFX — `Platform`](https://openjfx.io/javadoc/25/javafx.graphics/javafx/application/Platform.html)
- [Oracle — Concurrency in JavaFX](https://docs.oracle.com/javafx/2/threads/jfxpub-threads.htm)
