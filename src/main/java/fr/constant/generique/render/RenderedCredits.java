package fr.constant.generique.render;

import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Résultat du rendu typographique : une grande image transparente contenant tout le générique.
 *
 * @param image         image TYPE_4BYTE_ABGR, largeur = largeur de la vidéo, hauteur = hauteur du texte
 * @param lineCenterY   pour chaque ligne NON vide, ordonnée de son centre dans l'image (pour la narration)
 */
public record RenderedCredits(BufferedImage image, List<Integer> lineCenterY) {

    public int height() {
        return image.getHeight();
    }
}
