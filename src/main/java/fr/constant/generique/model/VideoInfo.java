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

    /**
     * Durée de la vidéo en secondes = nombre d'images / images par seconde.
     * Exemple : 125 images à 25 fps → 5,0 s.
     *
     * @return la durée, ou 0 si le fps est inconnu (OpenCV renvoie 0 quand il ne sait pas le lire)
     */
    public double durationSeconds() {
        // Garde-fou : diviser par 0 donnerait Infinity (en double, Java ne lève pas d'exception),
        // valeur qui ferait ensuite échouer silencieusement tous les calculs de défilement.
        if (fps <= 0) {
            return 0.0;
        }
        // frameCount est un int, fps un double : la division se fait en double (pas de troncature).
        return frameCount / fps;
    }
}
