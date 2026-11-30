package fr.constant.generique.render;

import fr.constant.generique.model.CreditLine;
import fr.constant.generique.model.CreditsText;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Dessine tout le générique UNE SEULE FOIS dans une BufferedImage transparente (étape 05), avec Java2D.
 *
 * <p>Pourquoi Java2D et pas un Text JavaFX + snapshot() ? snapshot() doit être appelé sur le thread
 * JavaFX, alors que le rendu vidéo tourne dans un thread en arrière-plan. Graphics2D fonctionne
 * dans n'importe quel thread. Et pourquoi pas Imgproc.putText d'OpenCV ? Il ne connaît que quelques
 * polices « fil de fer » sans accents. Voir docs/notions/mat-et-images.md.</p>
 *
 * <p>Mise en page : chaque ligne est centrée horizontalement ; un titre est en gras et 1,3 fois plus grand ;
 * une ligne vide vaut une hauteur de ligne normale ; une marge d'une demi-ligne en haut et en bas évite que
 * l'antialiasing des lettres soit coupé au bord de l'image.</p>
 */
public class TextRenderer {

    /** Agrandissement des titres. */
    static final double TITLE_SCALE = 1.3;
    /** Marge horizontale minimale de chaque côté, en fraction de la largeur (une ligne ne touche jamais le bord). */
    static final double SIDE_MARGIN = 0.05;

    private final String fontFamily;
    private final int fontSize;
    private final Color color;
    private final int width;

    /**
     * @param width largeur de l'image à produire (= largeur de la vidéo)
     */
    public TextRenderer(String fontFamily, int fontSize, Color color, int width) {
        if (fontSize <= 0 || width <= 0) {
            throw new IllegalArgumentException("Taille de police et largeur doivent être > 0");
        }
        this.fontFamily = fontFamily;
        this.fontSize = fontSize;
        this.color = color;
        this.width = width;
    }

    /** Agrandissement minimal accepté avant de passer au retour à la ligne (75 % de la taille demandée). */
    static final double MIN_SHRINK = 0.75;

    /** Une ligne prête à dessiner : texte nettoyé, police (éventuellement réduite), hauteur occupée. */
    private record Layout(String text, Font font, int height, boolean blank) {
    }

    public RenderedCredits render(CreditsText credits) {
        // 05.1 — les deux polices. Font(nom, style, taille) : si le nom est inconnu, Java prend une police par défaut.
        Font normal = new Font(fontFamily, Font.PLAIN, fontSize);
        Font title = new Font(fontFamily, Font.BOLD, (int) Math.round(fontSize * TITLE_SCALE));

        // 05.2 — pour MESURER du texte il faut un Graphics2D ; on en prend un sur une image de 1×1 pixel.
        BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_4BYTE_ABGR);
        Graphics2D measure = scratch.createGraphics();
        int maxTextWidth = (int) (width * (1 - 2 * SIDE_MARGIN));
        // Une ligne du fichier peut donner PLUSIEURS lignes dessinées (retour à la ligne si trop longue) :
        // on garde donc des groupes, un par ligne du fichier.
        List<List<Layout>> groups = new ArrayList<>();
        for (CreditLine line : credits.lines()) {
            groups.add(layout(line, line.title() ? title : normal, normal, measure, maxTextWidth));
        }
        int margin = measure.getFontMetrics(normal).getHeight() / 2;
        measure.dispose();

        int totalHeight = 2 * margin;
        for (List<Layout> group : groups) {
            for (Layout l : group) {
                totalHeight += l.height();
            }
        }

