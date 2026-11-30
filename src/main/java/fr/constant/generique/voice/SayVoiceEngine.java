package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;

import java.nio.file.Path;
import java.util.List;

/**
 * Repli macOS : commande « say » (aucune installation). Voix peu naturelle mais toujours disponible sur Mac.
 * <pre>say -v Thomas -o ligne01.wav --data-format=LEI16@22050 "Texte"</pre>
 * Liste des voix françaises : {@code say -v '?' | grep fr_}
 */
public class SayVoiceEngine implements VoiceEngine {

    private final String voice;

    public SayVoiceEngine(String voice) {
        this.voice = voice;
    }

    @Override
    public String name() {
        return "macOS say (" + voice + ")";
    }

    @Override
    public boolean isAvailable() {
        throw new UnsupportedOperationException("TODO étape 12.1 — voir docs/12-voix-ia.md");
    }

    @Override
    public List<SpokenLine> synthesize(List<String> lines, Path workDir) throws GeneriqueException {
        // TODO étape 12.1 — une commande say par ligne, puis durée du WAV (javax.sound.sampled.AudioSystem)
        throw new UnsupportedOperationException("TODO étape 12.1 — voir docs/12-voix-ia.md");
    }
}
