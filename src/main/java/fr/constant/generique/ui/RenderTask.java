package fr.constant.generique.ui;

import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.video.ProgressListener;
import fr.constant.generique.video.VideoProcessor;
import javafx.application.Platform;
import javafx.concurrent.Task;

import java.nio.file.Path;
import java.util.function.Consumer;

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
    private final VideoProcessor processor;
    private final Consumer<String> warningSink;

    /**
     * @param warningSink reçoit les avertissements du moteur, appelé sur le thread JavaFX
     */
    public RenderTask(RenderSettings settings, VideoProcessor processor, Consumer<String> warningSink) {
        this.settings = settings;
        this.processor = processor;
        this.warningSink = warningSink;
    }

    @Override
    protected Path call() throws Exception {
        // 09.7 — le moteur ne connaît pas JavaFX : on lui passe un ProgressListener qui « traduit »
        // ses appels en mises à jour de la Task.
        return processor.process(settings, new ProgressListener() {
            @Override
            public void onProgress(long frame, long total, String message) {
                if (total < 0) {
                    updateProgress(-1, -1);    // valeur négative = barre « indéterminée » (animation)
                    updateMessage(message);
                } else {
                    // Math.max : frameCount n'est qu'une estimation, on peut dépasser le total annoncé.
                    updateProgress(frame, Math.max(total, frame));
                    // 12 — la synthèse vocale avance ligne par ligne, l'incrustation image par image.
                    String unit = message.startsWith("Synthèse") ? "ligne" : "image";
                    updateMessage(String.format("%s — %s %d / %d", message, unit, frame, total));
                }
            }

            @Override
            public void onWarning(String message) {
                // Pas de méthode « updateXxx » pour ça : on demande à JavaFX d'exécuter le code
                // sur SON thread, plus tard, avec Platform.runLater.
                Platform.runLater(() -> warningSink.accept(message));
            }

            @Override
            public boolean isCancelled() {
                return RenderTask.this.isCancelled(); // l'utilisateur a-t-il cliqué sur Annuler ?
            }
        });
    }
}
