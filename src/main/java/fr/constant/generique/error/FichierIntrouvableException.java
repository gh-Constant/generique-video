package fr.constant.generique.error;

/** Un fichier d'entrée n'existe pas ou n'est pas lisible. */
public class FichierIntrouvableException extends GeneriqueException {

    public FichierIntrouvableException(String message) {
        super(message);
    }

    public FichierIntrouvableException(String message, Throwable cause) {
        super(message, cause);
    }
}
