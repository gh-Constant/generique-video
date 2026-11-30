package fr.constant.generique.error;

/** Aucun codec vidéo utilisable pour écrire la sortie. */
public class CodecIndisponibleException extends GeneriqueException {

    public CodecIndisponibleException(String message) {
        super(message);
    }

    public CodecIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
