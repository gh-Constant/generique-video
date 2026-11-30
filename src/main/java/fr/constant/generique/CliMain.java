package fr.constant.generique;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.io.CreditsReader;
import fr.constant.generique.model.CreditLine;
import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.CreditsText;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
import fr.constant.generique.render.ImageConverter;
import fr.constant.generique.render.RenderedCredits;
import fr.constant.generique.render.ScrollCalculator;
import fr.constant.generique.render.TextRenderer;
import org.opencv.core.Mat;
import org.opencv.imgcodecs.Imgcodecs;
import fr.constant.generique.video.ProgressListener;
import fr.constant.generique.video.VideoProcessor;
import fr.constant.generique.voice.CloneVoiceEngine;
import fr.constant.generique.voice.PiperVoiceEngine;
import fr.constant.generique.voice.SayVoiceEngine;
import fr.constant.generique.voice.VoiceEngine;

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
            if (total < 0) {
                System.out.printf("%n%s", message); // étape sans avancement mesurable (ffmpeg)
            } else {
                System.out.printf("\r%s %d/%d", message, frame, total);
            }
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
        // Java2D sert à dessiner le texte (étape 05) : en mode « headless », Java n'ouvre aucune fenêtre
        // ni icône dans le Dock juste pour ça.
        System.setProperty("java.awt.headless", "true");
        OpenCvLoader.load();
        try {
            switch (args[0]) {
                case "info" -> info(args);
                case "credits" -> credits(args);
                case "scroll" -> scroll(args);
                case "text" -> text(args);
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

    /** Affiche la position du générique seconde par seconde pour une vidéo donnée (étape 04). */
    private static void scroll(String[] args) throws GeneriqueException {
        requireArgs(args, 4);
        VideoInfo info = VideoProcessor.probe(Path.of(args[1]));
        int textHeight = Integer.parseInt(args[2]);
        double speed = Double.parseDouble(args[3]);
        ScrollCalculator sc = new ScrollCalculator(info.height(), textHeight, speed, info.durationSeconds());

        System.out.printf("Image %d px de haut, vidéo de %.2f s, texte de %d px, %.0f px/s%n",
                info.height(), info.durationSeconds(), textHeight, speed);
        System.out.printf("Défilement : %.2f s → début à %.2f s%s%n", sc.scrollDuration(), sc.startTime(),
                sc.isTruncated() ? String.format(" ⚠ COUPÉ (vitesse mini : %.0f px/s)", sc.minimumSpeed()) : "");
        System.out.println("   t (s)   offsetY   visible");
        for (double t = 0; t <= info.durationSeconds() + 1e-9; t += 1) {
            System.out.printf("%8.1f %9.1f   %s%n", t, sc.offsetY(t), sc.isVisible(t) ? "oui" : "-");
        }
    }

    /** Rend le générique dans un PNG transparent pour le regarder (étape 05). */
    private static void text(String[] args) throws GeneriqueException {
        requireArgs(args, 5);
        CreditsText credits = new CreditsReader().read(Path.of(args[1]));
        int width = Integer.parseInt(args[2]);
        int fontSize = Integer.parseInt(args[3]);
        RenderedCredits rendered = new TextRenderer("SansSerif", fontSize, RenderSettings.STAR_YELLOW, width)
                .render(credits);
        Mat mat = ImageConverter.toMat(rendered.image());
        Path out = Path.of(args[4]).toAbsolutePath();
        try {
            java.nio.file.Files.createDirectories(out.getParent());
        } catch (java.io.IOException e) {
            throw new GeneriqueException("Impossible de créer " + out.getParent(), e);
        }
        Imgcodecs.imwrite(out.toString(), mat); // PNG à 4 canaux = transparence conservée
        System.out.printf("Image %d × %d px, %d lignes de texte → %s%n",
                mat.cols(), mat.rows(), rendered.lineCenterY().size(), out);
        mat.release();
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
        VideoProcessor processor = new VideoProcessor();
        String narration = null;
        boolean consent = false;
        for (int i = 0; i < options.length; i++) {
            switch (options[i]) {
                case "--perspective" -> s = s.withMode(CreditsMode.PERSPECTIVE);
                case "--straight" -> s = s.withMode(CreditsMode.STRAIGHT);
                case "--speed" -> s = s.withSpeed(Double.parseDouble(options[++i]));
                case "--font" -> s = s.withFontSize(Integer.parseInt(options[++i]));
                case "--no-audio" -> s = s.withKeepAudio(false);
                case "--darken" -> s = s.withDarkenVideo(true);
                case "--color" -> s = s.withTextColor(java.awt.Color.decode(options[++i]));
                case "--font-family" -> s = s.withFontFamily(options[++i]);
                case "--narration" -> narration = options[++i];
                case "--accord" -> consent = true;
                default -> throw new IllegalArgumentException("Option inconnue : " + options[i]);
            }
        }
        if (narration != null) {
            processor.setVoiceEngine(voiceEngine(narration, consent));
            s = s.withNarration(true);
        }
        long start = System.nanoTime();
        Path result = processor.process(s, CONSOLE);
        System.out.printf("%nVidéo écrite en %.1f s%n", (System.nanoTime() - start) / 1e9);
        System.out.println("\nVidéo écrite : " + result.toAbsolutePath());
    }

    /**
     * 12 — « say », « say:Amélie », « test », « xtts:voice/refs/moi.wav », « f5:… », « piper:voice/models/x.onnx ».
     * Le clonage exige --accord : on rappelle à chaque fois qu'il faut le consentement de la personne enregistrée.
     */
    private static VoiceEngine voiceEngine(String spec, boolean consent) throws GeneriqueException {
        String kind = spec.contains(":") ? spec.substring(0, spec.indexOf(':')) : spec;
        String arg = spec.contains(":") ? spec.substring(spec.indexOf(':') + 1) : null;
        return switch (kind) {
            case "say" -> {
                SayVoiceEngine engine = arg != null ? new SayVoiceEngine(arg) : SayVoiceEngine.french();
                if (engine == null) {
                    throw new GeneriqueException("Aucune voix française « say » sur cette machine (macOS uniquement).");
                }
                yield engine;
            }
            case "test" -> new CloneVoiceEngine(CloneVoiceEngine.defaultPython(), CloneVoiceEngine.defaultScript(),
                    null, "test");
            case "xtts", "f5" -> {
                if (arg == null || !consent) {
                    throw new GeneriqueException("Le clonage de voix demande un échantillon (" + kind
                            + ":chemin.wav) ET l'option --accord : uniquement la voix d'une personne qui a donné"
                            + " son accord.");
                }
                yield new CloneVoiceEngine(CloneVoiceEngine.defaultPython(), CloneVoiceEngine.defaultScript(),
                        Path.of(arg), kind);
            }
            case "piper" -> new PiperVoiceEngine(PiperVoiceEngine.defaultExecutable(),
                    Path.of(arg == null ? "voice/models/fr_FR.onnx" : arg));
            default -> throw new IllegalArgumentException("Moteur de voix inconnu : " + kind);
        };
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
                  scroll <video> <hauteurTexte> <px/s> position du générique seconde par seconde (étape 04)
                  text   <generique.txt> <largeur> <police> <sortie.png>  rend le texte en PNG (étape 05)
                  copy   <video> <sortie>              recopie la vidéo image par image (étape 03)
                  render <video> <generique.txt> <sortie> [--perspective|--straight] [--speed px/s] [--font px] [--no-audio]
                         [--darken] [--color #RRGGBB] [--font-family nom]   (sortie .mp4 .mov .avi .webm .gif)
                         [--narration say|say:Voix|test|xtts:ref.wav|f5:ref.wav|piper:modele.onnx] [--accord]
                """);
    }
}
