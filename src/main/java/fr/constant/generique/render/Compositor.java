package fr.constant.generique.render;

import org.opencv.core.Mat;

/**
 * Incruste un calque transparent dans une frame vidéo (étape 06) par « alpha blending » :
 * <pre>resultat = alpha * texte + (1 - alpha) * frame</pre>
 * Voir docs/notions/alpha-blending.md.
 */
public final class Compositor {

    private Compositor() {
    }

    /**
     * Mode droit : colle le calque {@code creditsBgra} (aussi large que la frame, très haut) dans {@code frameBgr},
     * son bord haut placé à l'ordonnée {@code offsetY} (peut être négative ou > hauteur de la frame).
     * Modifie {@code frameBgr} sur place.
     */
    public static void overlayAt(Mat frameBgr, Mat creditsBgra, int offsetY) {
        if (frameBgr.cols() != creditsBgra.cols()) {
            throw new IllegalArgumentException("Le calque doit avoir la largeur de l'image");
        }
        // 06.1 — intersection verticale. Le calque couvre les lignes [offsetY, offsetY + hCalque[ de l'image,
        // l'image couvre [0, hImage[. On garde la partie commune.
        int yStart = Math.max(0, offsetY);
        int yEnd = Math.min(frameBgr.rows(), offsetY + creditsBgra.rows());
        // 06.2 — rien en commun (texte au-dessus ou en dessous de l'image) : rien à faire.
        if (yStart >= yEnd) {
            return;
        }
        // Les mêmes lignes, exprimées dans le repère du calque : on retire le décalage.
        // rowRange(a, b) = sous-matrice des lignes a à b-1, qui PARTAGE la mémoire du Mat d'origine :
        // écrire dans frameRoi écrit directement dans l'image. Aucune copie.
        Mat frameRoi = frameBgr.rowRange(yStart, yEnd);
        Mat layerRoi = creditsBgra.rowRange(yStart - offsetY, yEnd - offsetY);
        // 06.3 — mélange sur cette zone seulement.
        blend(frameRoi, layerRoi);
        // release() d'une sous-matrice ne libère que son « en-tête », pas les pixels partagés.
        frameRoi.release();
        layerRoi.release();
    }

    /**
     * Étape 07 — COPIE (sans mélange) la partie visible du calque dans {@code viewportBgra}, un calque transparent
     * de la taille de l'image. Même calcul d'intersection que overlayAt. Le résultat sera ensuite déformé.
     */
    public static void copyAt(Mat viewportBgra, Mat creditsBgra, int offsetY) {
        int yStart = Math.max(0, offsetY);
        int yEnd = Math.min(viewportBgra.rows(), offsetY + creditsBgra.rows());
        if (yStart >= yEnd) {
            return;
        }
        Mat target = viewportBgra.rowRange(yStart, yEnd);
        Mat source = creditsBgra.rowRange(yStart - offsetY, yEnd - offsetY);
        source.copyTo(target); // copie des pixels de source dans la zone partagée de viewport
        target.release();
        source.release();
    }

    /**
     * 06.4 — Mélange {@code overlayBgra} (4 canaux) sur {@code baseBgr} (3 canaux), de même taille.
     * Modifie {@code baseBgr} sur place.
     */
    public static void blend(Mat baseBgr, Mat overlayBgra) {
        int pixels = baseBgr.rows() * baseBgr.cols();
        // Version « tableaux » : on copie les pixels dans des byte[] Java, on calcule, on recopie.
        // Plus lente qu'une version 100 % OpenCV, mais chaque étape est lisible et facile à déboguer.
        byte[] base = new byte[pixels * 3];
        byte[] over = new byte[pixels * 4];
        baseBgr.get(0, 0, base);
        overlayBgra.get(0, 0, over);

        for (int p = 0; p < pixels; p++) {
            // Les byte Java sont SIGNÉS (-128..127) : « & 0xFF » donne la vraie valeur 0..255.
            int a = over[p * 4 + 3] & 0xFF;
            if (a == 0) {
                continue; // pixel du calque totalement transparent (l'immense majorité) : rien à changer
            }
            for (int c = 0; c < 3; c++) { // c = 0 bleu, 1 vert, 2 rouge
                int text = over[p * 4 + c] & 0xFF;
                int back = base[p * 3 + c] & 0xFF;
                // Moyenne pondérée par alpha, en entiers. « + 127 » pour arrondir au lieu de tronquer.
                base[p * 3 + c] = (byte) ((a * text + (255 - a) * back + 127) / 255);
            }
        }
        baseBgr.put(0, 0, base);
    }
}
