package fr.constant.generique.render;

import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

/**
 * Effet de perspective (étape 07) : on déforme le calque du générique (taille de l'image) pour que
 * le RECTANGLE de l'écran devienne un TRAPÈZE dont le haut est plus étroit → impression de profondeur,
 * comme un texte posé à plat sur un sol qui s'éloigne.
 *
 * <pre>
 *  source (rectangle)           destination (trapèze)
 *  (0,0) ─────────── (w,0)          (xL,0) ── (xR,0)        xL = (w − wh)/2, xR = (w + wh)/2
 *    │                 │              /          \          wh = w × topWidthRatio
 *    │                 │             /            \
 *  (0,h) ─────────── (w,h)      (0,h) ──────────── (w,h)
 * </pre>
 *
 * La matrice 3×3 (homographie) est calculée UNE fois dans le constructeur, puis réutilisée à chaque frame.
 * Voir docs/notions/homographie-perspective.md.
 */
public class PerspectiveWarper implements AutoCloseable {

    private final int width;
    private final int height;
    private final double topWidthRatio;
    /** Facteur d'opacité (0..256) pour chaque ligne de la zone de fondu en haut de l'image. */
    private final int[] fadeFactors;
    private final Mat matrix;
    /** Résultat de warp(), réutilisé d'une image à l'autre pour ne pas réallouer 3,6 Mo par image. */
    private final Mat warped = new Mat();

    /**
     * @param topWidthRatio largeur du haut du trapèze / largeur de l'image, dans ]0, 1] (1 = pas d'effet)
     * @param fadeRatio     part haute de l'image où le texte s'estompe progressivement, dans [0, 1[
     */
    public PerspectiveWarper(int width, int height, double topWidthRatio, double fadeRatio) {
        if (!(topWidthRatio > 0 && topWidthRatio <= 1) || !(fadeRatio >= 0 && fadeRatio < 1)) {
            throw new IllegalArgumentException("topWidthRatio dans ]0,1] et fadeRatio dans [0,1[ attendus");
        }
        this.width = width;
        this.height = height;
        this.topWidthRatio = topWidthRatio;

        // 07.3 — l'homographie qui envoie les 4 coins du rectangle sur les 4 coins du trapèze.
        MatOfPoint2f src = sourcePoints();
        MatOfPoint2f dst = destinationPoints();
        this.matrix = Imgproc.getPerspectiveTransform(src, dst);
        src.release();
        dst.release();

        // 07.5 — rampe de fondu pré-calculée : 0 tout en haut → 256 (opaque) à fadeRatio × hauteur.
        int fadeRows = (int) Math.round(fadeRatio * height);
        this.fadeFactors = new int[fadeRows];
        for (int y = 0; y < fadeRows; y++) {
            fadeFactors[y] = (int) Math.round(256.0 * y / fadeRows);
        }
    }

    /** 07.1 — Les 4 coins de l'image, dans l'ordre haut-gauche, haut-droit, bas-droit, bas-gauche. */
    public MatOfPoint2f sourcePoints() {
        return new MatOfPoint2f(
                new Point(0, 0),
                new Point(width, 0),
                new Point(width, height),
                new Point(0, height));
    }

    /** 07.2 — Les 4 coins du trapèze, MÊME ORDRE que sourcePoints() (sinon l'image est retournée/tordue). */
    public MatOfPoint2f destinationPoints() {
        double topWidth = width * topWidthRatio;
        double xLeft = (width - topWidth) / 2;     // haut centré
        double xRight = (width + topWidth) / 2;
        return new MatOfPoint2f(
                new Point(xLeft, 0),               // haut-gauche : rapproché du centre
                new Point(xRight, 0),              // haut-droit  : rapproché du centre
                new Point(width, height),          // bas-droit   : inchangé (le texte entre à taille normale)
                new Point(0, height));             // bas-gauche  : inchangé
    }

    public Mat matrix() {
        return matrix;
    }

    /**
     * Déforme un calque BGRA de la taille de l'image et applique le fondu vers le haut.
     *
     * @return un Mat BGRA de même taille, à passer à Compositor.blend. Il appartient au warper (réutilisé à
     *         l'appel suivant) : ne pas le libérer soi-même, appeler close() sur le warper à la fin.
     */
    public Mat warp(Mat layerBgra) {
        // 07.4 — pour chaque pixel de la DESTINATION, OpenCV calcule (avec l'inverse de la matrice) d'où il vient
        // dans la source et interpole (INTER_LINEAR = moyenne des 4 voisins → bords lisses).
        // Ce qui tombe hors de la source est rempli avec la valeur de bord : (0,0,0,0) = transparent.
        Imgproc.warpPerspective(layerBgra, warped, matrix, new Size(width, height),
                Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, new Scalar(0, 0, 0, 0));
        applyFade();
        return warped;
    }

    /** 07.5 — Multiplie l'alpha des lignes du haut par la rampe : le texte s'efface en s'éloignant. */
    private void applyFade() {
        int rows = fadeFactors.length;
        if (rows == 0) {
            return;
        }
        // On ne lit et réécrit QUE la bande du haut, pas toute l'image.
        Mat band = warped.rowRange(0, rows);
        byte[] px = new byte[rows * width * 4];
        band.get(0, 0, px);
        for (int y = 0; y < rows; y++) {
            int factor = fadeFactors[y];
            int rowStart = y * width * 4;
            for (int i = rowStart + 3; i < rowStart + width * 4; i += 4) { // +3 = canal alpha (BGRA)
                int a = px[i] & 0xFF;
                if (a != 0) {
                    px[i] = (byte) ((a * factor) >> 8); // >> 8 = division par 256, rapide
                }
            }
        }
        band.put(0, 0, px);
        band.release();
    }

    /** Calque transparent de la taille de l'image, à remplir avec Compositor.copyAt avant warp(). */
    public Mat newViewport() {
        return new Mat(height, width, CvType.CV_8UC4, new Scalar(0, 0, 0, 0));
    }

    @Override
    public void close() {
        matrix.release();
        warped.release();
    }
}
