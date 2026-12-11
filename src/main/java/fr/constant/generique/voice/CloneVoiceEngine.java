package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.video.ProgressListener;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Niveau 1 : voix CLONÉE à partir d'un court échantillon (10–30 s) d'une personne CONSENTANTE (toi !).
 * Délègue à un script Python local (voice/speak.py : XTTS-v2 ou F5-TTS) lancé UNE seule fois en mode batch :
 * le modèle met plusieurs secondes à se charger, on ne veut pas le recharger pour chaque ligne.
 *
 * <pre>
 * voice/.venv/bin/python voice/speak.py --engine xtts --ref voice/refs/moi.wav --lang fr --in lignes.json --out-dir work/
 * → work/001.wav, work/002.wav, ... + work/manifest.json
 * </pre>
 *
 * <p>Le moteur « test » de speak.py produit des bips (bibliothèque standard Python, aucun modèle) : il sert à tester
 * le dialogue Java ↔ Python sans télécharger plusieurs Go de modèle.</p>
 */
public class CloneVoiceEngine implements VoiceEngine {

    /** Lignes d'avancement écrites par speak.py : « 3/12 Réalisation ». */
    private static final Pattern PROGRESS_LINE = Pattern.compile("^(\\d+)/(\\d+) ");

    private final Path python;
    private final Path script;
    private final Path referenceWav;
    private final String engine;

    /**
     * @param python       ex. voice/.venv/bin/python
     * @param script       ex. voice/speak.py
     * @param referenceWav échantillon de la voix à cloner (consentement obligatoire) ; null pour le moteur « test »
     * @param engine       "xtts", "f5" ou "test"
     */
    public CloneVoiceEngine(Path python, Path script, Path referenceWav, String engine) {
        this.python = python;
        this.script = script;
        this.referenceWav = referenceWav;
        this.engine = engine;
    }

    /** Le venv du projet s'il existe (voice/.venv), sinon le python3 du système. */
    public static Path defaultPython() {
        Path venv = VoiceSupport.voiceDir().resolve(".venv/bin/python");
        return Files.isExecutable(venv) ? venv : VoiceSupport.findOnPath("python3");
    }

    public static Path defaultScript() {
        return VoiceSupport.voiceDir().resolve("speak.py");
    }

    @Override
    public String name() {
        return engine.equals("test") ? "Bips de test (speak.py)"
                : "Voix clonée (" + engine + ", " + (referenceWav == null ? "?" : referenceWav.getFileName()) + ")";
    }

    @Override
    public boolean isAvailable() {
        boolean refOk = engine.equals("test") || (referenceWav != null && Files.isReadable(referenceWav));
        return python != null && Files.isExecutable(python) && Files.isRegularFile(script) && refOk;
    }

    @Override
    public List<SpokenLine> synthesize(List<String> lines, Path workDir, ProgressListener progress)
            throws GeneriqueException {
        if (!isAvailable()) {
            throw new GeneriqueException("La voix clonée n'est pas installée : il faut " + script + ", un Python ("
                    + python + ") et un échantillon de voix lisible. Voir voice/README.md.");
        }
        // 1. Java → Python : les lignes dans un fichier JSON (pas en arguments : accents, guillemets, longueur).
        Path json = workDir.resolve("lignes.json");
        VoiceSupport.writeJsonList(lines, json);

        List<String> command = new ArrayList<>(List.of(python.toString(), script.toString(),
                "--engine", engine, "--lang", "fr", "--in", json.toString(), "--out-dir", workDir.toString()));
        if (referenceWav != null) {
            command.addAll(List.of("--ref", referenceWav.toString()));
        }
        // 2. Un seul lancement pour toutes les lignes ; chaque ligne « i/n texte » fait avancer la barre.
        VoiceSupport.step(progress, 0, lines.size());
        VoiceSupport.run(command, line -> {
            Matcher m = PROGRESS_LINE.matcher(line);
            if (m.find()) {
                progress.onProgress(Long.parseLong(m.group(1)), Long.parseLong(m.group(2)), "Synthèse vocale");
            }
        }, progress, "La synthèse vocale (speak.py)");

        // 3. Python → Java : on relit les WAV dans l'ordre (001.wav = 1re ligne). On recalcule la durée nous-mêmes
        //    plutôt que de parser manifest.json : pas besoin de bibliothèque JSON côté Java.
        List<SpokenLine> result = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            Path wav = workDir.resolve(String.format("%03d.wav", i + 1));
            if (!Files.isRegularFile(wav)) {
                throw new GeneriqueException("speak.py n'a pas produit " + wav.getFileName() + ".");
            }
            result.add(new SpokenLine(lines.get(i), wav, VoiceSupport.wavDuration(wav)));
        }
        return result;
    }
}
