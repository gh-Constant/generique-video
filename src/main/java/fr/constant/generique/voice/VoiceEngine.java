package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;

import java.nio.file.Path;
import java.util.List;

/**
 * Moteur de synthèse vocale LOCAL (aucun appel réseau). Plusieurs implémentations interchangeables :
 * c'est le patron « Stratégie ». Voir docs/12-voix-ia.md et docs/notions/tts-local-et-clonage.md.
 */
public interface VoiceEngine {

    /** Nom affiché dans l'IHM. */
    String name();

    /** Vrai si le moteur est installé et utilisable sur cette machine. */
    boolean isAvailable();

    /**
     * Génère un WAV par ligne dans {@code workDir}.
     * Appelé hors du thread JavaFX (peut prendre plusieurs secondes par ligne).
     */
    List<SpokenLine> synthesize(List<String> lines, Path workDir) throws GeneriqueException;
}
