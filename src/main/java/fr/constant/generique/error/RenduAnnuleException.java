package fr.constant.generique.error;

/** Levée par le moteur quand l'utilisateur a cliqué sur « Annuler » (étape 09). Ce n'est pas une vraie erreur. */
public class RenduAnnuleException extends GeneriqueException {

    public RenduAnnuleException() {
        super("Rendu annulé.");
    }
}
