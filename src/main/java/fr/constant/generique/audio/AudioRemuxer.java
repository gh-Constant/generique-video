package fr.constant.generique.audio;

import fr.constant.generique.error.FfmpegException;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Recopie la piste audio de la vidéo originale dans la vidéo traitée (muette) produite par OpenCV (étape 08),
 * et corrige au passage la cadence si OpenCV l'a faussée.
 *
 * <pre>
 * ffmpeg -y [-itsscale 0.967633] -i traitee-sans-audio.mp4 -i originale.mp4 \
 *        -map 0:v:0 -map 1:a? -c:v copy -c:a copy finale.mp4
 * </pre>
 * « 1:a? » : le ? évite l'échec si l'originale n'a pas d'audio.
 */
public class AudioRemuxer {

    private final FfmpegRunner ffmpeg;

    public AudioRemuxer(FfmpegRunner ffmpeg) {
        this.ffmpeg = ffmpeg;
    }

    /**
     * @param audioSource  vidéo dont on recopie le son, ou {@code null} pour une sortie muette
     * @param reencodeH264 vrai pour ré-encoder la vidéo en H.264 (libx264) au lieu de -c:v copy :
     *                     utile si OpenCV n'a pu écrire qu'en mp4v (lecture plus compatible partout)
     * @param timeScale    facteur appliqué aux horodatages de la vidéo traitée (1 = inchangé). Ex. : OpenCV a
     *                     écrit 29 fps au lieu de 29,97 → 29 / 29,97 = 0,9676 (chaque image dure moins longtemps)
     */
    public void remux(Path silentVideo, Path audioSource, Path output, boolean reencodeH264, double timeScale)
            throws FfmpegException {
        try {
            ffmpeg.run(arguments(silentVideo, audioSource, output, reencodeH264, timeScale, "copy"));
        } catch (FfmpegException e) {
            if (audioSource == null || !"copy".equals(audioCodec(output, "copy"))) {
                throw e;
            }
            // Certains formats audio ne peuvent pas être recopiés tels quels dans le conteneur de sortie
            // (ex. du PCM d'un .mov vers un .mp4) : on réessaie en ré-encodant le son en AAC.
            ffmpeg.run(arguments(silentVideo, audioSource, output, reencodeH264, timeScale, "aac"));
        }
    }

    /** Extension du fichier en minuscules : elle détermine le conteneur, donc les codecs possibles. */
    public static String extension(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1);
    }

    /** 11.4 — Le son selon le format : WebM impose Opus, GIF n'a pas de son, les autres : copie (ou AAC). */
    static String audioCodec(Path output, String preferred) {
        return switch (extension(output)) {
            case "webm" -> "libopus";
            case "gif" -> null;
            default -> preferred;
        };
    }

    static List<String> arguments(Path silentVideo, Path audioSource, Path output, boolean reencodeH264,
                                  double timeScale, String preferredAudioCodec) {
        String ext = extension(output);
        String audioCodec = audioCodec(output, preferredAudioCodec);
        boolean withAudio = audioSource != null && audioCodec != null;

        List<String> a = new ArrayList<>();
        a.add("-y");                                   // écraser la sortie si elle existe
        if (Math.abs(timeScale - 1) > 1e-6) {
            // Option d'ENTRÉE (avant le -i qu'elle concerne) : multiplie les horodatages de cette entrée.
            // Locale.ROOT : toujours un point décimal (en français, %f donnerait « 0,967633 » → erreur ffmpeg).
            a.addAll(List.of("-itsscale", String.format(Locale.ROOT, "%.6f", timeScale)));
        }
        a.addAll(List.of("-i", silentVideo.toString()));       // entrée 0 : l'image traitée
        if (withAudio) {
            a.addAll(List.of("-i", audioSource.toString()));   // entrée 1 : le son d'origine
        }
        a.addAll(List.of("-map", "0:v:0"));                     // garder la 1re piste vidéo de l'entrée 0
        if (withAudio) {
            a.addAll(List.of("-map", "1:a?"));                  // + l'audio de l'entrée 1 s'il existe
        }
        // Codec vidéo selon le format de sortie (11.4).
        switch (ext) {
            case "webm" -> a.addAll(List.of("-c:v", "libvpx-vp9", "-b:v", "0", "-crf", "34",
                    "-deadline", "realtime", "-cpu-used", "8", "-row-mt", "1"));
            // GIF : 256 couleurs maximum. palettegen calcule la meilleure palette pour CETTE vidéo,
            // paletteuse l'applique. 12 images/s et 640 px de large : sinon le fichier devient énorme.
            case "gif" -> a.addAll(List.of("-vf",
                    "fps=12,scale=w='min(640,iw)':h=-2:flags=lanczos,split[a][b];[a]palettegen[p];[b][p]paletteuse"));
            default -> {
                if (reencodeH264) {
                    a.addAll(List.of("-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20", "-preset", "veryfast"));
                } else {
                    a.addAll(List.of("-c:v", "copy"));          // remux : les images ne sont pas recompressées
                }
            }
        }
        if (withAudio) {
            // Pas de « -shortest » (pourtant dans la commande du sujet) : le son vient de la MÊME vidéo que l'image,
            // les durées sont donc déjà égales. Mesuré : l'audio étant 1 ms plus court, -shortest supprimait
            // la dernière image (616 au lieu de 617).
            a.addAll(List.of("-c:a", audioCodec));
        }
        if (ext.equals("mp4") || ext.equals("mov")) {
            a.addAll(List.of("-movflags", "+faststart"));       // index en tête : lecture immédiate (web)
        }
        a.add(output.toString());
        return a;
    }
}
