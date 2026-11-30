package fr.constant.generique.voice;

import fr.constant.generique.render.RenderedCredits;
import fr.constant.generique.render.ScrollCalculator;

import java.util.List;

/**
 * Décide QUAND chaque ligne est lue : au moment où elle passe la « ligne de lecture »
 * (ex. 60 % de la hauteur de l'écran). Détecte les chevauchements entre clips.
 */
public class NarrationPlanner {

    /** Position de la ligne de lecture, en fraction de la hauteur de l'image (0 = haut, 1 = bas). */
    private final double readingLine;

    public NarrationPlanner(double readingLine) {
        this.readingLine = readingLine;
    }

    /**
     * @param spoken     résultat du VoiceEngine (même ordre que les lignes non vides)
     * @param rendered   pour connaître l'ordonnée de chaque ligne dans le texte
     * @param scroll     pour convertir une ordonnée en instant (timeWhenAt)
     * @param frameHeight hauteur de l'image
     */
    public List<NarrationClip> plan(List<SpokenLine> spoken, RenderedCredits rendered,
                                    ScrollCalculator scroll, int frameHeight) {
        // TODO étape 12.4 — start = scroll.timeWhenAt(lineCenterY, readingLine * frameHeight)
        // TODO étape 12.5 — si un clip commence avant la fin du précédent : le décaler, ou signaler qu'il
        //                   faut ralentir le défilement (vitesse max conseillée = à calculer)
        throw new UnsupportedOperationException("TODO étape 12.4 — voir docs/12-voix-ia.md");
    }
}
