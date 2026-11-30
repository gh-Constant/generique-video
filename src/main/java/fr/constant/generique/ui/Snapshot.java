package fr.constant.generique.ui;

import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Capture d'écran d'une scène JavaFX en PNG (utilisé pour les images de la documentation). */
final class Snapshot {

    private Snapshot() {
    }

    /** À appeler sur le thread JavaFX. */
    static void save(Scene scene, Path png) throws IOException {
        WritableImage fx = scene.snapshot(null);
        int w = (int) fx.getWidth();
        int h = (int) fx.getHeight();
        // Conversion pixel par pixel JavaFX → AWT (évite la dépendance javafx-swing pour une seule méthode).
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader reader = fx.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        Files.createDirectories(png.toAbsolutePath().getParent());
        ImageIO.write(img, "png", png.toFile());
    }
}
