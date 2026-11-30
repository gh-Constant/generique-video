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

    private final RenderedCredits rendered;
    private final Mat layer;
    private final ScrollCalculator scroll;
    /** Étape 07 : null en mode droit. */
    private final PerspectiveWarper warper;
    /** Étape 07 : calque de la taille de l'image, réutilisé à chaque image (null en mode droit). */
    private final Mat viewport;

    public CreditsOverlay(RenderSettings settings, VideoInfo video, CreditsText credits) {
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
