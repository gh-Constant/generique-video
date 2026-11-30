package fr.constant.generique.model;

/**
 * Propriétés d'une vidéo lues avec OpenCV (étape 01).
 *
 * @param width      largeur en pixels (Videoio.CAP_PROP_FRAME_WIDTH)
 * @param height     hauteur en pixels (Videoio.CAP_PROP_FRAME_HEIGHT)
 * @param fps        images par seconde (Videoio.CAP_PROP_FPS)
 * @param frameCount nombre de frames annoncé (Videoio.CAP_PROP_FRAME_COUNT) — peut être approximatif !
 */
public record VideoInfo(int width, int height, double fps, int frameCount) {

    /** Durée de la vidéo en secondes. */
    public double durationSeconds() {
        // TODO étape 01.4 — durée = nombre de frames / fps (attention à fps == 0)
        throw new UnsupportedOperationException("TODO étape 01.4 — voir docs/01-lire-video.md");
    }
}
