package fr.constant.generique;

/**
 * Charge une seule fois la librairie native OpenCV (fournie par la dépendance org.openpnp:opencv).
 * À appeler avant toute utilisation d'une classe OpenCV (Mat, VideoCapture, Imgproc...).
 */
public final class OpenCvLoader {

    private static boolean loaded = false;

    private OpenCvLoader() {
    }

    public static synchronized void load() {
        if (!loaded) {
            nu.pattern.OpenCV.loadLocally();
            loaded = true;
        }
    }
}
