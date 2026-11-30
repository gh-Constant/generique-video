package fr.constant.generique.audio;

import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.voice.NarrationClip;

import java.nio.file.Path;
import java.util.List;

/**
 * Mixe la voix IA (un WAV par ligne, placé à son instant) avec la bande son d'origine (étape 12).
 *
 * <p>Principe ffmpeg : un -i par clip, filtre « adelay » pour décaler chaque clip, « amix » pour tout
 * mélanger, et baisse du son d'origine pendant la voix (« sidechaincompress », ou simple « volume »).</p>
 */
public class NarrationMixer {

    private final FfmpegRunner ffmpeg;

    public NarrationMixer(FfmpegRunner ffmpeg) {
        this.ffmpeg = ffmpeg;
    }

    /**
     * @param video         vidéo traitée (avec ou sans audio d'origine)
     * @param clips         clips de voix positionnés dans le temps
     * @param keepOriginal  garder la bande son d'origine sous la voix
     */
    public void mix(Path video, List<NarrationClip> clips, Path output, boolean keepOriginal) throws FfmpegException {
        // TODO étape 12.6 — construire -filter_complex : [1:a]adelay=1500|1500[v1];...;[v1][v2]...amix=inputs=N[voix]
        // TODO étape 12.7 — si keepOriginal et piste audio présente : ducking puis amix avec [0:a]
        // TODO étape 12.8 — -map 0:v -map [audio_final] -c:v copy -c:a aac
        throw new UnsupportedOperationException("TODO étape 12.6 — voir docs/12-voix-ia.md");
    }
}
