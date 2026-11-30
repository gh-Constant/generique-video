package fr.constant.generique.render;

import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint2f;

/**
 * Effet de perspective (étape 07) : on déforme le calque du générique (taille de l'image) pour que
 * le RECTANGLE de l'écran devienne un TRAPÈZE dont le haut est plus étroit → impression de profondeur.
 *
 * <pre>
 *  source (rectangle)           destination (trapèze)
 *  (0,0) ─────────── (w,0)          (xL,yT) ── (xR,yT)
 *    │                 │              /          \
 *    │                 │             /            \
 *  (0,h) ─────────── (w,h)      (0,h) ──────────── (w,h)
 * </pre>
 *
 * La matrice 3×3 (homographie) est calculée UNE fois dans le constructeur, puis réutilisée à chaque frame.
 * Voir docs/notions/homographie-perspective.md.
 */
public class PerspectiveWarper {

    private final int width;
    private final int height;
    private final double topWidthRatio;
    private final double fadeRatio;
    private Mat matrix;

    /**
     * @param topWidthRatio largeur du haut du trapèze / largeur de l'image (ex. 0.35)
     * @param fadeRatio     part haute de l'image où le texte s'estompe progressivement (ex. 0.25)
     */
    public PerspectiveWarper(int width, int height, double topWidthRatio, double fadeRatio) {
        this.width = width;
        this.height = height;
        this.topWidthRatio = topWidthRatio;
        this.fadeRatio = fadeRatio;
        // TODO étape 07.3 — this.matrix = Imgproc.getPerspectiveTransform(sourcePoints(), destinationPoints());
    }

    /** Les 4 coins de l'image, dans l'ordre haut-gauche, haut-droit, bas-droit, bas-gauche. */
    public MatOfPoint2f sourcePoints() {
        throw new UnsupportedOperationException("TODO étape 07.1 — voir docs/07-perspective.md");
    }

    /** Les 4 coins du trapèze, MÊME ORDRE que sourcePoints(). */
    public MatOfPoint2f destinationPoints() {
        // TODO étape 07.2 — bas inchangé ; haut centré, de largeur width * topWidthRatio
        //                   (option : descendre aussi un peu le haut pour éviter que le texte touche le bord)
        throw new UnsupportedOperationException("TODO étape 07.2 — voir docs/07-perspective.md");
    }

    public Mat matrix() {
        return matrix;
    }

    /**
     * Déforme un calque BGRA de la taille de l'image et applique le fondu vers le haut.
     * @return un nouveau Mat BGRA de même taille, à passer ensuite à Compositor.blend
     */
    public Mat warp(Mat layerBgra) {
        // TODO étape 07.4 — Imgproc.warpPerspective(src, dst, matrix, new Size(width, height),
        //                   Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, new Scalar(0, 0, 0, 0))
        // TODO étape 07.5 — multiplier le canal alpha par un dégradé (0 en haut → 1 à fadeRatio * height)
        throw new UnsupportedOperationException("TODO étape 07.4 — voir docs/07-perspective.md");
    }
}
