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
        // TODO étape 06.1 — calculer l'intersection verticale entre le calque décalé et la frame
        // TODO étape 06.2 — si vide, ne rien faire ; sinon prendre les deux sous-matrices (Mat.submat / rowRange)
        // TODO étape 06.3 — appeler blend(...) sur ces deux zones
        throw new UnsupportedOperationException("TODO étape 06 — voir docs/06-incrustation-droite.md");
    }

    /**
     * Mélange {@code overlayBgra} sur {@code baseBgr}, de même taille. Modifie {@code baseBgr} sur place.
     */
    public static void blend(Mat baseBgr, Mat overlayBgra) {
        // TODO étape 06.4 — Core.split pour isoler alpha, conversions en CV_32F, multiply/add, Core.merge
        //                   (ou : boucle sur des tableaux byte[] récupérés avec get/put, plus simple à comprendre)
        throw new UnsupportedOperationException("TODO étape 06.4 — voir docs/06-incrustation-droite.md");
    }
}
