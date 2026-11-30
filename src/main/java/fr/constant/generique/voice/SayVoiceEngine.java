package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.video.ProgressListener;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Niveau 0 : la commande macOS « say » (aucune installation). Voix peu naturelle mais toujours disponible sur Mac,
 * ce qui permet de construire et tester toute la chaîne (planification + mixage) avant de brancher l'IA.
 * <pre>say -v Thomas -f 001.txt -o 001.wav --file-format=WAVE --data-format=LEI16@22050</pre>
 */
public class SayVoiceEngine implements VoiceEngine {

    private static final Path SAY = Path.of("/usr/bin/say");
    /** Une ligne de « say -v ? » : « Thomas              fr_FR    # Bonjour, je m’appelle Thomas. » */
    private static final Pattern VOICE_LINE = Pattern.compile("^(.+?)\\s+([a-z]{2}_[A-Z]{2})\\s+#");

    private final String voice;

    public SayVoiceEngine(String voice) {
        this.voice = voice;
    }

    /** Première voix française installée (Thomas sur la plupart des Mac), sinon null. */
    public static SayVoiceEngine french() {
        List<String> voices = frenchVoices();
        return voices.isEmpty() ? null : new SayVoiceEngine(voices.contains("Thomas") ? "Thomas" : voices.get(0));
    }

    /** Liste des voix françaises de macOS (fr_FR d'abord, puis fr_CA...). Vide si « say » n'existe pas. */
    public static List<String> frenchVoices() {
        List<String> france = new ArrayList<>();
        List<String> others = new ArrayList<>();
        if (!Files.isExecutable(SAY)) {
            return france; // Linux / Windows : pas de say
        }
        try {
            Process p = new ProcessBuilder(SAY.toString(), "-v", "?").redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            p.waitFor();
            for (String line : out.split("\n")) {
                Matcher m = VOICE_LINE.matcher(line);
                if (m.find() && m.group(2).startsWith("fr_")) {
                    (m.group(2).equals("fr_FR") ? france : others).add(m.group(1).trim());
                }
            }
        } catch (IOException e) {
            return List.of();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        }
        france.addAll(others);
        return france;
    }

    @Override
    public String name() {
        return "macOS say (" + voice + ")";
    }

    @Override
    public boolean isAvailable() {
        // Une voix inconnue donne une erreur obscure (« Opening output file failed: fmt? ») : on vérifie avant.
        return Files.isExecutable(SAY) && frenchVoices().contains(voice);
    }

    @Override
    public List<SpokenLine> synthesize(List<String> lines, Path workDir, ProgressListener progress)
            throws GeneriqueException {
        List<SpokenLine> result = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            VoiceSupport.step(progress, i, lines.size());
            String base = String.format("%03d", i + 1);
            Path txt = workDir.resolve(base + ".txt");
            Path wav = workDir.resolve(base + ".wav");
            try {
                // Le texte passe par un FICHIER (-f) et pas par un argument : une ligne qui commence par « - »
                // serait sinon prise pour une option de say.
                Files.writeString(txt, lines.get(i), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new GeneriqueException("Impossible d'écrire " + txt, e);
            }
            // WAVE + LEI16 (entiers 16 bits little-endian) : format que javax.sound sait lire pour la durée,
            // et que ffmpeg mixe sans souci. 22 050 Hz suffit largement pour une voix.
            VoiceSupport.run(List.of(SAY.toString(), "-v", voice, "-f", txt.toString(), "-o", wav.toString(),
                    "--file-format=WAVE", "--data-format=LEI16@22050"), line -> { }, progress, "say");
            result.add(new SpokenLine(lines.get(i), wav, VoiceSupport.wavDuration(wav)));
        }
        VoiceSupport.step(progress, lines.size(), lines.size());
        return result;
    }
}
