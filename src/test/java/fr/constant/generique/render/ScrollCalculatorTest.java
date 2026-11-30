package fr.constant.generique.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cas de référence : image de 360 px de haut, texte de 640 px, 100 px/s, vidéo de 20 s.
 * Le texte doit parcourir 360 + 640 = 1000 px → 10 s → il commence à t = 10 s.
 */
class ScrollCalculatorTest {

    private static final double EPS = 1e-9;
    private final ScrollCalculator calc = new ScrollCalculator(360, 640, 100, 20);

    @Test
    void dureeDuDefilement() {
        assertEquals(10.0, calc.scrollDuration(), EPS);
    }

    @Test
    void commenceDixSecondesAvantLaFin() {
        assertEquals(10.0, calc.startTime(), EPS);
        assertFalse(calc.isTruncated());
    }

    @Test
    void positionAuCoursDuTemps() {
        assertEquals(360.0, calc.offsetY(5), EPS);     // avant le début : sous l'image
        assertEquals(360.0, calc.offsetY(10), EPS);    // début : haut du texte au bas de l'image
        assertEquals(-140.0, calc.offsetY(15), EPS);   // 5 s × 100 px/s = 500 px parcourus
        assertEquals(-640.0, calc.offsetY(20), EPS);   // fin : le bas du texte sort par le haut
    }

    @Test
    void visibilite() {
        assertFalse(calc.isVisible(5));
        assertFalse(calc.isVisible(10));   // 0 pixel visible
        assertTrue(calc.isVisible(10.5));
        assertTrue(calc.isVisible(19.9));
        assertFalse(calc.isVisible(20));
    }

    @Test
    void videoTropCourteCommenceAZero() {
        ScrollCalculator court = new ScrollCalculator(360, 640, 100, 5);
        assertEquals(0.0, court.startTime(), EPS);
        assertTrue(court.isTruncated());
    }

    @Test
    void conversionPourcentage() {
        assertEquals(72.0, ScrollCalculator.percentToPxPerSec(10, 720), EPS);
    }

    @Test
    void vitesseInvalideRefusee() {
        assertThrows(IllegalArgumentException.class, () -> new ScrollCalculator(360, 640, 0, 20));
    }

    @Test
    void fonctionInverse() {
        // le point à 100 px du haut du texte passe à y = 216 quand offsetY = 116 → t = 10 + 244/100
        assertEquals(12.44, calc.timeWhenAt(100, 216), 1e-6);
    }

    @Test
    void valeursAbsurdesRefusees() {
        assertThrows(IllegalArgumentException.class, () -> new ScrollCalculator(360, 640, -5, 20));
        assertThrows(IllegalArgumentException.class, () -> new ScrollCalculator(360, 640, Double.NaN, 20));
        assertThrows(IllegalArgumentException.class, () -> new ScrollCalculator(0, 640, 100, 20));
        assertThrows(IllegalArgumentException.class, () -> new ScrollCalculator(360, 640, 100, -1));
    }

    @Test
    void vitesseMinimalePourToutAfficher() {
        // 1000 px en 20 s → 50 px/s ; et à cette vitesse exacte, rien n'est coupé
        assertEquals(50.0, calc.minimumSpeed(), EPS);
        assertFalse(new ScrollCalculator(360, 640, 50, 20).isTruncated());
        assertTrue(new ScrollCalculator(360, 640, 49, 20).isTruncated());
    }

    @Test
    void lInverseRetrouveLaPosition() {
        // aller-retour : si le point 300 du texte est à y = 100 à l'instant t, offsetY(t) + 300 doit valoir 100
        double t = calc.timeWhenAt(300, 100);
        assertEquals(100.0, calc.offsetY(t) + 300, 1e-9);
    }
}
