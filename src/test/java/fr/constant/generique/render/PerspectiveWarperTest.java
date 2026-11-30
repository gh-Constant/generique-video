package fr.constant.generique.render;

import fr.constant.generique.OpenCvLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Scalar;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerspectiveWarperTest {

    @BeforeAll
    static void loadOpenCv() {
        OpenCvLoader.load();
    }

    /** Applique la matrice à un point, comme warpPerspective le fait pour chaque pixel. */
    private static Point map(PerspectiveWarper w, double x, double y) {
        MatOfPoint2f src = new MatOfPoint2f(new Point(x, y));
        MatOfPoint2f dst = new MatOfPoint2f();
        Core.perspectiveTransform(src, dst, w.matrix());
        return dst.toArray()[0];
    }

    @Test
    void lesCoinsDuBasNeBougentPas() {
        PerspectiveWarper w = new PerspectiveWarper(1000, 500, 0.4, 0.25);
        Point bl = map(w, 0, 500);
        Point br = map(w, 1000, 500);
        assertEquals(0, bl.x, 0.5);
        assertEquals(500, bl.y, 0.5);
        assertEquals(1000, br.x, 0.5);
        assertEquals(500, br.y, 0.5);
    }

    @Test
    void leHautEstRetreciEtCentre() {
        PerspectiveWarper w = new PerspectiveWarper(1000, 500, 0.4, 0.25);
        Point tl = map(w, 0, 0);
        Point tr = map(w, 1000, 0);
        assertEquals(400, tr.x - tl.x, 0.5);      // 40 % de la largeur
        assertEquals(500, (tl.x + tr.x) / 2, 0.5); // centré
    }

    private static int alpha(Mat bgra, int row, int col) {
        byte[] px = new byte[4];
        bgra.get(row, col, px);
        return px[3] & 0xFF;
    }

    @Test
    void calqueOpaqueDevientUnTrapezeQuiSEfface() {
        try (PerspectiveWarper w = new PerspectiveWarper(200, 100, 0.4, 0.25)) {
            Mat plein = new Mat(100, 200, CvType.CV_8UC4, new Scalar(255, 255, 255, 255));
            Mat out = w.warp(plein);
            assertEquals(255, alpha(out, 95, 20), "près du bas-gauche : couvert (au bord exact, l'interpolation donne un alpha partiel)");
            assertEquals(255, alpha(out, 60, 100), "centre : couvert et hors zone de fondu");
            assertEquals(0, alpha(out, 30, 5), "coin haut-gauche : hors du trapèze, transparent");
            assertEquals(0, alpha(out, 0, 100), "toute première ligne : fondu à 0");
            int milieuFondu = alpha(out, 12, 100);
            assertTrue(milieuFondu > 60 && milieuFondu < 200, "à mi-fondu : partiellement transparent " + milieuFondu);
            plein.release();
        }
    }

    @Test
    void parametresInvalides() {
        assertThrows(IllegalArgumentException.class, () -> new PerspectiveWarper(200, 100, 0, 0.2));
        assertThrows(IllegalArgumentException.class, () -> new PerspectiveWarper(200, 100, 0.5, 1));
    }
}
