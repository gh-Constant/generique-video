package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;

import java.nio.file.Path;
import java.util.List;

/**
 * Piper : TTS neuronal local très rapide (modèle ONNX). Sert pour une voix pré-entraînée française
 * ou pour TON modèle après fine-tuning (niveau 2 de docs/12-voix-ia.md).
 * <pre>echo "Texte" | piper --model voice/models/fr_FR-xxx.onnx --output_file ligne01.wav</pre>
 */
public class PiperVoiceEngine implements VoiceEngine {

    private final Path piperExecutable;
    private final Path model;

    public PiperVoiceEngine(Path piperExecutable, Path model) {
        this.piperExecutable = piperExecutable;
        this.model = model;
    }

    @Override
    public String name() {
        return "Piper (" + model.getFileName() + ")";
    }

    @Override
    public boolean isAvailable() {
        throw new UnsupportedOperationException("TODO étape 12.3 — voir docs/12-voix-ia.md");
    }

    @Override
    public List<SpokenLine> synthesize(List<String> lines, Path workDir) throws GeneriqueException {
        throw new UnsupportedOperationException("TODO étape 12.3 — voir docs/12-voix-ia.md");
    }
}
