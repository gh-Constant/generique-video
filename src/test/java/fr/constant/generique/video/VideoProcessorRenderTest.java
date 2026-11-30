package fr.constant.generique.video;

import fr.constant.generique.OpenCvLoader;
import fr.constant.generique.model.RenderSettings;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.VideoWriter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Étape 06 : rendu complet sur une vidéo fabriquée par le test (fond gris foncé, 3 s, 10 images/s). */
class VideoProcessorRenderTest {

    @TempDir
    static Path dir;
    static Path source;
    static Path credits;

    @BeforeAll
    static void preparer() throws Exception {
        OpenCvLoader.load();
        System.setProperty("java.awt.headless", "true");
        source = dir.resolve("source.avi");
        VideoWriter w = new VideoWriter(source.toString(), VideoWriter.fourcc('M', 'J', 'P', 'G'),
                10, new Size(320, 240), true);
        Mat img = new Mat(240, 320, CvType.CV_8UC3, new Scalar(40, 40, 40));
        for (int i = 0; i < 30; i++) {
            w.write(img);
        }
        img.release();
        w.release();
        credits = Files.writeString(dir.resolve("generique.txt"), "# Titre\nNom\nFin\n");
    }

    /** Nombre de pixels « jaunes » (texte) dans chaque image de la vidéo. */
    private static List<Integer> pixelsJaunesParImage(Path video) {
        VideoCapture cap = new VideoCapture(video.toString());
        Mat frame = new Mat();
        List<Integer> counts = new ArrayList<>();
        byte[] px = null;
        while (cap.read(frame)) {
            if (px == null) {
                px = new byte[(int) frame.total() * 3];
            }
            frame.get(0, 0, px);
            int n = 0;
            for (int i = 0; i < px.length; i += 3) {
                int b = px[i] & 0xFF, g = px[i + 1] & 0xFF, r = px[i + 2] & 0xFF;
                if (r > 150 && g > 120 && b < 100) {
                    n++;
                }
            }
            counts.add(n);
        }
        frame.release();
        cap.release();
        return counts;
    }

    @Test
    void leGeneriqueApparaitSeulementSurLaFin() throws Exception {
        Path out = dir.resolve("rendu.avi");
        // texte ~150 px, image 240 px, 300 px/s → ~1,3 s de défilement → commence vers 1,7 s (image 17)
        RenderSettings s = RenderSettings.defaults(source, credits, out).withSpeed(300).withFontSize(30)
                .withKeepAudio(false); // vidéo de test sans son
        List<String> warnings = new ArrayList<>();
        new VideoProcessor().process(s, new ProgressListener() {
            public void onProgress(long f, long t, String m) { }
            public void onWarning(String m) { warnings.add(m); }
        });

        List<Integer> jaunes = pixelsJaunesParImage(out);
        assertEquals(30, jaunes.size(), "autant d'images qu'en entrée");
        assertEquals(0, jaunes.get(0), "pas de texte au début");
        assertEquals(0, jaunes.get(10), "pas de texte à 1 s");
        assertTrue(jaunes.subList(20, 28).stream().allMatch(n -> n > 50), "texte visible vers la fin : " + jaunes);
        assertTrue(warnings.isEmpty(), "aucun avertissement attendu : " + warnings);
    }

    @Test
    void avertitSiLeGeneriqueEstTropLong() throws Exception {
        RenderSettings s = RenderSettings.defaults(source, credits, dir.resolve("lent.avi")).withSpeed(20).withKeepAudio(false);
        List<String> warnings = new ArrayList<>();
        new VideoProcessor().process(s, new ProgressListener() {
            public void onProgress(long f, long t, String m) { }
            public void onWarning(String m) { warnings.add(m); }
        });
        assertTrue(warnings.stream().anyMatch(w -> w.contains("coupée")), warnings.toString());
    }
}
