package fr.constant.generique.audio;

import fr.constant.generique.error.FfmpegException;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Lance ffmpeg / ffprobe comme processus externe (étape 08) avec ProcessBuilder.
 * Voir docs/notions/ffmpeg-remux.md.
 */
public class FfmpegRunner {

    /** Nombre de lignes du log ffmpeg gardées pour les messages d'erreur. */
    private static final int TAIL_LINES = 15;

    private final String ffmpeg;
    private final String ffprobe;

    /** Cherche ffmpeg dans le PATH, puis dans les dossiers Homebrew (cas d'un lancement depuis un IDE). */
    public FfmpegRunner() {
        this(locate("ffmpeg"));
    }

    /** @param ffmpegExecutable chemin ou nom de l'exécutable (ex. "/opt/homebrew/bin/ffmpeg") */
    public FfmpegRunner(String ffmpegExecutable) {
        this.ffmpeg = ffmpegExecutable;
        // ffprobe est installé à côté de ffmpeg : même dossier, autre nom.
        Path p = Path.of(ffmpegExecutable);
        this.ffprobe = p.getParent() == null ? "ffprobe" : p.resolveSibling("ffprobe").toString();
    }

    /**
     * Sous macOS, une appli lancée depuis le Finder ou un IDE n'hérite pas toujours du PATH du terminal :
     * « ffmpeg » seul ne serait pas trouvé alors qu'il est installé dans /opt/homebrew/bin.
     */
    static String locate(String name) {
        List<String> dirs = new ArrayList<>();
        String path = System.getenv("PATH");
        if (path != null) {
            dirs.addAll(List.of(path.split(File.pathSeparator)));
        }
        dirs.addAll(List.of("/opt/homebrew/bin", "/usr/local/bin", "/usr/bin"));
        for (String dir : dirs) {
            Path candidate = Path.of(dir, name);
            if (Files.isExecutable(candidate)) {
                return candidate.toString();
            }
        }
        return name; // laissé tel quel : l'erreur « introuvable » sera levée au premier appel
    }

    /** 08.1 — Vrai si « ffmpeg -version » s'exécute et renvoie 0. */
    public boolean isAvailable() {
        try {
            return exec(List.of(ffmpeg, "-version")).code() == 0;
        } catch (FfmpegException e) {
            return false;
        }
    }

    /**
     * 08.2 → 08.5 — Exécute ffmpeg avec ces arguments (sans le mot « ffmpeg »).
     * @return les dernières lignes du log de ffmpeg
     * @throws FfmpegException si ffmpeg est absent ou renvoie un code différent de 0
     */
    public String run(List<String> args) throws FfmpegException {
        List<String> command = new ArrayList<>();
        command.add(ffmpeg);
        command.add("-hide_banner"); // pas de bannière de version dans le log
        command.add("-nostdin");     // ffmpeg ne doit jamais attendre une réponse au clavier
        command.addAll(args);
        Result r = exec(command);
        if (r.code() != 0) {
            throw new FfmpegException("ffmpeg a échoué (code " + r.code() + "). Fin du journal :\n" + r.output());
        }
        return r.output();
    }

    /** 08.6 — Vrai si la vidéo contient au moins une piste audio (via ffprobe). */
    public boolean hasAudio(Path video) throws FfmpegException {
        Result r = exec(List.of(ffprobe, "-v", "error", "-select_streams", "a",
                "-show_entries", "stream=index", "-of", "csv=p=0", video.toString()));
        if (r.code() != 0) {
            throw new FfmpegException("ffprobe n'a pas pu analyser « " + video.getFileName() + " » :\n" + r.output());
        }
        // ffprobe affiche une ligne (l'index) par piste audio trouvée ; rien s'il n'y en a pas.
        return !r.output().isBlank();
    }

    /**
     * 12 — Nombre de canaux de la 1re piste audio (1 = mono, 2 = stéréo), 0 s'il n'y a pas de son.
     * Sert au mixage de la voix : un son mono converti automatiquement en stéréo perd 3 dB.
     */
    public int audioChannels(Path video) throws FfmpegException {
        Result r = exec(List.of(ffprobe, "-v", "error", "-select_streams", "a:0",
                "-show_entries", "stream=channels", "-of", "csv=p=0", video.toString()));
        if (r.code() != 0) {
            throw new FfmpegException("ffprobe n'a pas pu analyser « " + video.getFileName() + " » :\n" + r.output());
        }
        String out = r.output().strip();
        try {
            return out.isEmpty() ? 0 : Integer.parseInt(out.lines().findFirst().orElse("0").strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private record Result(int code, String output) {
    }

    /** Lance une commande, lit TOUTE sa sortie, attend la fin. Cœur de la classe. */
    private static Result exec(List<String> command) throws FfmpegException {
        // Liste d'arguments, PAS une seule chaîne : pas de shell, donc pas de problème d'espaces ou de guillemets
        // dans les noms de fichiers. redirectErrorStream : stderr (où ffmpeg écrit tout) fusionné dans stdout.
        ProcessBuilder pb = new ProcessBuilder(command).redirectErrorStream(true);
        Process process;
        try {
            process = pb.start();
        } catch (IOException e) {
            // « Cannot run program "ffmpeg" » : exécutable introuvable.
            throw new FfmpegException("ffmpeg est introuvable (« " + command.get(0) + " »). Installez-le avec"
                    + " « brew install ffmpeg » (macOS) ou « sudo apt install ffmpeg » (Linux).", e);
        }
        // 08.3 — LIRE la sortie est obligatoire : le tuyau entre ffmpeg et Java a une taille limitée (~64 Ko).
        // Si personne ne le vide, ffmpeg se bloque en écrivant son log… et waitFor() attend pour toujours.
        Deque<String> tail = new ArrayDeque<>();
        try (BufferedReader reader = process.inputReader(StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                tail.addLast(line);
                if (tail.size() > TAIL_LINES) {
                    tail.removeFirst(); // on ne garde que la fin, utile en cas d'erreur
                }
            }
        } catch (IOException e) {
            process.destroyForcibly();
            throw new FfmpegException("Lecture de la sortie de ffmpeg impossible.", e);
        }
        // 08.4 — attendre la fin et récupérer le code de retour (0 = succès).
        try {
            return new Result(process.waitFor(), String.join("\n", tail));
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt(); // on remet le drapeau d'interruption pour l'appelant
            throw new FfmpegException("Traitement ffmpeg interrompu.", e);
        }
    }
}
