package fr.constant.generique.video;

import fr.constant.generique.OpenCvLoader;
import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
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

/** Étape 08 : rendu complet avec son, sans son, cadence 29,97, ffmpeg absent. */
class VideoProcessorAudioTest {

    @TempDir
    static Path dir;
    static final FfmpegRunner FFMPEG = new FfmpegRunner();
    static Path avecSon;
    static Path sansSon;
    static Path credits;

    @BeforeAll
    static void preparer() throws Exception {
        OpenCvLoader.load();
        System.setProperty("java.awt.headless", "true");
        credits = Files.writeString(dir.resolve("g.txt"), "# Titre\nNom\n");
        if (!FFMPEG.isAvailable()) {
            return;
        }
        // 29,97 images/s (30000/1001) : le cas qui pose problème à OpenCV sur Mac
        // Entrées en Motion-JPEG/AVI : lisibles par OpenCV sur toutes les plateformes (voir TestVideos).
        avecSon = TestVideos.avi(FFMPEG, dir.resolve("avec-son.avi"), "testsrc2=size=320x240:rate=30000/1001",
                "sine=frequency=440", 3);
        sansSon = TestVideos.avi(FFMPEG, dir.resolve("sans-son.avi"), "testsrc2=size=320x240:rate=25", null, 2);
    }

    private static List<String> render(RenderSettings s, VideoProcessor p) throws Exception {
        List<String> warnings = new ArrayList<>();
        p.process(s, new ProgressListener() {
            public void onProgress(long f, long t, String m) { }
            public void onWarning(String m) { warnings.add(m); }
        });
        return warnings;
    }

    @Test
    void sonConserveEtCadenceCorrigee() throws Exception {
        assumeTrue(FFMPEG.isAvailable(), "ffmpeg absent");
        assumeTrue(TestVideos.openable(avecSon), "cet OpenCV ne lit pas un AVI avec son (build Linux sans ffmpeg)");
        Path out = dir.resolve("final.mp4");
        List<String> w = render(RenderSettings.defaults(avecSon, credits, out).withSpeed(400), new VideoProcessor());

        assertTrue(FFMPEG.hasAudio(out), "la piste audio doit être recopiée");
        VideoInfo in = VideoProcessor.probe(avecSon);
        // La sortie est en H.264 : on la mesure avec ffprobe (OpenCV ne sait pas la relire partout).
        int frames = TestVideos.frameCount(out);
        double fps = TestVideos.fps(out);
        // Sans correction, OpenCV écrit 29 (Mac, MP4) ou 30 (MJPG) images/s au lieu de 29,97 : la durée changerait.
        // On vérifie qu'aucune image n'est perdue et que la cadence, donc la durée, est rétablie.
        assertEquals(in.frameCount(), frames, "aucune image perdue");
        assertEquals(in.fps(), fps, 0.05, "cadence d'origine rétablie");
        assertEquals(in.durationSeconds(), frames / fps, 1 / in.fps(), "durée d'origine rétablie");
        assertTrue(w.isEmpty(), "aucun avertissement : " + w);
        try (var files = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
            assertFalse(files.anyMatch(f -> f.getFileName().toString().startsWith("generique-")),
                    "dossier temporaire supprimé");
        }
    }

    @Test
    void reRendreDansLeMemeFichierLEcrase() throws Exception {
        assumeTrue(FFMPEG.isAvailable(), "ffmpeg absent");
        Path out = dir.resolve("deux-fois.mp4");
        RenderSettings s = RenderSettings.defaults(sansSon, credits, out).withSpeed(400).withKeepAudio(false);
        render(s, new VideoProcessor());
        render(s, new VideoProcessor()); // AVFoundation refusait d'écrire dans un fichier existant
        assertTrue(Files.size(out) > 0);
    }

    @Test
    void videoSansPisteAudio() throws Exception {
        assumeTrue(FFMPEG.isAvailable(), "ffmpeg absent");
        Path out = dir.resolve("muet.mp4");
        List<String> w = render(RenderSettings.defaults(sansSon, credits, out).withSpeed(400), new VideoProcessor());
        assertFalse(FFMPEG.hasAudio(out));
        assertTrue(w.stream().anyMatch(m -> m.contains("pas de piste audio")), w.toString());
    }

    @Test
    void ffmpegAbsentAvecSonDemandeEchoueAvantLeRendu() {
        VideoProcessor sansFfmpeg = new VideoProcessor(new FfmpegRunner("ffmpeg-absent"));
        assumeTrue(FFMPEG.isAvailable(), "besoin d'une vidéo source");
        RenderSettings s2 = RenderSettings.defaults(sansSon, credits, dir.resolve("y.mp4"));
        FfmpegException e = assertThrows(FfmpegException.class, () -> render(s2, sansFfmpeg));
        assertTrue(e.getMessage().contains("décochez"), e.getMessage());
        assertFalse(Files.exists(dir.resolve("y.mp4")), "rien ne doit avoir été écrit");
    }
}
