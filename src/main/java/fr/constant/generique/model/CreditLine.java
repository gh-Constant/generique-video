package fr.constant.generique.model;

/**
 * Une ligne du générique.
 *
 * @param text  le texte (vide pour une ligne d'espacement)
 * @param title vrai si la ligne est un titre (ligne commençant par « # » dans le fichier)
 */
public record CreditLine(String text, boolean title) {

    public boolean isBlank() {
        return text.isBlank();
    }
}
