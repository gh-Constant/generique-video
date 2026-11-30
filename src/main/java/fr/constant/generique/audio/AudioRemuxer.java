package fr.constant.generique.audio;

import fr.constant.generique.error.FfmpegException;

import java.nio.file.Path;

/**
 * Recopie la piste audio de la vidéo originale dans la vidéo traitée (muette) produite par OpenCV (étape 08).
 *
 * <pre>
 * ffmpeg -y -i traitee-sans-audio.mp4 -i originale.mp4 \
 *        -map 0:v:0 -map 1:a? -c:v copy -c:a copy -shortest finale.mp4
 * </pre>
 * « 1:a? » : le ? évite l'échec si l'originale n'a pas d'audio.
 */
public class AudioRemuxer {

    private final FfmpegRunner ffmpeg;

    public AudioRemuxer(FfmpegRunner ffmpeg) {
        this.ffmpeg = ffmpeg;
    }

    /**
     * @param reencodeH264 vrai pour ré-encoder la vidéo en H.264 (libx264) au lieu de -c:v copy :
     *                     utile si OpenCV n'a pu écrire qu'en mp4v/MJPG (lecture plus compatible partout)
     */
    public void remux(Path silentVideo, Path originalVideo, Path output, boolean reencodeH264) throws FfmpegException {
        // TODO étape 08.7 — construire la liste d'arguments ci-dessus et appeler ffmpeg.run(...)
        throw new UnsupportedOperationException("TODO étape 08.7 — voir docs/08-bande-son.md");
    }
}
