package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.error.RenduAnnuleException;
import fr.constant.generique.video.ProgressListener;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/**
 * Outils communs aux moteurs de voix (étape 12) : lancer un programme externe, mesurer un WAV, écrire du JSON.
 * Regroupés ici pour que chaque moteur ne contienne que ce qui lui est propre.
 */
public final class VoiceSupport {

    /** Nombre de lignes de log gardées pour le message d'erreur (comme FfmpegRunner). */
    private static final int TAIL_LINES = 12;

    private VoiceSupport() {
    }

    /**
     * Dossier {@code voice/} du projet (modèles, environnement Python, script). Par défaut le dossier courant ;
     * l'application empaquetée (.app, voir scripts/package-mac.sh) est lancée depuis « / » par le Finder :
     * elle reçoit le vrai dossier du projet par la propriété {@code -Dgenerique.home=…}.
     */
    public static Path voiceDir() {
        return Path.of(System.getProperty("generique.home", "")).resolve("voice");
    }

    /**
     * Lance une commande et lit sa sortie LIGNE PAR LIGNE pendant qu'elle tourne (stdout + stderr fusionnés).
     * Lire au fur et à mesure évite le blocage du « tuyau plein » (étape 08) et permet d'afficher l'avancement.
     *
     * @param onLine   appelé pour chaque ligne écrite par le programme (peut être {@code line -> {}})
     * @param progress pour savoir si l'utilisateur a annulé : on tue alors le programme
     * @param what     nom lisible du programme, pour les messages d'erreur
     */
    static void run(List<String> command, Consumer<String> onLine, ProgressListener progress, String what)
            throws GeneriqueException {
        ProcessBuilder pb = new ProcessBuilder(command).redirectErrorStream(true);
        Process process;
        try {
            process = pb.start();
        } catch (IOException e) {
            throw new GeneriqueException(what + " est introuvable ou ne peut pas être lancé (" + command.get(0) + ").", e);
        }
        Deque<String> tail = new ArrayDeque<>();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (progress.isCancelled()) {
                    process.destroyForcibly(); // l'utilisateur a annulé : inutile d'attendre la fin de la synthèse
                    throw new RenduAnnuleException();
                }
                onLine.accept(line);
                tail.addLast(line);
                if (tail.size() > TAIL_LINES) {
                    tail.removeFirst();
                }
            }
            int code = process.waitFor();
            if (code != 0) {
                throw new GeneriqueException(what + " a échoué (code " + code + ") :\n" + String.join("\n", tail));
            }
        } catch (IOException e) {
            process.destroyForcibly();
            throw new GeneriqueException("Erreur de lecture de la sortie de " + what + ".", e);
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt(); // on rétablit le drapeau d'interruption (bonne pratique)
            throw new RenduAnnuleException();
        }
    }

    /**
     * Durée d'un fichier WAV en secondes = nombre d'échantillons / échantillons par seconde.
     * Exemple : 66 150 échantillons à 22 050 Hz → 3,0 s. (javax.sound fait partie du JDK : rien à installer.)
     */
    static double wavDuration(Path wav) throws GeneriqueException {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(wav.toFile())) {
            AudioFormat format = in.getFormat();
            return in.getFrameLength() / (double) format.getFrameRate();
        } catch (UnsupportedAudioFileException | IOException e) {
            throw new GeneriqueException("Fichier audio illisible : " + wav.getFileName()
                    + " (attendu : WAV PCM 16 bits).", e);
        }
    }

    /**
     * Écrit une liste de chaînes en JSON (["a", "b"]) sans bibliothèque : il suffit d'échapper « \ » et « " »
     * et les caractères de contrôle. Les accents restent tels quels (fichier en UTF-8).
     */
    static void writeJsonList(List<String> lines, Path file) throws GeneriqueException {
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < lines.size(); i++) {
            sb.append("  \"");
            for (char c : lines.get(i).toCharArray()) {
                switch (c) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\t' -> sb.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            sb.append(String.format("\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                    }
                }
            }
            sb.append(i < lines.size() - 1 ? "\",\n" : "\"\n");
        }
        sb.append("]\n");
        try {
            Files.writeString(file, sb, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new GeneriqueException("Impossible d'écrire " + file, e);
        }
    }

    /** Cherche un exécutable dans le PATH (comme la commande « which »), ou null. */
    static Path findOnPath(String name) {
        String path = System.getenv("PATH");
        if (path == null) {
            return null;
        }
        for (String dir : path.split(File.pathSeparator)) {
            Path candidate = Path.of(dir, name);
            if (Files.isExecutable(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    /** Signale l'avancement de la synthèse et s'arrête si l'utilisateur a annulé. */
    static void step(ProgressListener progress, int done, int total) throws RenduAnnuleException {
        if (progress.isCancelled()) {
            throw new RenduAnnuleException();
        }
        progress.onProgress(done, total, "Synthèse vocale");
    }
}
