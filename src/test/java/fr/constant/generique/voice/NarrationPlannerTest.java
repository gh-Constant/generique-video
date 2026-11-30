package fr.constant.generique.voice;

import fr.constant.generique.render.RenderedCredits;
import fr.constant.generique.render.ScrollCalculator;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Étape 12.4–12.5 : quand chaque ligne est lue. 100 % calcul, aucune vidéo ni aucun son.
 * Situation : image de 400 px, texte de 600 px, 100 px/s, vidéo de 30 s
 * → défilement (400 + 600) / 100 = 10 s, début à 20 s. Ligne de lecture à 0,5 → y = 200.
 */
class NarrationPlannerTest {

    private final ScrollCalculator scroll = new ScrollCalculator(400, 600, 100, 30);
    private final NarrationPlanner planner = new NarrationPlanner(0.5);

    /** Centres de lignes donnés, image factice (le planificateur n'utilise que lineCenterY). */
    private static RenderedCredits rendered(Integer... centers) {
        return new RenderedCredits(new BufferedImage(1, 600, BufferedImage.TYPE_4BYTE_ABGR), List.of(centers));
    }

    private static List<SpokenLine> spoken(double... durations) {
        List<SpokenLine> list = new ArrayList<>();
        for (int i = 0; i < durations.length; i++) {
            list.add(new SpokenLine("ligne " + i, Path.of(i + ".wav"), durations[i]));
        }
        return list;
    }

    @Test
    void chaqueLigneEstLueQuandElleCroiseLaLigneDeLecture() {
        // Centre à 50 px du haut du texte : passe à y = 200 quand le haut du texte est à 150,
        // c.-à-d. après avoir parcouru 400 − 150 = 250 px → 2,5 s après le début (20 s) = 22,5 s.
        NarrationPlan plan = planner.plan(spoken(1.0, 1.0), rendered(50, 350), scroll);
        assertEquals(22.5, plan.clips().get(0).startSeconds(), 1e-9);
        assertEquals(25.5, plan.clips().get(1).startSeconds(), 1e-9); // 300 px plus bas = 3 s plus tard
        assertEquals(0, plan.shifted());
        assertEquals(0, plan.dropped());
    }

    @Test
    void unePhraseTropLongueRetardeLaSuivante() {
        // 1re phrase de 4 s : elle finit à 26,5 s ; la 2e (idéalement 25,5 s) attend 26,5 + 0,15 s de pause.
        NarrationPlan plan = planner.plan(spoken(4.0, 1.0), rendered(50, 350), scroll);
        assertEquals(26.5 + NarrationPlanner.GAP_SECONDS, plan.clips().get(1).startSeconds(), 1e-9);
        assertEquals(1, plan.shifted());
    }

    @Test
    void vitesseMaximaleSansChevauchement() {
        // 300 px entre les lignes, 1re phrase de 2,85 s + 0,15 s de pause = 3 s → au plus 300 / 3 = 100 px/s.
        NarrationPlan plan = planner.plan(spoken(2.85, 1.0), rendered(50, 350), scroll);
        assertEquals(100.0, plan.maxSpeed(), 1e-9);
        assertEquals(Double.POSITIVE_INFINITY,
                planner.plan(spoken(1.0), rendered(50), scroll).maxSpeed(), "une seule ligne : aucune contrainte");
    }

    @Test
    void lesLignesApresLaFinDeLaVideoNeSontPasLues() {
        // Vidéo de 12 s, défilement de 10 s → début à 2 s. Ligne à 550 px : 2 + (400 − 200 + 550)/100 = 9,5 s → lue.
        // La phrase de 2,5 s qui précède repousse la suivante après 12 s → non lue.
        ScrollCalculator court = new ScrollCalculator(400, 600, 100, 12);
        NarrationPlan plan = planner.plan(spoken(1.0, 2.5, 1.0), rendered(100, 550, 580), court);
        assertEquals(2, plan.clips().size());
        assertEquals(1, plan.dropped());
    }

    @Test
    void nombreDeLignesIncoherentRefuse() {
        assertThrows(IllegalArgumentException.class, () -> planner.plan(spoken(1.0), rendered(50, 350), scroll));
        assertThrows(IllegalArgumentException.class, () -> new NarrationPlanner(1.5));
    }
}
