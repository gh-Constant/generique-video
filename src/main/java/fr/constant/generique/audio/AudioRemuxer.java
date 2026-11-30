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
            if (audioSource == null) {
                throw e;
            }
            // Certains formats audio ne peuvent pas être recopiés tels quels dans le conteneur de sortie
            // (ex. du PCM d'un .mov vers un .mp4) : on réessaie en ré-encodant le son en AAC.
            ffmpeg.run(arguments(silentVideo, audioSource, output, reencodeH264, timeScale, "aac"));
        }
    }

    static List<String> arguments(Path silentVideo, Path audioSource, Path output, boolean reencodeH264,
                                  double timeScale, String audioCodec) {
        List<String> a = new ArrayList<>();
        a.add("-y");                                   // écraser la sortie si elle existe
        if (Math.abs(timeScale - 1) > 1e-6) {
            // Option d'ENTRÉE (avant le -i qu'elle concerne) : multiplie les horodatages de cette entrée.
            // Locale.ROOT : toujours un point décimal (en français, %f donnerait « 0,967633 » → erreur ffmpeg).
            a.addAll(List.of("-itsscale", String.format(Locale.ROOT, "%.6f", timeScale)));
        }
        a.addAll(List.of("-i", silentVideo.toString()));       // entrée 0 : l'image traitée
        if (audioSource != null) {
            a.addAll(List.of("-i", audioSource.toString()));   // entrée 1 : le son d'origine
        }
        a.addAll(List.of("-map", "0:v:0"));                     // garder la 1re piste vidéo de l'entrée 0
        if (audioSource != null) {
            a.addAll(List.of("-map", "1:a?"));                  // + l'audio de l'entrée 1 s'il existe
        }
        if (reencodeH264) {
            a.addAll(List.of("-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20", "-preset", "veryfast"));
        } else {
            a.addAll(List.of("-c:v", "copy"));                  // remux : les images ne sont pas recompressées
        }
        if (audioSource != null) {
            // Pas de « -shortest » (pourtant dans la commande du sujet) : le son vient de la MÊME vidéo que l'image,
            // les durées sont donc déjà égales. Mesuré : l'audio étant 1 ms plus court, -shortest supprimait
            // la dernière image (616 au lieu de 617).
            a.addAll(List.of("-c:a", audioCodec));
        }
        String name = output.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".mp4") || name.endsWith(".mov")) {
            a.addAll(List.of("-movflags", "+faststart"));       // index en tête : lecture immédiate (web)
        }
        a.add(output.toString());
        return a;
    }
}
