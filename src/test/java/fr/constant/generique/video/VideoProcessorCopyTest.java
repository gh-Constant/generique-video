package fr.constant.generique.video;

import fr.constant.generique.OpenCvLoader;
import fr.constant.generique.error.SortieImpossibleException;
import fr.constant.generique.model.VideoInfo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.videoio.VideoWriter;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Étape 03 : recopie image par image. */
class VideoProcessorCopyTest {

    private static final ProgressListener SILENCE = (frame, total, message) -> { };

    @TempDir
    static Path dir;

    /** Petite vidéo de 10 images 64×48 fabriquée par le test lui-même (pas besoin de fichier externe en CI). */
    static Path source;

    @BeforeAll
    static void creerVideoSource() {
        OpenCvLoader.load();
        source = dir.resolve("source.avi");
        VideoWriter w = new VideoWriter(source.toString(), VideoWriter.fourcc('M', 'J', 'P', 'G'),
                10, new Size(64, 48), true);
        assertTrue(w.isOpened(), "MJPG devrait toujours être disponible");
        Mat img = new Mat(48, 64, CvType.CV_8UC3);
        for (int i = 0; i < 10; i++) {
            img.setTo(new Scalar(i * 25, 100, 200)); // une couleur différente par image
            w.write(img);
        }
        img.release();
        w.release();
    }

    @Test
    void copieAviVersAviGardeTailleFpsEtNombreDImages() throws Exception {
        Path out = dir.resolve("copie.avi");
        long written = new VideoProcessor().copy(source, out, SILENCE);

        assertEquals(10, written);
        VideoInfo info = VideoProcessor.probe(out);
        assertEquals(64, info.width());
        assertEquals(48, info.height());
        assertEquals(10.0, info.fps(), 0.01);
        assertEquals(10, info.frameCount());
    }

    @Test
    void creeLeDossierDeSortie() throws Exception {
        Path out = dir.resolve("sous/dossier/copie.avi");
        new VideoProcessor().copy(source, out, SILENCE);
        assertTrue(Files.size(out) > 0);
    }

    @Test
    void refuseDEcraserLEntree() {
        assertThrows(SortieImpossibleException.class,
                () -> new VideoProcessor().copy(source, source, SILENCE));
        assertTrue(Files.exists(source), "la vidéo d'entrée ne doit pas avoir été touchée");
    }

    @Test
    void dossierDeSortieImpossible() throws Exception {
        Path fichier = Files.writeString(dir.resolve("pas-un-dossier.txt"), "x");
        Path out = fichier.resolve("copie.avi"); // « pas-un-dossier.txt/copie.avi »
        assertThrows(SortieImpossibleException.class, () -> new VideoProcessor().copy(source, out, SILENCE));
    }

    @Test
    void progressionAppeleePourChaqueImage() throws Exception {
        long[] dernier = {0};
        new VideoProcessor().copy(source, dir.resolve("progression.avi"),
                (frame, total, message) -> dernier[0] = frame);
        assertEquals(10, dernier[0]);
    }

    /** Copie MP4 de la vraie vidéo de test ; ignoré si scripts/make-test-videos.sh n'a pas été lancé. */
    @Test
    void copieMp4DeLaVideoDeTest() throws Exception {
        Path video = Path.of("samples/videos/test.mp4");
        assumeTrue(Files.exists(video), "lancer scripts/make-test-videos.sh");

        Path out = dir.resolve("copie.mp4");
        assertEquals(125, new VideoProcessor().copy(video, out, SILENCE));
        VideoInfo info = VideoProcessor.probe(out);
        assertEquals(640, info.width());
        assertEquals(125, info.frameCount());
        assertEquals(5.0, info.durationSeconds(), 0.05);
        assertFalse(Files.size(out) == 0);
    }
}
