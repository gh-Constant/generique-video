package fr.constant.generique.render;

import javafx.scene.image.WritableImage;
import org.opencv.core.Mat;

import java.awt.image.BufferedImage;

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

    /** BufferedImage ABGR → Mat CV_8UC4 (BGRA). */
    public static Mat toMat(BufferedImage abgr) {
        // TODO étape 05.6 — récupérer les octets : ((DataBufferByte) img.getRaster().getDataBuffer()).getData()
        // TODO étape 05.7 — les copier dans un Mat CV_8UC4 (mat.put(0, 0, bytes)) puis réordonner les canaux
        //                   ABGR → BGRA (Core.mixChannels, ou boucle sur le tableau avant le put)
        throw new UnsupportedOperationException("TODO étape 05.6 — voir docs/05-rendu-texte.md");
    }

    /** Mat BGR (frame vidéo) → image JavaFX, pour l'aperçu dans l'IHM (optionnel, voir docs/idees.md). */
    public static WritableImage toFxImage(Mat bgr) {
        throw new UnsupportedOperationException("TODO étape 11 — voir docs/11-options.md");
    }
}
