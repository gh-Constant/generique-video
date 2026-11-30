package fr.constant.generique.voice;

import java.nio.file.Path;

/**
 * Un clip de voix placé sur la timeline de la vidéo.
 *
 * @param wav          fichier audio
 * @param startSeconds instant de début dans la vidéo finale
 * @param duration     durée (s)
 */
public record NarrationClip(Path wav, double startSeconds, double duration) {

    public double endSeconds() {
        return startSeconds + duration;
    }
}
