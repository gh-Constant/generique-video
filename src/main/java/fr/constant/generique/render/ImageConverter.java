package fr.constant.generique.render;

import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.imgproc.Imgproc;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;

/**
 * Conversions entre les représentations d'image (étape 05).
 * <ul>
 *   <li>BufferedImage TYPE_4BYTE_ABGR : octets rangés A,B,G,R</li>
 *   <li>Mat CV_8UC4 OpenCV : octets rangés B,G,R,A</li>
 *   <li>Mat CV_8UC3 (frame vidéo) : B,G,R</li>
 * </ul>
 */
public final class ImageConverter {

    private ImageConverter() {
    }

    /** BufferedImage ABGR → Mat CV_8UC4 (BGRA). L'appelant doit faire release() sur le Mat. */
    public static Mat toMat(BufferedImage abgr) {
        if (abgr.getType() != BufferedImage.TYPE_4BYTE_ABGR) {
            throw new IllegalArgumentException("Image attendue de type TYPE_4BYTE_ABGR");
        }
        // 05.6 — accès DIRECT au tableau d'octets de l'image (pas de copie) : [A,B,G,R, A,B,G,R, ...]
        byte[] src = ((DataBufferByte) abgr.getRaster().getDataBuffer()).getData();

        // 05.7 — réordonner chaque pixel ABGR → BGRA dans un nouveau tableau (on ne modifie pas l'image d'origine).
        byte[] dst = new byte[src.length];
        for (int i = 0; i < src.length; i += 4) {
            dst[i] = src[i + 1];     // B
            dst[i + 1] = src[i + 2]; // G
            dst[i + 2] = src[i + 3]; // R
            dst[i + 3] = src[i];     // A
        }
        Mat mat = new Mat(abgr.getHeight(), abgr.getWidth(), CvType.CV_8UC4);
        mat.put(0, 0, dst); // copie du tableau Java vers la mémoire native du Mat
        return mat;
    }

    /** Mat BGR (frame vidéo) → image JavaFX, pour l'aperçu dans l'IHM (étape 11.7). */
    public static WritableImage toFxImage(Mat bgr) {
        // JavaFX sait lire des octets B,G,R,A : on ajoute un canal alpha opaque avec OpenCV.
        Mat bgra = new Mat();
        Imgproc.cvtColor(bgr, bgra, Imgproc.COLOR_BGR2BGRA);
        byte[] bytes = new byte[(int) (bgra.total() * bgra.channels())];
        bgra.get(0, 0, bytes);
        int w = bgra.cols();
        int h = bgra.rows();
        bgra.release();

        WritableImage image = new WritableImage(w, h);
        image.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getByteBgraInstance(), bytes, 0, w * 4);
        return image;
    }
}
