package fr.constant.generique.render;

import fr.constant.generique.OpenCvLoader;
import fr.constant.generique.model.CreditLine;
import fr.constant.generique.model.CreditsText;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opencv.core.CvType;
import org.opencv.core.Mat;

import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Étape 05 : rendu du texte et conversion vers OpenCV. */
class TextRendererTest {

    @BeforeAll
    static void loadOpenCv() {
        OpenCvLoader.load();
    }

    private static final CreditsText CREDITS = new CreditsText(List.of(
            new CreditLine("Réalisation", true),
            new CreditLine("Élodie", false),
            new CreditLine("", false),
            new CreditLine("Fin", false)));

    @Test
    void imageALaLargeurDeLaVideoEtUnCentreParLigneDeTexte() {
        RenderedCredits r = new TextRenderer("SansSerif", 40, Color.YELLOW, 640).render(CREDITS);
        assertEquals(640, r.image().getWidth());
        assertTrue(r.height() > 4 * 40, "4 lignes de 40 px au moins");
        assertEquals(3, r.lineCenterY().size(), "la ligne vide n'a pas de centre");
        // les centres sont dans l'ordre, de haut en bas
        assertTrue(r.lineCenterY().get(0) < r.lineCenterY().get(1));
        assertTrue(r.lineCenterY().get(1) < r.lineCenterY().get(2));
    }

    @Test
    void fondTransparentEtTexteOpaque() {
        BufferedImage img = new TextRenderer("SansSerif", 40, Color.YELLOW, 640).render(CREDITS).image();
        assertEquals(0, img.getRGB(0, 0) >>> 24, "coin haut-gauche transparent");
        boolean opaque = false;
        for (int y = 0; y < img.getHeight() && !opaque; y++) {
            for (int x = 0; x < img.getWidth() && !opaque; x++) {
                opaque = (img.getRGB(x, y) >>> 24) == 255;
            }
        }
        assertTrue(opaque, "au moins un pixel de lettre totalement opaque");
    }

    @Test
    void ligneTropLongueNeDepassePasLesMarges() {
        CreditsText longue = new CreditsText(List.of(new CreditLine("x".repeat(300), false)));
        BufferedImage img = new TextRenderer("SansSerif", 40, Color.WHITE, 400).render(longue).image();
        int marge = (int) (400 * TextRenderer.SIDE_MARGIN) - 2;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < marge; x++) {
                assertEquals(0, img.getRGB(x, y) >>> 24, "pixel dessiné dans la marge gauche en x=" + x);
            }
        }
    }

    @Test
    void caracteresNonAffichablesRetires() {
        Font f = new Font("SansSerif", Font.PLAIN, 20);
        String s = TextRenderer.keepDisplayable("Fin 􏿿", f); // code point privé, jamais affichable
        assertEquals("Fin", s);
    }

    @Test
    void conversionAbgrVersBgra() {
        BufferedImage img = new BufferedImage(2, 1, BufferedImage.TYPE_4BYTE_ABGR);
        img.setRGB(0, 0, new Color(10, 20, 30, 200).getRGB()); // R=10 G=20 B=30 A=200
        Mat m = ImageConverter.toMat(img);
        assertEquals(CvType.CV_8UC4, m.type());
        byte[] px = new byte[4];
        m.get(0, 0, px);
        assertArrayEquals(new byte[]{30, 20, 10, (byte) 200}, px, "ordre OpenCV : B, G, R, A");
        m.get(0, 1, px);
        assertArrayEquals(new byte[]{0, 0, 0, 0}, px, "pixel non dessiné = transparent");
        m.release();
    }

    @Test
    void phraseTropLongueRevientALaLigneSansPerdreSonCentre() {
        String phrase = "Ligne très très très très très longue qui ne tient pas sur la largeur de l'image";
        CreditsText t = new CreditsText(List.of(new CreditLine(phrase, false), new CreditLine("Fin", false)));
        RenderedCredits court = new TextRenderer("SansSerif", 40, Color.WHITE, 2000).render(t);
        RenderedCredits etroit = new TextRenderer("SansSerif", 40, Color.WHITE, 500).render(t);
        assertTrue(etroit.height() > court.height() + 40, "la phrase doit occuper plusieurs lignes");
        assertEquals(2, etroit.lineCenterY().size(), "toujours un centre par ligne du fichier");
    }
}
