package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.video.ProgressListener;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Niveau 2 : Piper, TTS neuronal local très rapide (modèle ONNX). Sert pour une voix française pré-entraînée
 * ou pour TON modèle après fine-tuning (docs/12-voix-ia.md, partie C).
 * <pre>echo "Texte" | piper --model voice/models/fr_FR-xxx.onnx --output_file 001.wav</pre>
 *
 * <p>⚠ Non testé sur la machine de développement (Piper non installé) : code écrit d'après la documentation de
 * Piper, désactivé automatiquement si le programme ou le modèle manque.</p>
 */
public class PiperVoiceEngine implements VoiceEngine {

    private final Path piperExecutable;
    private final Path model;

    public PiperVoiceEngine(Path piperExecutable, Path model) {
        this.piperExecutable = piperExecutable;
        this.model = model;
    }

    /** piper du venv du projet (pip install piper-tts), sinon celui du PATH, sinon null. */
    public static Path defaultExecutable() {
        Path venv = VoiceSupport.voiceDir().resolve(".venv/bin/piper");
        return Files.isExecutable(venv) ? venv : VoiceSupport.findOnPath("piper");
    }

    @Override
    public String name() {
        return "Piper (" + model.getFileName() + ")";
    }

    @Override
    public boolean isAvailable() {
        // Un modèle Piper = 2 fichiers : le réseau (.onnx) et sa configuration (.onnx.json).
        return piperExecutable != null && Files.isExecutable(piperExecutable)
                && Files.isRegularFile(model)
                && Files.isRegularFile(model.resolveSibling(model.getFileName() + ".json"));
    }

    @Override
    public List<SpokenLine> synthesize(List<String> lines, Path workDir, ProgressListener progress)
            throws GeneriqueException {
        List<SpokenLine> result = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            VoiceSupport.step(progress, i, lines.size());
            Path wav = workDir.resolve(String.format("%03d.wav", i + 1));
            speak(lines.get(i), wav);
            result.add(new SpokenLine(lines.get(i), wav, VoiceSupport.wavDuration(wav)));
        }
        VoiceSupport.step(progress, lines.size(), lines.size());
        return result;
    }

    /** Piper lit le texte sur son entrée standard : on l'écrit, on ferme, puis on attend la fin. */
    private void speak(String text, Path wav) throws GeneriqueException {
        try {
            Process p = new ProcessBuilder(piperExecutable.toString(), "--model", model.toString(),
                    "--output_file", wav.toString()).redirectErrorStream(true).start();
            try (OutputStream in = p.getOutputStream()) {
                in.write(text.getBytes(StandardCharsets.UTF_8));
            }
            String log = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0 || !Files.isRegularFile(wav)) {
                throw new GeneriqueException("Piper a échoué :\n" + log.strip());
            }
        } catch (IOException e) {
            throw new GeneriqueException("Impossible de lancer Piper (" + piperExecutable + ").", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GeneriqueException("Synthèse Piper interrompue.", e);
        }
    }
}
