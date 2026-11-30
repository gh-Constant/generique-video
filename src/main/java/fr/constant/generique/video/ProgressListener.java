package fr.constant.generique.video;

/**
 * Permet au moteur de signaler son avancement sans connaître JavaFX (étape 09).
 * La CLI affiche dans la console, l'IHM appelle updateProgress()/updateMessage() d'une Task.
 */
@FunctionalInterface
public interface ProgressListener {

    void onProgress(long frame, long totalFrames, String message);

    /** Le moteur doit le consulter régulièrement et s'arrêter proprement si vrai (bouton Annuler). */
    default boolean isCancelled() {
        return false;
    }
}
