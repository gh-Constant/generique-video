package fr.constant.generique;

import org.junit.jupiter.api.Test;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Vérifie que le setup fonctionne : la librairie native OpenCV se charge et on peut créer un Mat. */
class OpenCvSmokeTest {

    @Test
    void opencvSeCharge() {
        OpenCvLoader.load();
        assertTrue(Core.VERSION.startsWith("4."), "version OpenCV inattendue : " + Core.VERSION);

        Mat m = new Mat(10, 20, CvType.CV_8UC3);
        assertEquals(10, m.rows());
        assertEquals(20, m.cols());
        assertEquals(3, m.channels());
        m.release();
    }
}
