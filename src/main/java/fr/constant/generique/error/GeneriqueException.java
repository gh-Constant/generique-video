package fr.constant.generique.error;

/**
 * Exception de base du projet. Le message doit être compréhensible par un utilisateur NON spécialiste
 * (il sera affiché tel quel dans une boîte de dialogue). Voir docs/10-erreurs.md.
 */
public class GeneriqueException extends Exception {

    public GeneriqueException(String message) {
        super(message);
    }

    public GeneriqueException(String message, Throwable cause) {
        super(message, cause);
    }
}
