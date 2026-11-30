package fr.constant.generique.render;

/**
 * Calcule la position verticale du générique en fonction du temps (étape 04). Classe 100 % Java pur :
 * aucune dépendance à OpenCV ni JavaFX, donc très facile à tester (voir ScrollCalculatorTest).
 *
 * <p>Convention : {@code offsetY(t)} = ordonnée (en pixels, dans le repère de l'image vidéo) du HAUT du
 * bloc de texte. Repère image : y = 0 en HAUT, y augmente vers le BAS. Le texte monte, donc y diminue.</p>
 * <ul>
 *   <li>au début du générique, le texte est juste sous l'image : offsetY = hauteur de l'image ;</li>
 *   <li>à la fin, son bas vient de sortir par le haut : offsetY = −hauteur du texte.</li>
 * </ul>
 *
 * <p>C'est un mouvement rectiligne uniforme : {@code offsetY(t) = H − v × (t − tStart)}.</p>
 */
public class ScrollCalculator {

    private final int frameHeight;
    private final int textHeight;
    private final double speedPxPerSec;
    private final double videoDuration;

    /**
     * @param frameHeight   hauteur de l'image vidéo (px), &gt; 0
     * @param textHeight    hauteur totale du bloc de texte rendu (px), &gt; 0
     * @param speedPxPerSec vitesse de défilement (px/s), &gt; 0
     * @param videoDuration durée de la vidéo (s), ≥ 0
     * @throws IllegalArgumentException si un paramètre est invalide (erreur de programmation, pas de l'utilisateur :
     *                                  l'IHM ne doit jamais permettre ces valeurs)
     */
    public ScrollCalculator(int frameHeight, int textHeight, double speedPxPerSec, double videoDuration) {
        // 04.1 — on refuse tout de suite les valeurs absurdes : une vitesse nulle donnerait une division par 0
        // (durée infinie), une vitesse négative ferait descendre le texte. Mieux vaut échouer ici, avec un message
        // clair, que produire une vidéo fausse sans comprendre pourquoi.
        // « !(x > 0) » plutôt que « x <= 0 » : attrape aussi NaN (Not a Number), pour qui toute comparaison est fausse.
        if (frameHeight <= 0 || textHeight <= 0) {
            throw new IllegalArgumentException("Hauteurs invalides : image=" + frameHeight + ", texte=" + textHeight);
        }
        if (!(speedPxPerSec > 0) || Double.isInfinite(speedPxPerSec)) {
            throw new IllegalArgumentException("La vitesse doit être > 0 px/s : " + speedPxPerSec);
        }
        if (!(videoDuration >= 0) || Double.isInfinite(videoDuration)) {
            throw new IllegalArgumentException("Durée de vidéo invalide : " + videoDuration);
        }
        this.frameHeight = frameHeight;
        this.textHeight = textHeight;
        this.speedPxPerSec = speedPxPerSec;
        this.videoDuration = videoDuration;
    }

    /**
     * 04.2 — Convertit une vitesse en « % de la hauteur d'image par seconde » en px/s.
     * Exemple : 10 %/s sur une image de 720 px = 72 px/s. Avantage du % : même rendu visuel quelle que soit
     * la résolution (le texte traverse l'écran dans le même temps en 360p et en 1080p).
     */
    public static double percentToPxPerSec(double percentPerSec, int frameHeight) {
        return percentPerSec / 100.0 * frameHeight;
    }

    /**
     * 04.3 — Durée nécessaire pour que tout le texte traverse l'écran (s).
     * Distance = H (le HAUT du texte va du bas de l'image jusqu'au haut)
     * + hauteur du texte (puis le BAS du texte doit sortir à son tour). Temps = distance / vitesse.
     */
    public double scrollDuration() {
        return (frameHeight + textHeight) / speedPxPerSec;
    }

    /**
     * 04.4 — Instant (s) où le générique commence, pour qu'il se termine pile à la fin de la vidéo.
     * Si la vidéo est trop courte, renvoie 0 (le générique sera coupé : prévenir l'utilisateur).
     */
    public double startTime() {
        // Math.max(0, …) : on ne peut pas commencer avant le début de la vidéo.
        return Math.max(0.0, videoDuration - scrollDuration());
    }

    /** 04.4 — Vrai si le générique est trop long pour la vidéo à cette vitesse : sa fin ne sera pas visible. */
    public boolean isTruncated() {
        return scrollDuration() > videoDuration;
    }

    /**
     * Vitesse minimale (px/s) pour que tout le générique passe pendant la vidéo.
     * Sert au message d'avertissement : « augmentez la vitesse à au moins X px/s » (étape 10).
     */
    public double minimumSpeed() {
        return videoDuration > 0 ? (frameHeight + textHeight) / videoDuration : Double.POSITIVE_INFINITY;
    }

    /** 04.5 — Ordonnée du haut du texte à l'instant t (s). Avant startTime : texte sous l'image. */
    public double offsetY(double t) {
        if (t < startTime()) {
            // Pas encore commencé : le texte attend juste sous le bord bas (invisible).
            return frameHeight;
        }
        // Mouvement uniforme : on part de H et on retire la distance parcourue depuis le départ.
        return frameHeight - speedPxPerSec * (t - startTime());
    }

    /**
     * 04.6 — Vrai si au moins un pixel du texte est dans l'image à l'instant t.
     * Le texte occupe les lignes [top, top + hTexte[ ; l'image les lignes [0, H[.
     * Deux intervalles [a, b[ et [c, d[ se chevauchent si a &lt; d ET c &lt; b.
     */
    public boolean isVisible(double t) {
        double top = offsetY(t);
        double bottom = top + textHeight;
        return top < frameHeight && bottom > 0;
    }

    /**
     * Fonction inverse : instant (s) où le point situé à {@code yInText} pixels du haut du texte
     * passe à l'ordonnée {@code yOnScreen} de l'écran. Sert à synchroniser la voix IA (étape 12).
     *
     * <p>On résout offsetY(t) + yInText = yOnScreen, c'est-à-dire
     * H − v·(t − tStart) + yInText = yOnScreen  ⇔  t = tStart + (H − yOnScreen + yInText) / v.</p>
     */
    public double timeWhenAt(double yInText, double yOnScreen) {
        return startTime() + (frameHeight - yOnScreen + yInText) / speedPxPerSec;
    }

    public int frameHeight() {
        return frameHeight;
    }

    public int textHeight() {
        return textHeight;
    }

    public double speedPxPerSec() {
        return speedPxPerSec;
    }

    public double videoDuration() {
        return videoDuration;
    }
}
