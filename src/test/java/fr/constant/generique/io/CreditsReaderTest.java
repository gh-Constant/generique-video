package fr.constant.generique.io;

import fr.constant.generique.error.FichierIntrouvableException;
import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.model.CreditLine;
import fr.constant.generique.model.CreditsText;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Disabled("Activer à l'étape 02 (docs/02-lire-generique.md)")
class CreditsReaderTest {

    @TempDir
    Path dir;

    private Path write(String content) throws Exception {
        Path f = dir.resolve("generique.txt");
        Files.writeString(f, content, StandardCharsets.UTF_8);
        return f;
    }

    @Test
    void titresLignesVidesEtBords() throws Exception {
        CreditsText t = new CreditsReader().read(write("\n\n#  Réalisation\nÉlodie Çà\n\nFin\n\n"));
        assertEquals(List.of(
                new CreditLine("Réalisation", true),
                new CreditLine("Élodie Çà", false),
                new CreditLine("", false),
                new CreditLine("Fin", false)), t.lines());
        assertEquals(List.of("Réalisation", "Élodie Çà", "Fin"), t.spokenLines());
    }

    @Test
    void fichierAbsent() {
        assertThrows(FichierIntrouvableException.class,
                () -> new CreditsReader().read(dir.resolve("absent.txt")));
    }

    @Test
    void fichierVide() throws Exception {
        assertThrows(GeneriqueException.class, () -> new CreditsReader().read(write("\n  \n")));
    }
}
