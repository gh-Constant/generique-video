package fr.constant.generique.error;

/** ffmpeg est absent ou a échoué (remux audio, narration). */
public class FfmpegException extends GeneriqueException {

    public FfmpegException(String message) {
        super(message);
    }

    public FfmpegException(String message, Throwable cause) {
        super(message, cause);
    }
}
