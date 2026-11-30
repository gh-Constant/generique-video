package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.error.RenduAnnuleException;
import fr.constant.generique.video.ProgressListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Étape 12.1–12.3 : les moteurs de voix et le dialogue Java ↔ Python. */
class VoiceEnginesTest {

    @TempDir
    Path dir;

    private static final List<String> LIGNES = List.of("Réalisation", "Élise « Zoé » \"guillemets\" \\ fin");

    @Test
    void jsonEchappeGuillemetsEtAntislash() throws Exception {
        Path json = dir.resolve("l.json");
        VoiceSupport.writeJsonList(LIGNES, json);
        String s = Files.readString(json, StandardCharsets.UTF_8);
        assertTrue(s.contains("\"Réalisation\""), s);
        assertTrue(s.contains("\\\"guillemets\\\" \\\\ fin"), s);
    }

    @Test
    void moteurTestPython() throws Exception {
        CloneVoiceEngine engine = new CloneVoiceEngine(CloneVoiceEngine.defaultPython(),
                CloneVoiceEngine.defaultScript(), null, "test");
        assumeTrue(engine.isAvailable(), "python3 absent");
        List<SpokenLine> lines = engine.synthesize(LIGNES, dir, (f, t, m) -> { });
        assertEquals(2, lines.size());
        // moteur test : 0,05 s par caractère, entre 0,3 et 3 s ; « Réalisation » = 11 caractères → 0,55 s
        assertEquals(0.55, lines.get(0).durationSeconds(), 0.01);
        assertEquals(LIGNES.get(1), lines.get(1).text());
        assertTrue(Files.exists(dir.resolve("manifest.json")));
    }

    @Test
    void clonageSansEchantillonIndisponible() {
        CloneVoiceEngine engine = new CloneVoiceEngine(CloneVoiceEngine.defaultPython(),
                CloneVoiceEngine.defaultScript(), dir.resolve("absent.wav"), "xtts");
        assertFalse(engine.isAvailable());
        GeneriqueException e = assertThrows(GeneriqueException.class,
                () -> engine.synthesize(LIGNES, dir, (f, t, m) -> { }));
        assertTrue(e.getMessage().contains("voice/README.md"), e.getMessage());
    }

    @Test
    void annulationPendantLaSynthese() {
        CloneVoiceEngine engine = new CloneVoiceEngine(CloneVoiceEngine.defaultPython(),
                CloneVoiceEngine.defaultScript(), null, "test");
        assumeTrue(engine.isAvailable(), "python3 absent");
        ProgressListener annule = new ProgressListener() {
            @Override
            public void onProgress(long frame, long total, String message) {
            }

            @Override
            public boolean isCancelled() {
                return true;
            }
        };
        assertThrows(RenduAnnuleException.class, () -> engine.synthesize(LIGNES, dir, annule));
    }

    @Test
    void sayMacOs() throws Exception {
        SayVoiceEngine engine = SayVoiceEngine.french();
        assumeTrue(engine != null && engine.isAvailable(), "pas de voix française « say » (macOS uniquement)");
        List<SpokenLine> lines = engine.synthesize(List.of("-- Bonjour à tous"), dir, (f, t, m) -> { });
        assertTrue(lines.get(0).durationSeconds() > 0.5, "durée : " + lines.get(0).durationSeconds());
        assertFalse(new SayVoiceEngine("VoixQuiNExistePas").isAvailable());
    }

    @Test
    void piperAbsentIndisponible() {
        assertFalse(new PiperVoiceEngine(dir.resolve("piper"), dir.resolve("m.onnx")).isAvailable());
    }
}
