package fr.constant.generique.render;

/**
 * Calcule la position verticale du générique en fonction du temps (étape 04). Classe 100 % Java pur :
 * aucune dépendance à OpenCV ni JavaFX, donc très facile à tester (voir ScrollCalculatorTest).
 *
 * <p>Convention : {@code offsetY(t)} = ordonnée (en pixels, dans le repère de l'image vidéo) du HAUT du
 * bloc de texte. Au début du générique le texte est juste sous l'image (offsetY = hauteur de l'image) ;
 * à la fin, son bas vient de sortir par le haut (offsetY = -hauteur du texte).</p>
 */
public class ScrollCalculator {

    private final int frameHeight;
    private final int textHeight;
    private final double speedPxPerSec;
    private final double videoDuration;

    /**
     * @param frameHeight   hauteur de l'image vidéo (px)
     * @param textHeight    hauteur totale du bloc de texte rendu (px)
     * @param speedPxPerSec vitesse de défilement (px/s), strictement positive
     * @param videoDuration durée de la vidéo (s)
     */
    public ScrollCalculator(int frameHeight, int textHeight, double speedPxPerSec, double videoDuration) {
        // TODO étape 04.1 — valider les paramètres (IllegalArgumentException si vitesse <= 0, etc.)
        this.frameHeight = frameHeight;
        this.textHeight = textHeight;
        this.speedPxPerSec = speedPxPerSec;
        this.videoDuration = videoDuration;
    }

    /** Convertit une vitesse en « % de la hauteur d'image par seconde » en px/s. */
    public static double percentToPxPerSec(double percentPerSec, int frameHeight) {
        throw new UnsupportedOperationException("TODO étape 04.2 — voir docs/04-defilement.md");
    }

    /** Durée nécessaire pour que tout le texte traverse l'écran (s). */
    public double scrollDuration() {
        throw new UnsupportedOperationException("TODO étape 04.3 — voir docs/04-defilement.md");
    }

    /**
     * Instant (s) où le générique commence, pour qu'il se termine pile à la fin de la vidéo.
     * Si la vidéo est trop courte, renvoie 0 (le générique sera coupé : prévenir l'utilisateur).
     */
    public double startTime() {
        throw new UnsupportedOperationException("TODO étape 04.4 — voir docs/04-defilement.md");
    }

    /** Vrai si le générique est trop long pour la vidéo à cette vitesse. */
    public boolean isTruncated() {
        throw new UnsupportedOperationException("TODO étape 04.4 — voir docs/04-defilement.md");
    }

    /** Ordonnée du haut du texte à l'instant t (s). Avant startTime : texte sous l'image. */
    public double offsetY(double t) {
        throw new UnsupportedOperationException("TODO étape 04.5 — voir docs/04-defilement.md");
    }

    /** Vrai si au moins un pixel du texte est dans l'image à l'instant t. */
    public boolean isVisible(double t) {
        throw new UnsupportedOperationException("TODO étape 04.6 — voir docs/04-defilement.md");
    }

    /**
     * Fonction inverse : instant (s) où le point situé à {@code yInText} pixels du haut du texte
     * passe à l'ordonnée {@code yOnScreen} de l'écran. Sert à synchroniser la voix IA (étape 12).
     */
    public double timeWhenAt(double yInText, double yOnScreen) {
        throw new UnsupportedOperationException("TODO étape 12.4 — voir docs/12-voix-ia.md");
    }
}
