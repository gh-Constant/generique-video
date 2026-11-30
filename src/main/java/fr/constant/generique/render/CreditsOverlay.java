package fr.constant.generique.render;

import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.CreditsText;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
import org.opencv.core.Mat;
import org.opencv.core.Scalar;

/**
 * Tout ce qui sert à incruster le générique, préparé UNE fois avant la boucle (étape 06) :
 * le texte rendu, son calque OpenCV et le calcul du défilement. Ensuite, {@link #apply} est appelé
 * pour chaque image de la vidéo.
 *
 * <p>Implémente AutoCloseable : on l'utilise dans un try-with-resources, et close() libère les Mat
 * (mémoire native). C'est plus sûr qu'un try/finally écrit à la main.</p>
 */
public class CreditsOverlay implements AutoCloseable {

    /** 11.3 — luminosité de la vidéo une fois assombrie (0,5 = moitié). */
    static final double DARKEN_TO = 0.5;
    /** 11.3 — durée du fondu vers le sombre, qui se termine quand le générique commence (s). */
    static final double DARKEN_SECONDS = 1.5;

    private final RenderedCredits rendered;
    private final Mat layer;
    private final ScrollCalculator scroll;
    private final boolean darkenVideo;
    /** Étape 07 : null en mode droit. */
    private final PerspectiveWarper warper;
    /** Étape 07 : calque de la taille de l'image, réutilisé à chaque image (null en mode droit). */
    private final Mat viewport;

    public CreditsOverlay(RenderSettings settings, VideoInfo video, CreditsText credits) {
        this.darkenVideo = settings.darkenVideo();
        // 1. Le texte en image (Java2D), aussi large que la vidéo.
        this.rendered = new TextRenderer(settings.fontFamily(), settings.fontSize(), settings.textColor(),
                video.width()).render(credits);
        // 2. Converti une fois pour toutes en Mat BGRA (OpenCV).
        this.layer = ImageConverter.toMat(rendered.image());
        // 3. La trajectoire, qui dépend de la hauteur RÉELLE du texte rendu.
        this.scroll = new ScrollCalculator(video.height(), layer.rows(), settings.speedPxPerSec(),
                video.durationSeconds());
        // 4. Étape 07 — en perspective, la matrice de déformation est calculée ici, une seule fois.
        if (settings.mode() == CreditsMode.PERSPECTIVE) {
            this.warper = new PerspectiveWarper(video.width(), video.height(),
                    settings.topWidthRatio(), settings.fadeRatio());
            this.viewport = warper.newViewport();
        } else {
            this.warper = null;
            this.viewport = null;
        }
    }

    /** Incruste le générique dans l'image {@code frameBgr} (modifiée sur place) à l'instant {@code t} (s). */
    public void apply(Mat frameBgr, double t) {
        // 11.3 — d'abord assombrir la VIDÉO (avant d'incruster, sinon on assombrirait aussi le texte).
        if (darkenVideo) {
            double factor = darkenFactor(t);
            if (factor < 1) {
                // convertTo(dst, type, alpha, beta) : chaque pixel devient alpha × pixel + beta (-1 = même type).
                frameBgr.convertTo(frameBgr, -1, factor, 0);
            }
        }
        // La grande majorité des images (avant le générique) ressort ici sans aucun calcul.
        if (!scroll.isVisible(t)) {
            return;
        }
        // On arrondit au pixel au dernier moment : les calculs restent en double jusque-là.
        int offsetY = (int) Math.round(scroll.offsetY(t));
        if (warper == null) {
            // Mode droit (étape 06) : mélange direct de la bande visible.
            Compositor.overlayAt(frameBgr, layer, offsetY);
        } else {
            // Mode perspective (étape 07) : 1) vider le calque écran, 2) y copier la bande visible,
            // 3) le déformer en trapèze (+ fondu), 4) le mélanger à l'image entière.
            viewport.setTo(new Scalar(0, 0, 0, 0));
            Compositor.copyAt(viewport, layer, offsetY);
            Compositor.blend(frameBgr, warper.warp(viewport));
        }
    }

    /**
     * 11.3 — Facteur de luminosité à l'instant t : 1 avant le fondu, puis descente linéaire jusqu'à DARKEN_TO
     * au moment où le générique commence, et on reste sombre jusqu'à la fin.
     */
    double darkenFactor(double t) {
        double fadeStart = scroll.startTime() - DARKEN_SECONDS;
        double progress = Math.min(1, Math.max(0, (t - fadeStart) / DARKEN_SECONDS)); // borné à [0, 1]
        return 1 - (1 - DARKEN_TO) * progress;
    }

    public ScrollCalculator scroll() {
        return scroll;
    }

    public RenderedCredits rendered() {
        return rendered;
    }

    @Override
    public void close() {
        layer.release();
        if (warper != null) {
            warper.close();
            viewport.release();
        }
    }
}
