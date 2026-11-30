package fr.constant.generique.video;

import fr.constant.generique.OpenCvLoader;
import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.voice.CloneVoiceEngine;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Étape 12 : rendu complet avec narration (moteur « test » de speak.py : bips, aucun modèle à télécharger). */
class VideoProcessorNarrationTest {

    @TempDir
    static Path dir;
    static final FfmpegRunner FFMPEG = new FfmpegRunner();
    static Path muette;
    static Path credits;

    @BeforeAll
    static void preparer() throws Exception {
        OpenCvLoader.load();
        System.setProperty("java.awt.headless", "true");
        credits = Files.writeString(dir.resolve("g.txt"), "# Réalisation\nAlice\n\nBob\n");
        assumeTrue(FFMPEG.isAvailable(), "ffmpeg absent");
        muette = dir.resolve("muette.mp4");
        FFMPEG.run(List.of("-y", "-f", "lavfi", "-i", "color=c=0x202020:size=320x240:rate=25", "-t", "6",
                "-pix_fmt", "yuv420p", muette.toString()));
    }

    private static VideoProcessor avecBips() {
        VideoProcessor p = new VideoProcessor();
        p.setVoiceEngine(new CloneVoiceEngine(CloneVoiceEngine.defaultPython(), CloneVoiceEngine.defaultScript(),
                null, "test"));
        return p;
    }

    @Test
    void videoMuetteAvecNarrationObtientUnePisteAudio() throws Exception {
        assumeTrue(CloneVoiceEngine.defaultPython() != null, "python3 absent");
        Path out = dir.resolve("narration.mp4");
        RenderSettings s = RenderSettings.defaults(muette, credits, out).withSpeed(80).withNarration(true);
        List<String> warnings = new ArrayList<>();
        avecBips().process(s, new ProgressListener() {
            @Override
            public void onProgress(long frame, long total, String message) {
            }

            @Override
            public void onWarning(String message) {
                warnings.add(message);
            }
        });
        // la vidéo d'origine est muette : la piste son finale ne contient que la voix (avertissement attendu)
        assertTrue(FFMPEG.hasAudio(out), "piste audio ajoutée par la narration");
        assertEquals(150, VideoProcessor.probe(out).frameCount(), 2);
        assertTrue(warnings.stream().anyMatch(w -> w.contains("pas de piste audio")), warnings.toString());
        // aucun fichier temporaire ne doit rester (vidéo muette, WAV...)
        try (var tmp = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
            assertFalse(tmp.anyMatch(p -> p.getFileName().toString().startsWith("generique-")
                    && Files.exists(p.resolve("voix"))), "dossier temporaire de la voix supprimé");
        }
    }

    @Test
    void narrationSansMoteurRefuseeAvantLeRendu() {
        Path out = dir.resolve("sans-moteur.mp4");
        RenderSettings s = RenderSettings.defaults(muette, credits, out).withKeepAudio(false).withNarration(true);
        GeneriqueException e = assertThrows(GeneriqueException.class,
                () -> new VideoProcessor().process(s, (f, t, m) -> { }));
        assertTrue(e.getMessage().contains("aucun moteur"), e.getMessage());
        assertFalse(Files.exists(out), "rien n'a été écrit");
    }

    @Test
    void gifIgnoreLaNarration() throws Exception {
        Path out = dir.resolve("anim.gif");
        RenderSettings s = RenderSettings.defaults(muette, credits, out).withSpeed(80).withKeepAudio(false)
                .withNarration(true);
        List<String> warnings = new ArrayList<>();
        new VideoProcessor().process(s, new ProgressListener() {
            @Override
            public void onProgress(long frame, long total, String message) {
            }

            @Override
            public void onWarning(String message) {
                warnings.add(message);
            }
        });
        assertTrue(Files.size(out) > 0);
        assertTrue(warnings.stream().anyMatch(w -> w.contains("GIF")), warnings.toString());
    }
}
