package fr.constant.generique.audio;

import fr.constant.generique.error.FfmpegException;

import java.util.List;

/**
 * Lance ffmpeg / ffprobe comme processus externe (étape 08) avec ProcessBuilder.
 * Voir docs/notions/ffmpeg-remux.md.
 */
public class FfmpegRunner {

    private final String ffmpeg;

    public FfmpegRunner() {
        this("ffmpeg");
    }

    /** @param ffmpegExecutable chemin ou nom de l'exécutable (ex. "/opt/homebrew/bin/ffmpeg") */
    public FfmpegRunner(String ffmpegExecutable) {
        this.ffmpeg = ffmpegExecutable;
    }

    /** Vrai si « ffmpeg -version » s'exécute et renvoie 0. */
    public boolean isAvailable() {
        throw new UnsupportedOperationException("TODO étape 08.1 — voir docs/08-bande-son.md");
    }

    /**
     * Exécute ffmpeg avec ces arguments (sans le mot « ffmpeg »).
     * @return la sortie d'erreur de ffmpeg (c'est là qu'il écrit ses logs)
     * @throws FfmpegException si ffmpeg est absent ou renvoie un code différent de 0
     */
    public String run(List<String> args) throws FfmpegException {
        // TODO étape 08.2 — new ProcessBuilder(commande).redirectErrorStream(true)
        // TODO étape 08.3 — LIRE la sortie du processus (sinon il peut se bloquer quand le tampon est plein)
        // TODO étape 08.4 — waitFor() ; code != 0 → FfmpegException avec les dernières lignes du log
        // TODO étape 08.5 — IOException "Cannot run program" → FfmpegException("ffmpeg n'est pas installé...")
        throw new UnsupportedOperationException("TODO étape 08.2 — voir docs/08-bande-son.md");
    }

    /** Vrai si la vidéo contient au moins une piste audio (via ffprobe). Utile pour informer l'utilisateur. */
    public boolean hasAudio(java.nio.file.Path video) throws FfmpegException {
        // TODO étape 08.6 — ffprobe -v error -select_streams a -show_entries stream=index -of csv=p=0 video
        throw new UnsupportedOperationException("TODO étape 08.6 — voir docs/08-bande-son.md");
    }
}
