package fr.constant.generique.audio;

import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.voice.NarrationClip;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Mixe la voix IA (un WAV par ligne, placé à son instant) avec la bande son de la vidéo (étape 12.6–12.8).
 *
 * <p>Principe ffmpeg : un -i par clip ; « adelay » décale chaque clip à son instant ; « amix » les réunit en une
 * piste « voix » ; si la vidéo a déjà du son, « sidechaincompress » le baisse automatiquement pendant que la voix
 * parle (ducking), puis un second « amix » mélange les deux. La vidéo est recopiée telle quelle (-c:v copy).</p>
 */
public class NarrationMixer {

    private final FfmpegRunner ffmpeg;

    public NarrationMixer(FfmpegRunner ffmpeg) {
        this.ffmpeg = ffmpeg;
    }

    /**
     * @param video         vidéo déjà finalisée (étape 08), avec ou sans piste audio
     * @param clips         clips de voix positionnés dans le temps (au moins un)
     * @param output        fichier final (son en AAC, ou Opus pour un .webm)
     * @param videoDuration durée de la vidéo (s) : la piste son finale fait exactement cette durée
     */
    public void mix(Path video, List<NarrationClip> clips, Path output, double videoDuration) throws FfmpegException {
        int originalChannels = ffmpeg.audioChannels(video); // 0 = vidéo muette
        ffmpeg.run(arguments(video, clips, output, videoDuration, originalChannels));
    }

    static List<String> arguments(Path video, List<NarrationClip> clips, Path output, double videoDuration,
                                  int originalChannels) {
        if (clips.isEmpty()) {
            throw new IllegalArgumentException("Aucun clip de voix à mixer");
        }
        List<String> args = new ArrayList<>(List.of("-y", "-i", video.toString()));
        for (NarrationClip clip : clips) {
            args.add("-i");
            args.add(clip.wav().toString());
        }
        args.add("-filter_complex");
        args.add(filterGraph(clips, videoDuration, originalChannels));
        // [out] = étiquette de la piste son produite par le filtre ; 0:v = la vidéo de la 1re entrée, recopiée.
        args.addAll(List.of("-map", "0:v:0", "-map", "[out]", "-c:v", "copy"));
        String codec = AudioRemuxer.audioCodec(output, "aac"); // Opus pour .webm, AAC sinon
        args.addAll(List.of("-c:a", codec));
        String ext = AudioRemuxer.extension(output);
        if (ext.equals("mp4") || ext.equals("mov")) {
            args.addAll(List.of("-movflags", "+faststart"));
        }
        args.add(output.toString());
        return args;
    }

    /** Mono → stéréo SANS perte : on recopie le canal unique à gauche et à droite (pan), au lieu de la conversion
     *  automatique de ffmpeg qui baisse chaque côté de 3 dB (règle de « loi de panoramique »). */
    private static final String MONO_TO_STEREO = "pan=stereo|c0=c0|c1=c0";

    /**
     * Construit le graphe de filtres. Exemple avec 2 clips et un son d'origine mono :
     * <pre>
     * [1:a]aresample=48000,aformat=channel_layouts=mono,adelay=1500[c1];
     * [2:a]aresample=48000,aformat=channel_layouts=mono,adelay=4200[c2];
     * [c1][c2]amix=inputs=2:normalize=0,pan=stereo|c0=c0|c1=c0,apad,asplit=2[v1][v2];
     * [0:a]aresample=48000,pan=stereo|c0=c0|c1=c0[orig];
     * [orig][v1]sidechaincompress=threshold=0.02:ratio=8:attack=20:release=400[fond];
     * [fond][v2]amix=inputs=2:normalize=0:duration=first,apad,atrim=end=20.000[out]
     * </pre>
     *
     * @param originalChannels canaux du son d'origine (0 = pas de son : la piste finale ne contient que la voix)
     */
    static String filterGraph(List<NarrationClip> clips, double videoDuration, int originalChannels) {
        StringBuilder g = new StringBuilder();
        StringBuilder labels = new StringBuilder();
        for (int i = 0; i < clips.size(); i++) {
            // Tous les clips au même format (48 kHz, mono) pour que amix n'ait rien à deviner.
            // adelay attend des MILLISECONDES (et une valeur par canal : en mono, une seule suffit).
            long delayMs = Math.round(clips.get(i).startSeconds() * 1000);
            g.append(String.format(Locale.ROOT, "[%d:a]aresample=48000,aformat=channel_layouts=mono,adelay=%d[c%d];",
                    i + 1, delayMs, i + 1));
            labels.append("[c").append(i + 1).append(']');
        }
        // normalize=0 : sinon amix divise le volume par le nombre d'entrées (voix 20 fois trop faible avec 20 lignes).
        g.append(labels).append("amix=inputs=").append(clips.size()).append(":normalize=0,").append(MONO_TO_STEREO);
        // apad + atrim : on complète par du silence puis on coupe pile à la durée de la vidéo (au lieu de -shortest,
        // qui avait fait perdre la dernière image à l'étape 08).
        String fitToVideo = String.format(Locale.ROOT, "apad,atrim=end=%.3f", videoDuration);
        if (originalChannels == 0) {
            g.append(',').append(fitToVideo).append("[out]");
            return g.toString();
        }
        // apad AVANT asplit : sidechaincompress s'arrête dès que sa 2e entrée (la voix) est finie ; sans silence
        // ajouté, le son d'origine disparaissait après la dernière phrase (mesuré : dernière seconde muette).
        // asplit : la voix sert DEUX fois, comme signal de commande du compresseur et comme son à mélanger.
        g.append(",apad,asplit=2[v1][v2];");
        g.append("[0:a]aresample=48000,")
                .append(originalChannels == 1 ? MONO_TO_STEREO : "aformat=channel_layouts=stereo")
                .append("[orig];");
        // Ducking : quand la voix (2e entrée) dépasse le seuil, le son d'origine (1re entrée) est compressé
        // (baissé) avec un rapport 8:1 ; attack/release en ms = vitesse à laquelle il baisse puis remonte.
        g.append("[orig][v1]sidechaincompress=threshold=0.02:ratio=8:attack=20:release=400[fond];");
        // duration=first : la piste finale dure autant que le son d'origine (la voix, elle, est infinie à cause d'apad).
        g.append("[fond][v2]amix=inputs=2:normalize=0:duration=first,").append(fitToVideo).append("[out]");
        return g.toString();
    }
}
