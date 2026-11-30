package fr.constant.generique.video;

import fr.constant.generique.OpenCvLoader;
import fr.constant.generique.error.FichierIntrouvableException;
import fr.constant.generique.error.VideoIllisibleException;
import fr.constant.generique.model.VideoInfo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Étape 01 : lecture des propriétés d'une vidéo et cas d'erreur. */
class VideoProcessorProbeTest {

    @TempDir
    Path dir;

    @BeforeAll
    static void loadOpenCv() {
        OpenCvLoader.load();
    }

    @Test
    void fichierAbsent() {
        assertThrows(FichierIntrouvableException.class,
                () -> VideoProcessor.probe(dir.resolve("nexiste-pas.mp4")));
    }

    @Test
    void unDossierNEstPasUneVideo() {
        assertThrows(FichierIntrouvableException.class, () -> VideoProcessor.probe(dir));
    }

    @Test
    void texteRenommeEnMp4() throws Exception {
        Path faux = dir.resolve("faux.mp4");
        Files.writeString(faux, "ceci n'est pas une vidéo");
        assertThrows(VideoIllisibleException.class, () -> VideoProcessor.probe(faux));
    }

    /** Utilise la vidéo générée par scripts/make-test-videos.sh ; ignoré si elle n'existe pas (ex. en CI). */
    @Test
    void videoDeTest() throws Exception {
        Path video = Path.of("samples/videos/test.mp4");
        assumeTrue(Files.exists(video), "lancer scripts/make-test-videos.sh");

        VideoInfo info = VideoProcessor.probe(video);
        assertEquals(640, info.width());
        assertEquals(360, info.height());
        assertEquals(25.0, info.fps(), 1e-6);
        assertEquals(125, info.frameCount());
        assertEquals(5.0, info.durationSeconds(), 1e-6);
    }
}
