package fr.constant.generique.ui;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;

import java.util.Locale;
import java.util.function.DoubleConsumer;

/**
 * Frise multipiste, comme dans un logiciel de montage :
 *
 * <pre>
 *              0 s    5 s    10 s   15 s   20 s      ← règle graduée
 *  Vidéo     [▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣]     ← images de la vidéo (« filmstrip »)
 *  Générique              [ Générique ━━━━━━━━━━ ]  ← la partie où le texte défile (couleur d'accent)
 *  Voix                   [ Narration ━━━━━━━━━━ ]   ← seulement si la narration est activée
 *                                  ┃                 ← tête de lecture = instant de l'aperçu
 * </pre>
 *
 * Cliquer ou glisser sur la frise choisit l'instant de l'aperçu. Composant « fait main » : une Region qui place
 * elle-même ses rectangles dans {@link #layoutChildren()} (règle de trois temps → pixels). Les couleurs viennent
 * des classes CSS (tl-…) de generique.css, donc elles suivent le thème clair/sombre.
 */
public class Timeline extends Region {

    private static final double LABEL_W = 78;   // colonne des noms de pistes
    private static final double RULER_H = 20;   // hauteur de la règle
    private static final double TRACK_H = 24;
    /** La piste vidéo est plus haute : elle montre des images de la vidéo, comme dans un logiciel de montage. */
    private static final double VIDEO_H = 44;
    private static final double GAP = 6;

    private final DoubleProperty duration = new SimpleDoubleProperty(0);
    private final DoubleProperty creditsStart = new SimpleDoubleProperty(0);
    private final DoubleProperty creditsEnd = new SimpleDoubleProperty(0);
    private final DoubleProperty time = new SimpleDoubleProperty(0);
    private final BooleanProperty voice = new SimpleBooleanProperty(false);
    private final StringProperty videoName = new SimpleStringProperty("");

    private final Label videoLabel = styled(new Label("Vidéo"), "tl-track-label");
    private final Label creditsLabel = styled(new Label("Générique"), "tl-track-label");
    private final Label voiceLabel = styled(new Label("Voix"), "tl-track-label");
    private final Region videoBg = styled(new Region(), "tl-track-bg");
    private final Region creditsBg = styled(new Region(), "tl-track-bg");
    private final Region voiceBg = styled(new Region(), "tl-track-bg");
    private final Region videoClip = styled(new Region(), "tl-video");
    private final Region creditsClip = styled(new Region(), "tl-credits");
    private final Region voiceClip = styled(new Region(), "tl-voice");
    private final Label videoText = styled(new Label(), "tl-clip-label");
    private final Label creditsText = styled(new Label(), "tl-clip-label");
    private final Label voiceText = styled(new Label("Narration"), "tl-clip-label");
    /** Graduations de la règle, recréées quand la largeur ou la durée change. */
    private final Pane ticks = new Pane();
    /** Images de la vidéo, répétées sur toute la piste (voir layoutStrip). */
    private final Pane strip = new Pane();
    private final javafx.scene.shape.Rectangle stripClip = new javafx.scene.shape.Rectangle();
    private java.util.List<javafx.scene.image.Image> frames = java.util.List.of();
    private final Region playhead = styled(new Region(), "tl-playhead");
    private final Region knob = styled(new Region(), "tl-head-knob");
    private DoubleConsumer onSeek = t -> { };

    public Timeline() {
        getChildren().addAll(ticks, videoLabel, creditsLabel, voiceLabel, videoBg, creditsBg, voiceBg,
                videoClip, strip, creditsClip, voiceClip, videoText, creditsText, voiceText, playhead, knob);
        ticks.setMouseTransparent(true);
        strip.setMouseTransparent(true);
        strip.setClip(stripClip);
        strip.getStyleClass().add("tl-strip");
        videoText.textProperty().bind(videoName);
        // Toute modification d'une valeur redemande une mise en page (donc un redessin).
        for (DoubleProperty p : new DoubleProperty[]{creditsStart, creditsEnd, time}) {
            p.addListener((obs, old, v) -> requestLayout());
        }
        duration.addListener((obs, old, v) -> rebuildTicks());
        widthProperty().addListener((obs, old, v) -> rebuildTicks());
        voice.addListener((obs, old, v) -> requestParentLayout()); // une piste de plus : la hauteur change
        // Clic ou glissé : on convertit l'abscisse de la souris en temps.
        setOnMousePressed(this::seek);
        setOnMouseDragged(this::seek);
        setStyle("-fx-cursor: hand;");
    }

