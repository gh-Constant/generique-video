package fr.constant.generique.voice;

import fr.constant.generique.render.RenderedCredits;
import fr.constant.generique.render.ScrollCalculator;

import java.util.ArrayList;
import java.util.List;

/**
 * Décide QUAND chaque ligne est lue (étape 12.4) : au moment où son centre passe la « ligne de lecture »,
 * une ligne horizontale imaginaire placée à {@code readingLine} × hauteur de l'image. Gère les chevauchements (12.5).
 *
 * <p>Classe 100 % Java pur, comme ScrollCalculator : testable sans vidéo ni son.</p>
 */
public class NarrationPlanner {

    /** 0,7 : la ligne est lue peu après son apparition en bas, quand elle est bien lisible. */
    public static final double DEFAULT_READING_LINE = 0.7;
    /** Petit silence minimum entre deux phrases (s), sinon elles s'enchaînent sans respiration. */
    static final double GAP_SECONDS = 0.15;

    /** Position de la ligne de lecture, en fraction de la hauteur de l'image (0 = haut, 1 = bas). */
    private final double readingLine;

    public NarrationPlanner(double readingLine) {
        if (!(readingLine >= 0 && readingLine <= 1)) {
            throw new IllegalArgumentException("Ligne de lecture hors de [0, 1] : " + readingLine);
        }
        this.readingLine = readingLine;
    }

    /**
     * @param spoken   résultat du VoiceEngine (même ordre que les lignes non vides du générique)
     * @param rendered pour connaître l'ordonnée du centre de chaque ligne dans le texte (lineCenterY)
     * @param scroll   pour convertir une ordonnée en instant (timeWhenAt) et connaître la durée de la vidéo
     */
    public NarrationPlan plan(List<SpokenLine> spoken, RenderedCredits rendered, ScrollCalculator scroll) {
        List<Integer> centers = rendered.lineCenterY();
        if (centers.size() != spoken.size()) {
            // Erreur de programmation : le TextRenderer et le VoiceEngine n'ont pas reçu les mêmes lignes.
            throw new IllegalArgumentException(spoken.size() + " clips pour " + centers.size() + " lignes de texte");
        }
        double yReading = readingLine * scroll.frameHeight();

        List<NarrationClip> clips = new ArrayList<>();
        int shifted = 0;
        int dropped = 0;
        double previousEnd = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < spoken.size(); i++) {
            // 12.4 — instant idéal : le centre de la ligne i est sur la ligne de lecture (fonction inverse, étape 04).
            double ideal = scroll.timeWhenAt(centers.get(i), yReading);
            // 12.5 — on ne coupe jamais une phrase : si la précédente n'est pas finie, on attend.
            double start = Math.max(ideal, previousEnd + GAP_SECONDS);
            if (start > ideal) {
                shifted++;
            }
            if (start >= scroll.videoDuration()) {
                // La vidéo est finie avant : ligne non lue (et les suivantes non plus, elles sont encore plus tard).
                dropped = spoken.size() - i;
                break;
            }
            SpokenLine line = spoken.get(i);
            clips.add(new NarrationClip(line.wav(), start, line.durationSeconds()));
            previousEnd = start + line.durationSeconds();
        }
        return new NarrationPlan(clips, shifted, dropped, maxSpeed(spoken, centers));
    }

    /**
     * Vitesse maximale sans chevauchement. Deux lignes séparées de dy pixels passent la ligne de lecture à
     * dy / v secondes d'écart. Pour que la phrase précédente (durée d) ait le temps de finir :
     * dy / v ≥ d + pause  ⇔  v ≤ dy / (d + pause). La contrainte la plus forte est le minimum sur toutes les paires.
     */
    static double maxSpeed(List<SpokenLine> spoken, List<Integer> centers) {
        double max = Double.POSITIVE_INFINITY;
        for (int i = 1; i < spoken.size(); i++) {
            double dy = centers.get(i) - centers.get(i - 1);
            max = Math.min(max, dy / (spoken.get(i - 1).durationSeconds() + GAP_SECONDS));
        }
        return max;
    }
}
