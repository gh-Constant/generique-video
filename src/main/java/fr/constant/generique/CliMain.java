package fr.constant.generique;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.io.CreditsReader;
import fr.constant.generique.model.CreditLine;
import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.CreditsText;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
import fr.constant.generique.video.ProgressListener;
import fr.constant.generique.video.VideoProcessor;

import java.nio.file.Path;
import java.util.Arrays;

/**
 * Ligne de commande pour tester le moteur SANS l'interface graphique (étapes 01 à 08).
 *
 * <pre>
 * mvn -q compile exec:java -Dexec.args="info samples/videos/test.mp4"
 * mvn -q compile exec:java -Dexec.args="credits samples/credits/generique-long.txt"
 * mvn -q compile exec:java -Dexec.args="copy samples/videos/test.mp4 out/copie.mp4"
 * mvn -q compile exec:java -Dexec.args="render samples/videos/test-audio.mp4 samples/credits/generique-court.txt out/rendu.mp4 --perspective --speed 80 --font 40"
 * </pre>
 *
 * Le découpage des arguments est déjà écrit ; ce sont les méthodes appelées qui sont à implémenter.
 */
public final class CliMain {

    /** Affiche la progression sur une seule ligne (\r = retour au début de ligne) et les avertissements. */
    private static final ProgressListener CONSOLE = new ProgressListener() {
        @Override
        public void onProgress(long frame, long total, String message) {
            System.out.printf("\r%s %d/%d", message, frame, total);
        }

        @Override
        public void onWarning(String message) {
            System.out.println("\n⚠ " + message);
        }
    };

    private CliMain() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            usage();
            return;
        }
        OpenCvLoader.load();
        try {
            switch (args[0]) {
                case "info" -> info(args);
                case "credits" -> credits(args);
                case "copy" -> copy(args);
                case "render" -> render(args);
                default -> usage();
            }
        } catch (GeneriqueException e) {
            System.err.println("Erreur : " + e.getMessage());
            System.exit(1);
        } catch (UnsupportedOperationException e) {
            System.err.println("Pas encore implémenté → " + e.getMessage());
            System.exit(2);
        }
    }

    private static void info(String[] args) throws GeneriqueException {
        requireArgs(args, 2);
        VideoInfo info = VideoProcessor.probe(Path.of(args[1]));
        System.out.println(info);
    }

    /** Affiche le générique tel qu'il a été compris : [T] = titre, · = ligne vide (espacement). */
    private static void credits(String[] args) throws GeneriqueException {
        requireArgs(args, 2);
        CreditsText text = new CreditsReader().read(Path.of(args[1]));
        for (CreditLine line : text.lines()) {
            String marque = line.title() ? "[T]" : line.isBlank() ? " · " : "   ";
            System.out.println(marque + " " + line.text());
        }
        System.out.println("→ " + text.lines().size() + " lignes, dont "
                + text.spokenLines().size() + " avec du texte");
    }

    private static void copy(String[] args) throws GeneriqueException {
        requireArgs(args, 3);
        long start = System.nanoTime();
        long frames = new VideoProcessor().copy(Path.of(args[1]), Path.of(args[2]), CONSOLE);
        System.out.printf("%n%d images écrites en %.1f s → %s%n",
                frames, (System.nanoTime() - start) / 1e9, Path.of(args[2]).toAbsolutePath());
    }

    private static void render(String[] args) throws GeneriqueException {
        requireArgs(args, 4);
        RenderSettings s = RenderSettings.defaults(Path.of(args[1]), Path.of(args[2]), Path.of(args[3]));
        String[] options = Arrays.copyOfRange(args, 4, args.length);
        for (int i = 0; i < options.length; i++) {
            switch (options[i]) {
                case "--perspective" -> s = s.withMode(CreditsMode.PERSPECTIVE);
                case "--straight" -> s = s.withMode(CreditsMode.STRAIGHT);
                case "--speed" -> s = s.withSpeed(Double.parseDouble(options[++i]));
                case "--font" -> s = s.withFontSize(Integer.parseInt(options[++i]));
                case "--no-audio" -> s = s.withKeepAudio(false);
                default -> throw new IllegalArgumentException("Option inconnue : " + options[i]);
            }
        }
        Path result = new VideoProcessor().process(s, CONSOLE);
        System.out.println("\nVidéo écrite : " + result.toAbsolutePath());
    }

    private static void requireArgs(String[] args, int n) {
        if (args.length < n) {
            usage();
            System.exit(1);
        }
    }

    private static void usage() {
        System.out.println("""
                Usage :
                  info   <video>                       affiche largeur, hauteur, fps, nb de frames
                  credits <generique.txt>              affiche le générique tel qu'il est compris (étape 02)
                  copy   <video> <sortie>              recopie la vidéo image par image (étape 03)
                  render <video> <generique.txt> <sortie> [--perspective|--straight] [--speed px/s] [--font px] [--no-audio]
                """);
    }
}
