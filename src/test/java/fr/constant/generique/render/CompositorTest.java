package fr.constant.generique.render;

import fr.constant.generique.OpenCvLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Scalar;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Étape 06 : alpha blending et découpage de la zone visible. */
class CompositorTest {

    @BeforeAll
    static void loadOpenCv() {
        OpenCvLoader.load();
    }

    private static int[] pixel(Mat bgr, int row) {
        byte[] px = new byte[3];
        bgr.get(row, 0, px);
        return new int[]{px[0] & 0xFF, px[1] & 0xFF, px[2] & 0xFF};
    }

    @Test
    void alphaZeroUnEtMoitie() {
        Mat base = new Mat(3, 1, CvType.CV_8UC3, new Scalar(0, 0, 0));          // noir
        Mat over = new Mat(3, 1, CvType.CV_8UC4);
        over.put(0, 0, new byte[]{
                (byte) 200, (byte) 200, (byte) 200, 0,          // ligne 0 : transparent
                (byte) 200, (byte) 200, (byte) 200, (byte) 255, // ligne 1 : opaque
                (byte) 200, (byte) 200, (byte) 200, (byte) 128}); // ligne 2 : à moitié
        Compositor.blend(base, over);
        assertArrayEquals(new int[]{0, 0, 0}, pixel(base, 0), "alpha 0 : le fond ne change pas");
        assertArrayEquals(new int[]{200, 200, 200}, pixel(base, 1), "alpha 255 : le texte remplace le fond");
        assertArrayEquals(new int[]{100, 100, 100}, pixel(base, 2), "alpha 128 : moitié texte, moitié fond");
    }

    /** Calque de 4 lignes, chaque ligne a une couleur (opaque) égale à 10 × (numéro + 1). */
    private static Mat calqueNumerote() {
        Mat layer = new Mat(4, 1, CvType.CV_8UC4);
        for (int r = 0; r < 4; r++) {
            int v = 10 * (r + 1);
            layer.put(r, 0, new byte[]{(byte) v, (byte) v, (byte) v, (byte) 255});
        }
        return layer;
    }

    @Test
    void texteQuiEntreParLeBas() {
        Mat frame = new Mat(5, 1, CvType.CV_8UC3, new Scalar(0, 0, 0));
        Compositor.overlayAt(frame, calqueNumerote(), 3); // calque sur les lignes 3..6 → seules 3 et 4 visibles
        assertEquals(0, pixel(frame, 2)[0]);
        assertEquals(10, pixel(frame, 3)[0], "1re ligne du calque");
        assertEquals(20, pixel(frame, 4)[0], "2e ligne du calque");
    }

    @Test
    void texteQuiSortParLeHaut() {
        Mat frame = new Mat(5, 1, CvType.CV_8UC3, new Scalar(0, 0, 0));
        Compositor.overlayAt(frame, calqueNumerote(), -2); // lignes 0 et 1 du calque déjà sorties
        assertEquals(30, pixel(frame, 0)[0], "3e ligne du calque en haut de l'image");
        assertEquals(40, pixel(frame, 1)[0]);
        assertEquals(0, pixel(frame, 2)[0], "sous le calque : inchangé");
    }

    @Test
    void texteHorsImageNeFaitRien() {
        Mat frame = new Mat(5, 1, CvType.CV_8UC3, new Scalar(7, 7, 7));
        Compositor.overlayAt(frame, calqueNumerote(), 5);   // juste en dessous
        Compositor.overlayAt(frame, calqueNumerote(), -4);  // juste au-dessus
        Compositor.overlayAt(frame, calqueNumerote(), 999);
        for (int r = 0; r < 5; r++) {
            assertEquals(7, pixel(frame, r)[0]);
        }
    }
}
