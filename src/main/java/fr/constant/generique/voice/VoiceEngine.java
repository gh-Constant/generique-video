package fr.constant.generique.voice;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.video.ProgressListener;

import java.nio.file.Path;
import java.util.List;

/**
 * Moteur de synthèse vocale LOCAL (aucun appel réseau). Plusieurs implémentations interchangeables :
 * c'est le patron « Stratégie ». VideoProcessor ne connaît que cette interface : ajouter un moteur ne change
 * rien au reste du code. Voir docs/12-voix-ia.md et docs/notions/tts-local-et-clonage.md.
 */
public interface VoiceEngine {

    /** Nom affiché dans l'IHM et les messages. */
    String name();

    /** Vrai si le moteur est installé et utilisable sur cette machine (sert à griser le choix dans l'IHM). */
    boolean isAvailable();

    /**
     * Génère un WAV (PCM 16 bits) par ligne dans {@code workDir}, dans le même ordre que {@code lines}.
     * Appelé hors du thread JavaFX : peut prendre plusieurs secondes par ligne.
     *
     * @param progress avancement (« Synthèse vocale 3/12 ») et annulation
     */
    List<SpokenLine> synthesize(List<String> lines, Path workDir, ProgressListener progress) throws GeneriqueException;
}
