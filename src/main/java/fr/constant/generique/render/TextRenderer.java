package fr.constant.generique.render;

import fr.constant.generique.model.CreditsText;

import java.awt.Color;

/**
 * Dessine tout le générique UNE SEULE FOIS dans une BufferedImage transparente (étape 05), avec Java2D.
 *
 * <p>Pourquoi Java2D et pas un Text JavaFX + snapshot() ? snapshot() doit être appelé sur le thread
 * JavaFX, alors que le rendu vidéo tourne dans un thread en arrière-plan. Graphics2D fonctionne
 * dans n'importe quel thread. Voir docs/notions/mat-et-images.md.</p>
 */
public class TextRenderer {

    private final String fontFamily;
    private final int fontSize;
    private final Color color;
    private final int width;

    /**
     * @param width largeur de l'image à produire (= largeur de la vidéo)
     */
    public TextRenderer(String fontFamily, int fontSize, Color color, int width) {
        this.fontFamily = fontFamily;
        this.fontSize = fontSize;
        this.color = color;
        this.width = width;
    }

    public RenderedCredits render(CreditsText credits) {
        // TODO étape 05.1 — créer une Font (titres un peu plus grands, ex. x1.3, en gras)
        // TODO étape 05.2 — mesurer la hauteur totale avec FontMetrics (getHeight() par ligne, interligne pour les vides)
        // TODO étape 05.3 — créer new BufferedImage(width, hauteur, BufferedImage.TYPE_4BYTE_ABGR)
        // TODO étape 05.4 — Graphics2D : activer l'antialiasing du texte, dessiner chaque ligne centrée
        // TODO étape 05.5 — mémoriser le centre de chaque ligne non vide, g.dispose()
        throw new UnsupportedOperationException("TODO étape 05 — voir docs/05-rendu-texte.md");
    }
}
