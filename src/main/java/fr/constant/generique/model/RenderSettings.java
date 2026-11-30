package fr.constant.generique.model;

import java.awt.Color;
import java.nio.file.Path;

/**
 * Tous les paramètres d'un rendu. Objet IMMUABLE (record) : on ne modifie jamais un réglage, on crée une
 * copie modifiée avec les méthodes withXxx(). Avantage : un rendu en cours ne peut pas voir ses réglages
 * changer sous ses pieds si l'utilisateur bouge un curseur pendant ce temps (thread de fond, étape 09).
 *
 * @param inputVideo vidéo d'entrée
 * @param creditsFile fichier texte du générique (UTF-8)
 * @param outputVideo vidéo de sortie (.mp4, .mov, .avi, .webm, .gif)
 * @param speedPxPerSec vitesse de défilement en pixels par seconde
 * @param fontSize taille de police en pixels
 * @param fontFamily nom de la police (ex. "SansSerif", "Futura")
 * @param textColor couleur du texte
 * @param mode générique droit ou en perspective
 * @param keepAudio recopier la bande son d'origine (via ffmpeg)
 * @param topWidthRatio perspective : largeur du haut du trapèze / largeur de l'image (0..1]
 * @param fadeRatio perspective : part haute de l'image où le texte s'efface [0..1[
 * @param darkenVideo assombrir progressivement la vidéo pendant le générique (étape 11.3)
 * @param narration faire lire le générique par une voix IA locale (étape 12)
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
        boolean darkenVideo,
        boolean narration) {

    /** Couleur jaune de la vidéo de démonstration. */
    public static final Color STAR_YELLOW = new Color(0xFF, 0xD4, 0x3B);

    public static RenderSettings defaults(Path input, Path credits, Path output) {
        return new RenderSettings(input, credits, output,
                60, 36, "SansSerif", STAR_YELLOW, CreditsMode.STRAIGHT, true,
                0.35, 0.25, false, false);
    }

    public RenderSettings withInputVideo(Path value) {
        return new RenderSettings(value, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily, textColor,
                mode, keepAudio, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withCreditsFile(Path value) {
        return new RenderSettings(inputVideo, value, outputVideo, speedPxPerSec, fontSize, fontFamily, textColor,
                mode, keepAudio, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withOutputVideo(Path value) {
        return new RenderSettings(inputVideo, creditsFile, value, speedPxPerSec, fontSize, fontFamily, textColor,
                mode, keepAudio, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withSpeed(double value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, value, fontSize, fontFamily, textColor, mode,
                keepAudio, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withFontSize(int value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, value, fontFamily, textColor,
                mode, keepAudio, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withFontFamily(String value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, value, textColor,
                mode, keepAudio, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withTextColor(Color value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily, value,
                mode, keepAudio, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withMode(CreditsMode value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily,
                textColor, value, keepAudio, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withKeepAudio(boolean value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily,
                textColor, mode, value, topWidthRatio, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withTopWidthRatio(double value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily,
                textColor, mode, keepAudio, value, fadeRatio, darkenVideo, narration);
    }

    public RenderSettings withFadeRatio(double value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily,
                textColor, mode, keepAudio, topWidthRatio, value, darkenVideo, narration);
    }

    public RenderSettings withDarkenVideo(boolean value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily,
                textColor, mode, keepAudio, topWidthRatio, fadeRatio, value, narration);
    }

    public RenderSettings withNarration(boolean value) {
        return new RenderSettings(inputVideo, creditsFile, outputVideo, speedPxPerSec, fontSize, fontFamily,
                textColor, mode, keepAudio, topWidthRatio, fadeRatio, darkenVideo, value);
    }

}
