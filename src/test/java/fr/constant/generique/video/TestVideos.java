package fr.constant.generique.video;

import fr.constant.generique.audio.FfmpegRunner;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Fabrique les vidéos d'entrée des tests avec ffmpeg, dans un format que TOUTES les versions d'OpenCV savent lire.
 *
 * <p>Pourquoi pas du MP4/H.264 ? L'OpenCV fourni pour Linux par org.openpnp n'a pas de décodeur H.264 (pas de
 * backend ffmpeg) : en CI, il ne lisait aucune des vidéos de test. Le Motion-JPEG en AVI est décodé par OpenCV
 * lui-même, sur toutes les plateformes. Le son est en PCM (non compressé), que l'AVI accepte sans souci.</p>
 */
final class TestVideos {

    private TestVideos() {
    }

    /**
     * @param video  source vidéo lavfi, ex. "testsrc2=size=320x240:rate=25"
     * @param audio  source audio lavfi (ex. "sine=frequency=440") ou null pour une vidéo muette
     */
    static Path avi(FfmpegRunner ffmpeg, Path out, String video, String audio, double seconds) throws Exception {
        List<String> args = new ArrayList<>(List.of("-y", "-f", "lavfi", "-i", video));
        if (audio != null) {
            args.addAll(List.of("-f", "lavfi", "-i", audio));
        }
        args.addAll(List.of("-t", String.valueOf(seconds), "-c:v", "mjpeg", "-q:v", "3", "-pix_fmt", "yuvj420p"));
        if (audio != null) {
            args.addAll(List.of("-c:a", "pcm_s16le"));
        }
        args.add(out.toString());
        ffmpeg.run(args);
        return out;
    }

    /**
     * Vrai si OpenCV sait ouvrir cette vidéo ICI. Sous Linux, le lecteur MJPEG intégré d'OpenCV (openpnp, sans
     * ffmpeg) refuse un AVI qui contient AUSSI une piste son : les tests qui ont besoin d'une entrée avec son sont
     * alors sautés (assumeTrue) au lieu d'échouer. Ils tournent sur Mac et Windows.
     */
    static boolean openable(Path video) {
        try {
            VideoProcessor.probe(video);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Nombre d'images d'une vidéo, compté par ffprobe. Les SORTIES sont en H.264, qu'OpenCV ne sait pas forcément
     * relire (Linux) : on les vérifie donc avec ffprobe, l'outil de référence.
     */
    static int frameCount(Path video) throws Exception {
        return Integer.parseInt(ffprobe(video, "-count_frames", "-show_entries", "stream=nb_read_frames"));
    }

    /** Cadence (images/s) d'une vidéo selon ffprobe, ex. « 30000/1001 » → 29,97. */
    static double fps(Path video) throws Exception {
        String[] r = ffprobe(video, "-show_entries", "stream=r_frame_rate").split("/");
        return Double.parseDouble(r[0]) / (r.length > 1 ? Double.parseDouble(r[1]) : 1);
    }

    private static String ffprobe(Path video, String... query) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(FfmpegRunnerLocate.ffprobe(), "-v", "error", "-select_streams", "v:0"));
        cmd.addAll(List.of(query));
        cmd.addAll(List.of("-of", "csv=p=0", video.toString()));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes()).strip();
        p.waitFor();
        return out.lines().findFirst().orElse("").replace(",", "").strip();
    }
}
