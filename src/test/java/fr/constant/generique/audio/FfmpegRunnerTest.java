package fr.constant.generique.audio;

import fr.constant.generique.error.FfmpegException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Étape 08 : appel de ffmpeg / ffprobe. Les tests qui ont besoin de ffmpeg sont ignorés s'il est absent. */
class FfmpegRunnerTest {

    @TempDir
    static Path dir;
    static final FfmpegRunner FFMPEG = new FfmpegRunner();
    static Path muette;
    static Path sonore;

    @BeforeAll
    static void videosDeTest() throws Exception {
        if (!FFMPEG.isAvailable()) {
            return;
        }
        muette = dir.resolve("muette.mp4");
        sonore = dir.resolve("sonore.mp4");
        FFMPEG.run(List.of("-y", "-f", "lavfi", "-i", "testsrc2=size=160x120:rate=25", "-t", "1",
                "-pix_fmt", "yuv420p", muette.toString()));
        FFMPEG.run(List.of("-y", "-f", "lavfi", "-i", "testsrc2=size=160x120:rate=25",
                "-f", "lavfi", "-i", "sine=frequency=440", "-t", "1", "-pix_fmt", "yuv420p", "-c:a", "aac",
                "-shortest", sonore.toString()));
    }

    @Test
    void executableAbsent() {
        FfmpegRunner absent = new FfmpegRunner("ffmpeg-qui-nexiste-pas");
        assertFalse(absent.isAvailable());
        FfmpegException e = assertThrows(FfmpegException.class, () -> absent.run(List.of("-version")));
        assertTrue(e.getMessage().contains("introuvable"), e.getMessage());
    }

    @Test
    void detectionDeLaPisteAudio() throws Exception {
        assumeTrue(FFMPEG.isAvailable(), "ffmpeg absent");
        assertTrue(FFMPEG.hasAudio(sonore));
        assertFalse(FFMPEG.hasAudio(muette));
    }

    @Test
    void codeDErreurTransformeEnException() {
        assumeTrue(FFMPEG.isAvailable(), "ffmpeg absent");
        FfmpegException e = assertThrows(FfmpegException.class,
                () -> FFMPEG.run(List.of("-i", dir.resolve("absent.mp4").toString(), "out.mp4")));
        assertTrue(e.getMessage().contains("ffmpeg a échoué"), e.getMessage());
    }

    @Test
    void argumentsDuRemux() {
        List<String> a = AudioRemuxer.arguments(Path.of("v.mp4"), Path.of("o.mp4"), Path.of("f.mp4"),
                false, 29 / (30000.0 / 1001), "copy");
        assertTrue(String.join(" ", a).startsWith("-y -itsscale 0.967633 -i v.mp4 -i o.mp4 -map 0:v:0 -map 1:a?"),
                String.join(" ", a));
        assertFalse(a.contains("-shortest"), "-shortest retirait la dernière image");
        List<String> muet = AudioRemuxer.arguments(Path.of("v.mp4"), null, Path.of("f.mp4"), false, 1, "copy");
        assertFalse(muet.contains("-itsscale") || muet.contains("1:a?") || muet.contains("-shortest"));
    }
}