        // 05.3 — l'image finale. TYPE_4BYTE_ABGR : 4 octets par pixel (alpha, bleu, vert, rouge),
        // tous à 0 au départ → entièrement TRANSPARENTE. On ne dessine que les lettres.
        BufferedImage image = new BufferedImage(width, totalHeight, BufferedImage.TYPE_4BYTE_ABGR);
        Graphics2D g = image.createGraphics();
        try {
            // 05.4 — antialiasing : les bords des lettres reçoivent un alpha intermédiaire (lissage)
            // au lieu d'un escalier de pixels. Sans lui, le texte « crénelé » scintille quand il bouge.
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setColor(color);

            // 05.5 — on empile les lignes de haut en bas et on note le centre de chaque ligne du fichier
            // non vide (centre du groupe si elle a été coupée en plusieurs morceaux).
            List<Integer> centers = new ArrayList<>();
            int top = margin;
            for (List<Layout> group : groups) {
                int groupTop = top;
                boolean blank = true;
                for (Layout l : group) {
                    if (!l.blank()) {
                        blank = false;
                        g.setFont(l.font());
                        FontMetrics fm = g.getFontMetrics();
                        int x = (width - fm.stringWidth(l.text())) / 2;   // centrage horizontal
                        int baseline = top + fm.getAscent();               // drawString attend la LIGNE DE BASE
                        g.drawString(l.text(), x, baseline);
                    }
                    top += l.height();
                }
                if (!blank) {
                    centers.add((groupTop + top) / 2);
                }
            }
            return new RenderedCredits(image, centers);
        } finally {
            g.dispose(); // libère les ressources du contexte graphique
        }
    }

    /**
     * Prépare une ligne du fichier. Trois cas :
     * <ol>
     *   <li>elle tient : une seule ligne dessinée ;</li>
     *   <li>elle dépasse un peu : on réduit sa police (jusqu'à 75 %) ;</li>
     *   <li>elle dépasse beaucoup : retour à la ligne entre les mots, à la taille normale.</li>
     * </ol>
     */
    private static List<Layout> layout(CreditLine line, Font font, Font normal, Graphics2D measure,
                                       int maxTextWidth) {
        if (line.isBlank()) {
            return List.of(new Layout("", normal, measure.getFontMetrics(normal).getHeight(), true));
        }
        String text = keepDisplayable(line.text(), font);
        int textWidth = measure.getFontMetrics(font).stringWidth(text);
        if (textWidth <= maxTextWidth) {
            return List.of(fitted(text, font, measure, maxTextWidth));
        }
        double ratio = (double) maxTextWidth / textWidth;
        if (ratio >= MIN_SHRINK) {
            return List.of(fitted(text, font.deriveFont((float) (font.getSize2D() * ratio)), measure, maxTextWidth));
        }
        return wrap(text, font, measure, maxTextWidth);
    }

    /** Retour à la ligne « glouton » : on ajoute des mots tant que la ligne tient dans la largeur. */
    private static List<Layout> wrap(String text, Font font, Graphics2D measure, int maxTextWidth) {
        FontMetrics fm = measure.getFontMetrics(font);
        List<Layout> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split("\\s+")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (fm.stringWidth(candidate) <= maxTextWidth || current.isEmpty()) {
                current.setLength(0);
                current.append(candidate);
            } else {
                lines.add(fitted(current.toString(), font, measure, maxTextWidth));
                current.setLength(0);
                current.append(word);
            }
        }
        lines.add(fitted(current.toString(), font, measure, maxTextWidth));
        return lines;
    }

    /** Une ligne à dessiner ; un mot seul plus large que l'image (cas extrême) est réduit pour tenir. */
    private static Layout fitted(String text, Font font, Graphics2D measure, int maxTextWidth) {
        int w = measure.getFontMetrics(font).stringWidth(text);
        Font used = w > maxTextWidth ? font.deriveFont((float) (font.getSize2D() * maxTextWidth / w)) : font;
        return new Layout(text, used, measure.getFontMetrics(used).getHeight(), text.isBlank());
    }

    /**
     * Retire les caractères que la police ne peut pas afficher (ex. emoji) : sinon Java dessine un carré vide.
     * On parcourt les « code points » et pas les char : un emoji occupe 2 char en Java (paire de substitution).
     */
    static String keepDisplayable(String text, Font font) {
        StringBuilder sb = new StringBuilder();
        text.codePoints().filter(font::canDisplay).forEach(sb::appendCodePoint);
        return sb.toString().strip();
    }
}
