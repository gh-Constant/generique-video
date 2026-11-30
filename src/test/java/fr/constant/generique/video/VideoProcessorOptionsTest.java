package fr.constant.generique.video;

import fr.constant.generique.OpenCvLoader;
import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.model.RenderSettings;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opencv.core.Core;
import org.opencv.core.Mat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Trouve ffprobe comme le fait FfmpegRunner (PATH ou Homebrew). */
final class FfmpegRunnerLocate {
    static String ffprobe() {
        for (String d : new String[]{"/opt/homebrew/bin", "/usr/local/bin", "/usr/bin"}) {
            if (Files.isExecutable(Path.of(d, "ffprobe"))) {
                return d + "/ffprobe";
            }
        }
        return "ffprobe";
    }
}

/** Étape 11 : assombrissement, aperçu, export WebM et GIF. */
class VideoProcessorOptionsTest {

    @TempDir
    static Path dir;
    static final FfmpegRunner FFMPEG = new FfmpegRunner();
    static Path video;
    static Path credits;

    @BeforeAll
    static void preparer() throws Exception {
        OpenCvLoader.load();
        System.setProperty("java.awt.headless", "true");
        credits = Files.writeString(dir.resolve("g.txt"), "# Titre\nNom\n");
        assumeTrue(FFMPEG.isAvailable(), "ffmpeg absent");
        video = dir.resolve("v.mp4");
        // fond gris uniforme (luminosité 128) + son : facile de mesurer l'assombrissement
        FFMPEG.run(List.of("-y", "-f", "lavfi", "-i", "color=c=0x808080:size=320x240:rate=25",
                "-f", "lavfi", "-i", "sine=frequency=440", "-t", "4", "-pix_fmt", "yuv420p", "-c:a", "aac",
                video.toString()));
    }

    private static double luminosite(Mat bgr) {
        return Core.mean(bgr).val[1]; // moyenne du canal vert ≈ luminosité sur du gris
    }

    @Test
    void apercuEtAssombrissement() throws Exception {
        RenderSettings s = RenderSettings.defaults(video, credits, dir.resolve("x.mp4")).withSpeed(200);
        Mat debut = new VideoProcessor().preview(s.withDarkenVideo(true), 0.1);
        Mat finNormal = new VideoProcessor().preview(s, 3.9);
        Mat finSombre = new VideoProcessor().preview(s.withDarkenVideo(true), 3.9);
        assertEquals(320, debut.cols());
        assertEquals(128, luminosite(debut), 4, "avant le générique : pas assombri");
        assertTrue(luminosite(finSombre) < luminosite(finNormal) * 0.7,
                "pendant le générique : nettement plus sombre (" + luminosite(finSombre) + " vs " + luminosite(finNormal) + ")");
        debut.release();
        finNormal.release();
        finSombre.release();
    }

    @Test
    void exportWebmAvecSonOpus() throws Exception {
        Path out = dir.resolve("g.webm");
        new VideoProcessor().process(RenderSettings.defaults(video, credits, out).withSpeed(200), (f, t, m) -> { });
        Process p = new ProcessBuilder(FfmpegRunnerLocate.ffprobe(), "-v", "error", "-show_entries",
                "stream=codec_name", "-of", "csv=p=0", out.toString()).redirectErrorStream(true).start();
        String codecs = new String(p.getInputStream().readAllBytes()).trim().replace('\n', ' ');
        assertEquals("vp9 opus", codecs);
    }

    @Test
    void exportGifSansSon() throws Exception {
        Path out = dir.resolve("g.gif");
        new VideoProcessor().process(RenderSettings.defaults(video, credits, out).withSpeed(200), (f, t, m) -> { });
        assertTrue(Files.size(out) > 1000);
        assertTrue(!FFMPEG.hasAudio(out), "un GIF n'a pas de son");
    }
}
