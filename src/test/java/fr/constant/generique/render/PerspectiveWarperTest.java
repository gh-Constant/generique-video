package fr.constant.generique.render;

import fr.constant.generique.OpenCvLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.opencv.core.Core;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Disabled("Activer à l'étape 07 (docs/07-perspective.md)")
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
}
