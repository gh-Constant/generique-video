package fr.constant.generique.error;

/** OpenCV n'arrive pas à ouvrir ou décoder la vidéo. */
public class VideoIllisibleException extends GeneriqueException {

    public VideoIllisibleException(String message) {
        super(message);
    }

    public VideoIllisibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
