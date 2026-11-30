package fr.constant.generique.error;

/** Le fichier de sortie ne peut pas être créé (dossier absent, droits, disque plein...). */
public class SortieImpossibleException extends GeneriqueException {

    public SortieImpossibleException(String message) {
        super(message);
    }

    public SortieImpossibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
