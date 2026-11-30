package fr.constant.generique.video;

/**
 * Permet au moteur de signaler son avancement sans connaître JavaFX (étape 09).
 * La CLI affiche dans la console, l'IHM appelle updateProgress()/updateMessage() d'une Task.
 */
@FunctionalInterface
public interface ProgressListener {

    /**
     * @param frame       numéro de l'image traitée, ou -1 si l'avancement n'est pas mesurable (étape ffmpeg)
     * @param totalFrames nombre total estimé, ou -1 (progression « indéterminée »)
     */
    void onProgress(long frame, long totalFrames, String message);

    /**
     * Avertissement non bloquant (le traitement continue) : fps modifié, générique coupé, pas de son...
     * Par défaut on l'ignore ; la CLI l'affiche, l'IHM le montrera dans la barre d'état (étape 10).
     */
    default void onWarning(String message) {
    }

    /** Le moteur doit le consulter régulièrement et s'arrêter proprement si vrai (bouton Annuler). */
    default boolean isCancelled() {
        return false;
    }
}
