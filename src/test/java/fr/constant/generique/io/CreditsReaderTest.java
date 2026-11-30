package fr.constant.generique.io;

import fr.constant.generique.error.FichierIntrouvableException;
import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.model.CreditLine;
import fr.constant.generique.model.CreditsText;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Étape 02 : format du fichier de générique et cas d'erreur. */
class CreditsReaderTest {

    @TempDir
    Path dir;

    private Path write(String content) throws Exception {
        Path f = dir.resolve("generique.txt");
        Files.writeString(f, content, StandardCharsets.UTF_8);
        return f;
    }

    private static CreditLine normal(String t) {
        return new CreditLine(t, false);
    }

    private static CreditLine titre(String t) {
        return new CreditLine(t, true);
    }

    private static final CreditLine VIDE = new CreditLine("", false);

    @Test
    void titresLignesVidesEtBords() throws Exception {
        CreditsText t = new CreditsReader().read(write("\n\n#  Réalisation\nÉlodie Çà\n\nFin\n\n"));
        assertEquals(List.of(titre("Réalisation"), normal("Élodie Çà"), VIDE, normal("Fin")), t.lines());
        assertEquals(List.of("Réalisation", "Élodie Çà", "Fin"), t.spokenLines());
    }

    @Test
    void plusieursLignesVidesAuMilieuSontGardees() throws Exception {
        CreditsText t = new CreditsReader().read(write("A\n\n\n\nB"));
        assertEquals(List.of(normal("A"), VIDE, VIDE, VIDE, normal("B")), t.lines());
    }

    @Test
    void espacesEtDiesesMultiples() throws Exception {
        CreditsText t = new CreditsReader().read(write("   #   Titre   \n## Sous-titre\n\t  Nom  \n#\nFin"));
        assertEquals(List.of(titre("Titre"), titre("Sous-titre"), normal("Nom"), VIDE, normal("Fin")), t.lines());
    }

    @Test
    void espacesInsecablesRetires() {
        // Piège découvert en relisant : strip() garde l'espace insécable (U+00A0). Le texte doit pourtant être centré.
        assertEquals(new CreditLine("Réalisation", true), CreditsReader.parseLine("\u00A0# Réalisation\u00A0"));
        assertEquals(new CreditLine("Nom", false), CreditsReader.parseLine("\u2003Nom\u00A0"));
    }

    @Test
    void finsDeLigneWindows() throws Exception {
        CreditsText t = new CreditsReader().read(write("# Titre\r\nNom\r\n"));
        assertEquals(List.of(titre("Titre"), normal("Nom")), t.lines());
    }

    @Test
    void bomUtf8Ignore() throws Exception {
        // ﻿ = BOM, ajouté au début du fichier par certains éditeurs Windows
        CreditsText t = new CreditsReader().read(write("﻿# Titre\nNom"));
        assertEquals(titre("Titre"), t.lines().get(0));
    }

    @Test
    void fichierAbsent() {
        assertThrows(FichierIntrouvableException.class,
                () -> new CreditsReader().read(dir.resolve("absent.txt")));
    }

    @Test
    void dossier() {
        assertThrows(FichierIntrouvableException.class, () -> new CreditsReader().read(dir));
    }

    @Test
    void fichierVide() throws Exception {
        assertThrows(GeneriqueException.class, () -> new CreditsReader().read(write("\n  \n#\n")));
    }

    @Test
    void fichierPasEnUtf8() throws Exception {
        Path f = dir.resolve("latin1.txt");
        Files.writeString(f, "Réalisation", StandardCharsets.ISO_8859_1); // « é » = 1 octet 0xE9
        GeneriqueException e = assertThrows(GeneriqueException.class, () -> new CreditsReader().read(f));
        assertTrue(e.getMessage().contains("UTF-8"), e.getMessage());
    }

    /** Les fichiers d'exemple du dépôt doivent toujours être lisibles. */
    @Test
    void fichiersExemples() throws Exception {
        CreditsReader reader = new CreditsReader();
        for (String nom : List.of("generique-court.txt", "generique-long.txt", "generique-accents.txt")) {
            CreditsText t = reader.read(Path.of("samples/credits", nom));
            assertTrue(t.lines().size() > 3, nom);
            assertTrue(!t.lines().get(0).isBlank() && !t.lines().get(t.lines().size() - 1).isBlank(), nom);
        }
    }
}
