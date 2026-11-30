package fr.constant.generique.io;

import fr.constant.generique.error.FichierIntrouvableException;
import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.model.CreditsText;

import java.nio.file.Path;

/**
 * Lit le fichier texte du générique (étape 02).
 *
 * <p>Règles du format (à respecter dans l'implémentation et les tests) :</p>
 * <ul>
 *   <li>encodage UTF-8 (accents !) ;</li>
 *   <li>une ligne du fichier = une ligne du générique ;</li>
 *   <li>une ligne vide = un espacement (on la garde) ;</li>
 *   <li>une ligne qui commence par « # » = un titre (on enlève le « # » et les espaces) ;</li>
 *   <li>les lignes vides au début et à la fin du fichier sont ignorées.</li>
 * </ul>
 */
public class CreditsReader {

    /**
     * @throws FichierIntrouvableException si le fichier n'existe pas / n'est pas lisible
     * @throws GeneriqueException          si le fichier est vide ou n'est pas en UTF-8
     */
    public CreditsText read(Path file) throws GeneriqueException {
        // TODO étape 02.1 — vérifier que le fichier existe (Files.isReadable)
        // TODO étape 02.2 — lire toutes les lignes en UTF-8 (Files.readAllLines)
        // TODO étape 02.3 — transformer chaque ligne en CreditLine (titre si commence par "#")
        // TODO étape 02.4 — retirer les lignes vides en tête / en fin, refuser un générique vide
        throw new UnsupportedOperationException("TODO étape 02 — voir docs/02-lire-generique.md");
    }
}