    private void seek(MouseEvent e) {
        double width = getWidth() - LABEL_W;
        if (duration.get() <= 0 || width <= 0) {
            return;
        }
        double ratio = Math.max(0, Math.min(1, (e.getX() - LABEL_W) / width));
        onSeek.accept(ratio * duration.get());
    }

    @Override
    protected double computePrefHeight(double width) {
        return rowY(voice.get() ? 3 : 2);
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected void layoutChildren() {
        double x0 = LABEL_W;
        double w = Math.max(1, getWidth() - LABEL_W);
        double d = duration.get();
        ticks.resizeRelocate(x0, 0, w, RULER_H);

        // Les pistes, de haut en bas.
        Label[] labels = {videoLabel, creditsLabel, voiceLabel};
        Region[] backgrounds = {videoBg, creditsBg, voiceBg};
        for (int i = 0; i < 3; i++) {
            boolean shown = i < 2 || voice.get();
            labels[i].setVisible(shown);
            backgrounds[i].setVisible(shown);
            double y = rowY(i);
            layoutInArea(labels[i], 0, y, LABEL_W, rowH(i), 0, HPos.LEFT, VPos.CENTER);
            backgrounds[i].resizeRelocate(x0, y, w, rowH(i));
        }

        boolean ready = d > 0;
        for (Region r : new Region[]{videoClip, creditsClip, playhead, knob, videoText, creditsText, strip}) {
            r.setVisible(ready);
        }
        voiceClip.setVisible(ready && voice.get());
        voiceText.setVisible(ready && voice.get());
        if (!ready) {
            return;
        }
        // Règle de trois : un instant t est à t / d de la largeur de la piste.
        double xs = x0 + w * creditsStart.get() / d;
        double xe = x0 + w * Math.min(d, creditsEnd.get()) / d;
        place(videoClip, videoText, x0, x0 + w, rowY(0), VIDEO_H);
        layoutStrip(x0, w);
        videoText.setVisible(frames.isEmpty()); // le nom ne sert plus quand on voit les images
        creditsText.setText("Générique");
        place(creditsClip, creditsText, xs, xe, rowY(1), TRACK_H);
        place(voiceClip, voiceText, xs, xe, rowY(2), TRACK_H);

        double xh = x0 + w * Math.max(0, Math.min(d, time.get())) / d;
        double bottom = rowY(voice.get() ? 3 : 2) - GAP;
        playhead.resizeRelocate(Math.round(xh) - 1, 6, 2, bottom - 6);
        knob.resizeRelocate(Math.round(xh) - 5, 2, 10, 10);
    }

    private static double rowH(int row) {
        return row == 0 ? VIDEO_H : TRACK_H;
    }

    /** Haut de la piste n° row (0 = vidéo) : règle + hauteurs des pistes au-dessus. */
    private static double rowY(int row) {
        double y = RULER_H;
        for (int i = 0; i < row; i++) {
            y += rowH(i) + GAP;
        }
        return y;
    }

    /** Un « clip » de xStart à xEnd sur la piste, avec son nom dedans s'il y a la place. */
    private void place(Region clip, Label text, double xStart, double xEnd, double y, double h) {
        double width = Math.max(4, xEnd - xStart);
        clip.resizeRelocate(xStart, y, width, h);
        text.setVisible(clip.isVisible() && width > 48);
        layoutInArea(text, xStart + 8, y, Math.max(0, width - 16), h, 0, HPos.LEFT, VPos.CENTER);
    }

    /**
     * Remplit la piste vidéo d'images, de gauche à droite. On a N images régulièrement espacées dans la vidéo ;
     * la case n° i (sur « slots » cases) montre l'image n° i × N / slots : la bonne image pour cet endroit de la
     * piste, quelle que soit la largeur de la frise.
     */
    private void layoutStrip(double x0, double w) {
        strip.setVisible(!frames.isEmpty());
        if (frames.isEmpty()) {
            return;
        }
        double ratio = frames.get(0).getWidth() / frames.get(0).getHeight();
        double tileW = VIDEO_H * ratio;
        int slots = Math.max(1, (int) Math.ceil(w / tileW));
        if (strip.getChildren().size() != slots) {
            strip.getChildren().clear();
            for (int i = 0; i < slots; i++) {
                javafx.scene.image.ImageView v = new javafx.scene.image.ImageView();
                v.setFitHeight(VIDEO_H);
                v.setPreserveRatio(true);
                strip.getChildren().add(v);
            }
        }
        for (int i = 0; i < slots; i++) {
            javafx.scene.image.ImageView v = (javafx.scene.image.ImageView) strip.getChildren().get(i);
            v.setImage(frames.get(Math.min(frames.size() - 1, i * frames.size() / slots)));
            v.relocate(i * tileW, 0);
        }
        strip.resizeRelocate(x0, rowY(0), w, VIDEO_H);
        stripClip.setWidth(w); // les images qui dépassent à droite sont coupées
        stripClip.setHeight(VIDEO_H);
        stripClip.setArcWidth(8);
        stripClip.setArcHeight(8);
    }

    /** Images de la vidéo (calculées par Thumbnails dans une Task). Liste vide = piste grise avec le nom. */
    public void setFrames(java.util.List<javafx.scene.image.Image> frames) {
        this.frames = frames == null ? java.util.List.of() : frames;
        strip.getChildren().clear();
        requestLayout();
    }

    /**
     * Graduations : on choisit un pas (0,5 s, 1 s, 2 s, 5 s…) qui laisse au moins 56 px entre deux étiquettes,
     * pour que la règle reste lisible quelle que soit la durée de la vidéo et la largeur de la fenêtre.
     */
    private void rebuildTicks() {
        ticks.getChildren().clear();
        double d = duration.get();
        double w = getWidth() - LABEL_W;
        if (d <= 0 || w <= 0) {
            requestLayout();
            return;
        }
        double step = 60;
        for (double s : new double[]{0.5, 1, 2, 5, 10, 15, 30, 60}) {
            if (w * s / d >= 56) {
                step = s;
                break;
            }
        }
        for (double t = 0; t <= d + 1e-9; t += step) {
            double x = Math.round(w * t / d);
            Region tick = styled(new Region(), "tl-tick");
            tick.setPrefSize(1, 6);
            tick.relocate(x, RULER_H - 7);
            ticks.getChildren().add(tick);
            if (x + 34 < w) { // pas d'étiquette coupée au bord droit
                Label label = styled(new Label(step < 1 ? format(t) : String.format("%.0f s", t)), "tl-tick-label");
                label.relocate(x + 3, 0);
                ticks.getChildren().add(label);
            }
        }
        requestLayout();
    }

    static String format(double seconds) {
        return String.format(Locale.FRANCE, "%.1f s", seconds);
    }

    private static <T extends Region> T styled(T node, String styleClass) {
        node.getStyleClass().add(styleClass);
        return node;
    }

    public void setOnSeek(DoubleConsumer onSeek) {
        this.onSeek = onSeek;
    }

    public DoubleProperty durationProperty() {
        return duration;
    }

    public DoubleProperty creditsStartProperty() {
        return creditsStart;
    }

    public DoubleProperty creditsEndProperty() {
        return creditsEnd;
    }

    public DoubleProperty timeProperty() {
        return time;
    }

    public BooleanProperty voiceProperty() {
        return voice;
    }

    public StringProperty videoNameProperty() {
        return videoName;
    }
}
