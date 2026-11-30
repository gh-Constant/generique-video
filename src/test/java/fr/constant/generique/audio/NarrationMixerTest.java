package fr.constant.generique.audio;

import fr.constant.generique.voice.NarrationClip;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Étape 12.6–12.8 : mixage de la voix avec ffmpeg. */
class NarrationMixerTest {

    @TempDir
    static Path dir;
    static final FfmpegRunner FFMPEG = new FfmpegRunner();
    static Path bip;

    /** Un bip de 0,5 s à 660 Hz, écrit en WAV PCM 16 bits avec javax.sound (comme ceux des moteurs de voix). */
    @BeforeAll
    static void creerUnBip() throws Exception {
        int rate = 22050;
        byte[] pcm = new byte[rate];  // 0,5 s × 22 050 échantillons × 2 octets
        for (int i = 0; i < rate / 2; i++) {
            short v = (short) (8000 * Math.sin(2 * Math.PI * 660 * i / rate));
            pcm[2 * i] = (byte) v;            // little-endian : octet de poids faible d'abord
            pcm[2 * i + 1] = (byte) (v >> 8);
        }
        AudioFormat format = new AudioFormat(rate, 16, 1, true, false);
        bip = dir.resolve("bip.wav");
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(pcm), format, rate / 2),
                AudioFileFormat.Type.WAVE, bip.toFile());
    }

    @Test
    void grapheSansSonDOrigine() {
        String g = NarrationMixer.filterGraph(List.of(new NarrationClip(bip, 1.5, 0.5)), 4, 0);
        assertTrue(g.startsWith("[1:a]aresample=48000,aformat=channel_layouts=mono,adelay=1500[c1];"), g);
        assertTrue(g.endsWith("apad,atrim=end=4.000[out]"), g);
        assertFalse(g.contains("sidechaincompress"), "pas de son d'origine : rien à baisser");
    }

    @Test
    void grapheAvecSonMonoDOrigine() {
        String g = NarrationMixer.filterGraph(List.of(new NarrationClip(bip, 0.25, 0.5),
                new NarrationClip(bip, 2, 0.5)), 3.5, 1);
        assertTrue(g.contains("adelay=250[c1]") && g.contains("adelay=2000[c2]"), g);
        assertTrue(g.contains("[c1][c2]amix=inputs=2:normalize=0"), g);
        assertTrue(g.contains("[0:a]aresample=48000,pan=stereo|c0=c0|c1=c0[orig]"), "mono recopié sans perte : " + g);
        assertTrue(g.contains("[orig][v1]sidechaincompress"), g);
    }

    @Test
    void argumentsWebmEnOpus() {
        List<String> args = NarrationMixer.arguments(Path.of("v.webm"), List.of(new NarrationClip(bip, 1, 0.5)),
                Path.of("o.webm"), 4, 2);
        assertEquals("libopus", args.get(args.indexOf("-c:a") + 1));
        assertEquals("copy", args.get(args.indexOf("-c:v") + 1));
    }

    @Test
    void mixageReelDuree() throws Exception {
        assumeTrue(FFMPEG.isAvailable(), "ffmpeg absent");
        Path video = dir.resolve("v.mp4");
        FFMPEG.run(List.of("-y", "-f", "lavfi", "-i", "color=c=black:size=160x120:rate=25",
                "-f", "lavfi", "-i", "sine=frequency=220", "-t", "3", "-pix_fmt", "yuv420p", "-c:a", "aac",
                video.toString()));
        Path out = dir.resolve("o.mp4");
        // Le 2e clip finit à 3,3 s, après la vidéo : il doit être coupé, la sortie fait toujours 3 s.
        new NarrationMixer(FFMPEG).mix(video, List.of(new NarrationClip(bip, 0.5, 0.5),
                new NarrationClip(bip, 2.8, 0.5)), out, 3.0);
        assertEquals(2, FFMPEG.audioChannels(out));
        String d = new ProcessBuilder(ffprobe(), "-v", "error", "-select_streams", "a:0", "-show_entries",
                "stream=duration", "-of", "csv=p=0", out.toString()).start().inputReader().readLine();
        assertEquals(3.0, Double.parseDouble(d), 0.05, "son coupé pile à la durée de la vidéo");
    }

    private static String ffprobe() {
        for (String d : new String[]{"/opt/homebrew/bin", "/usr/local/bin", "/usr/bin"}) {
            if (java.nio.file.Files.isExecutable(Path.of(d, "ffprobe"))) {
                return d + "/ffprobe";
            }
        }
        return "ffprobe";
    }
}
