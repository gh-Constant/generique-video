package fr.constant.generique.ui;

import fr.constant.generique.render.ImageConverter;
import javafx.scene.image.Image;
import org.opencv.core.Mat;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Vignettes d'une vidéo, comme dans le panneau « Projet » d'After Effects ou la piste vidéo d'un logiciel de
 * montage : une image « affiche » pour la carte de la vidéo, et une bande d'images régulièrement espacées
 * (« filmstrip ») pour la frise.
 *
 * <p>À appeler HORS du thread JavaFX (lire une vidéo prend du temps) : MainView le fait dans une Task. Les images
 * JavaFX produites peuvent ensuite être affichées sur le thread JavaFX.</p>
 */
final class Thumbnails {

    /** Ce qu'on calcule en une seule ouverture de la vidéo. */
    record Set(Image poster, List<Image> strip) {
    }

    private Thumbnails() {
    }

    /**
     * @param posterWidth largeur de l'affiche (px)
     * @param stripCount  nombre d'images de la bande
     * @param stripHeight hauteur des images de la bande (px)
     */
    static Set of(Path video, int posterWidth, int stripCount, int stripHeight) {
        VideoCapture capture = new VideoCapture(video.toString());
        try {
            if (!capture.isOpened()) {
                return new Set(null, List.of());
            }
            double frames = capture.get(Videoio.CAP_PROP_FRAME_COUNT);
            // L'affiche est prise au tiers de la vidéo : la toute première image est souvent noire (fondu).
            Image poster = frameAt(capture, frames * 0.33, posterWidth, -1);
            List<Image> strip = new ArrayList<>();
            for (int i = 0; i < stripCount; i++) {
                // Milieu de chaque tranche : (i + 0,5) / n de la vidéo.
                Image img = frameAt(capture, frames * (i + 0.5) / stripCount, -1, stripHeight);
                if (img != null) {
                    strip.add(img);
                }
            }
            return new Set(poster, strip);
        } finally {
            capture.release(); // ferme le fichier (ressource native)
        }
    }

    /** Une image réduite à la largeur OU à la hauteur demandée (l'autre côté suit les proportions). */
    private static Image frameAt(VideoCapture capture, double frameIndex, int width, int height) {
        // Aller directement à l'image voulue (plus rapide que tout lire). Sur certains fichiers le placement est
        // approximatif : pour une vignette, ce n'est pas grave.
        capture.set(Videoio.CAP_PROP_POS_FRAMES, Math.max(0, Math.floor(frameIndex)));
        Mat frame = new Mat();
        Mat small = new Mat();
        try {
            if (!capture.read(frame) || frame.empty()) {
                return null;
            }
            double ratio = (double) frame.width() / frame.height();
            int w = width > 0 ? width : (int) Math.round(height * ratio);
            int h = height > 0 ? height : (int) Math.round(width / ratio);
            // INTER_AREA : le meilleur filtre pour RÉDUIRE une image (moyenne des pixels, pas d'effet d'escalier).
            Imgproc.resize(frame, small, new Size(w, h), 0, 0, Imgproc.INTER_AREA);
            return ImageConverter.toFxImage(small);
        } finally {
            frame.release();
            small.release();
        }
    }
}
