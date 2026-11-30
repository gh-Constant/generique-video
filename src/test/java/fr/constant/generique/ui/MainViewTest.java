package fr.constant.generique.ui;

import fr.constant.generique.model.RenderSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Étape 10 : validation des champs avant lancement (méthodes statiques, pas besoin d'écran). */
class MainViewTest {

    @TempDir
    Path dir;

    @Test
    void nomDeSortieProposeParDefaut() {
        assertEquals(Path.of("/films/vacances-generique.mp4"),
                MainView.defaultOutput(Path.of("/films/vacances.mov")));
    }

    @Test
    void validation() throws Exception {
        Path video = Files.writeString(dir.resolve("v.mp4"), "x");
        Path txt = Files.writeString(dir.resolve("g.txt"), "x");
        assertNull(MainView.validate(RenderSettings.defaults(video, txt, dir.resolve("out.mp4"))));
        assertTrue(MainView.validate(RenderSettings.defaults(dir.resolve("absente.mp4"), txt, dir.resolve("o.mp4")))
                .contains("n'existe pas"));
        assertTrue(MainView.validate(RenderSettings.defaults(video, dir.resolve("absent.txt"), dir.resolve("o.mp4")))
                .contains("n'existe pas"));
        assertTrue(MainView.validate(RenderSettings.defaults(video, txt, video)).contains("différent"));
        assertTrue(MainView.validate(RenderSettings.defaults(video, txt, dir.resolve("o.txt"))).contains(".mp4"));
    }

    @Test
    void messagesDErreur() {
        assertEquals("Fichier absent", Dialogs.userMessage(new fr.constant.generique.error.GeneriqueException("Fichier absent")));
        assertTrue(Dialogs.userMessage(new NullPointerException()).startsWith("Erreur inattendue"));
    }

    @Test
    void narrationClonageExigeEchantillonEtAccord(@TempDir Path dir) throws Exception {
        Path ref = Files.writeString(dir.resolve("moi.wav"), "x");
        assertNull(MainView.validateVoice(MainView.VOICE_SAY, "", false), "say : rien à fournir");
        assertTrue(MainView.validateVoice(MainView.VOICE_XTTS, "", true).contains("échantillon"));
        assertTrue(MainView.validateVoice(MainView.VOICE_XTTS, ref.toString(), false).contains("accord"));
        assertNull(MainView.validateVoice(MainView.VOICE_XTTS, ref.toString(), true));
    }
}
