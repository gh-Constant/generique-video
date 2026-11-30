package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;

import java.nio.file.Path;
import java.util.List;

/**
 * Voix CLONÉE à partir d'un court échantillon (10–30 s) d'une personne CONSENTANTE (toi !).
 * Délègue à un script Python local (voice/speak.py, modèle XTTS-v2 ou F5-TTS) lancé UNE seule fois
 * en mode batch : le modèle met plusieurs secondes à se charger, on ne veut pas le recharger par ligne.
 *
 * <pre>
 * voice/.venv/bin/python voice/speak.py --engine xtts --ref voice/refs/moi.wav  *        --lang fr --in lignes.json --out-dir work/
 * → work/manifest.json : [{"text": "...", "wav": "work/001.wav", "duration": 2.4}, ...]
 * </pre>
 */
public class CloneVoiceEngine implements VoiceEngine {

    private final Path python;
    private final Path script;
    private final Path referenceWav;
    private final String engine;

    /**
     * @param python       ex. voice/.venv/bin/python
     * @param script       ex. voice/speak.py
     * @param referenceWav échantillon de la voix à cloner (consentement obligatoire)
     * @param engine       "xtts" ou "f5"
     */
    public CloneVoiceEngine(Path python, Path script, Path referenceWav, String engine) {
        this.python = python;
        this.script = script;
        this.referenceWav = referenceWav;
        this.engine = engine;
    }

    @Override
    public String name() {
        return "Voix clonée (" + engine + ", " + referenceWav.getFileName() + ")";
    }

    @Override
    public boolean isAvailable() {
        // TODO étape 12.2 — python et script existent, référence lisible
        throw new UnsupportedOperationException("TODO étape 12.2 — voir docs/12-voix-ia.md");
    }

    @Override
    public List<SpokenLine> synthesize(List<String> lines, Path workDir) throws GeneriqueException {
        // TODO étape 12.2 — écrire lignes.json, lancer le script (ProcessBuilder), lire manifest.json
        throw new UnsupportedOperationException("TODO étape 12.2 — voir docs/12-voix-ia.md");
    }
}
