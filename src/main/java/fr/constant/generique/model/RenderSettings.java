package fr.constant.generique.model;

import java.awt.Color;
import java.nio.file.Path;

/**
 * Tous les paramètres d'un rendu. Objet immuable : on crée une copie modifiée avec les méthodes withXxx().
 *
 * @param inputVideo     vidéo d'entrée
 * @param creditsFile    fichier texte du générique (UTF-8)
 * @param outputVideo    vidéo de sortie
 * @param speedPxPerSec  vitesse de défilement en pixels par seconde
 * @param fontSize       taille de police en pixels
 * @param fontFamily     nom de la police (ex. "SansSerif", "Futura")
 * @param textColor      couleur du texte
 * @param mode           générique droit ou en perspective
 * @param keepAudio      recopier la bande son d'origine (via ffmpeg)
 * @param topWidthRatio  perspective : largeur du haut du trapèze / largeur de l'image (0..1)
 * @param fadeRatio      perspective : part haute de l'image où le texte s'efface (0..1)
 * @param narration      faire lire le générique par une voix IA locale (étape 12)
 */
public record RenderSettings(
        Path inputVideo,
        Path creditsFile,
        Path outputVideo,
        double speedPxPerSec,
        int fontSize,
        String fontFamily,
        Color textColor,
        CreditsMode mode,
        boolean keepAudio,
        double topWidthRatio,
        double fadeRatio,
        boolean narration) {

    /** Couleur jaune de la vidéo de démonstration. */
    public static final Color STAR_YELLOW = new Color(0xFF, 0xD4, 0x3B);

    public static RenderSettings defaults(Path input, Path credits, Path output) {
        return new RenderSettings(input, credits, output,
                60, 36, "SansSerif", STAR_YELLOW, CreditsMode.STRAIGHT, true,
                0.35, 0.25, false);
    }

    public RenderSettings withMode(CreditsMode m) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily,
                textColor, m, keepAudio, topWidthRatio, fadeRatio, narration);
    }

    public RenderSettings withSpeed(double pxPerSec) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, pxPerSec, fontSize, fontFamily,
                textColor, mode, keepAudio, topWidthRatio, fadeRatio, narration);
    }

    public RenderSettings withFontSize(int px) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, px, fontFamily,
                textColor, mode, keepAudio, topWidthRatio, fadeRatio, narration);
    }

    public RenderSettings withKeepAudio(boolean keep) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily,
                textColor, mode, keep, topWidthRatio, fadeRatio, narration);
    }

    // TODO étape 11 — ajouter withFontFamily, withTextColor, withNarration... si tu en as besoin dans l'IHM
}
