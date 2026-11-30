package fr.constant.generique.ui;

import fr.constant.generique.model.RenderSettings;
import javafx.concurrent.Task;

import java.nio.file.Path;

/**
 * Exécute le rendu vidéo HORS du thread JavaFX pour que la fenêtre reste réactive (étape 09).
 *
 * <p>call() tourne dans un thread de fond : interdiction d'y toucher aux contrôles JavaFX directement.
 * On communique avec l'IHM via updateProgress(), updateMessage() (thread-safe) et les
 * callbacks setOnSucceeded / setOnFailed / setOnCancelled (exécutés, eux, sur le thread JavaFX).</p>
 * Voir docs/notions/javafx-task-thread.md.
 */
public class RenderTask extends Task<Path> {

    private final RenderSettings settings;

    public RenderTask(RenderSettings settings) {
        this.settings = settings;
    }

    @Override
    protected Path call() throws Exception {
        // TODO étape 09.7 — new VideoProcessor().process(settings, listener) où le listener appelle
        //                   updateProgress(frame, total) et updateMessage(message), et renvoie isCancelled()
        throw new UnsupportedOperationException("TODO étape 09.7 — voir docs/09-interface-javafx.md");
    }
}
