package fr.constant.generique.ui;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;

import java.util.Locale;
import java.util.function.DoubleConsumer;

/**
 * Frise de la vidéo : toute la durée en gris, la partie où passe le générique en couleur d'accent, et un curseur
 * (la tête de lecture) à l'instant affiché dans l'aperçu. Cliquer ou glisser dessus choisit l'instant de l'aperçu.
 *
 * <pre>
 *  0 s ┌──────────────────────────┬█████████████████┐ 20,6 s
 *      │       vidéo seule        │    générique     │
 *      └──────────────────────────┴───────┃─────────┘
 *                                       aperçu
 * </pre>
 *
 * <p>Composant « fait main » : une Region qui place elle-même ses enfants dans {@link #layoutChildren()}. Les
 * couleurs viennent des variables CSS d'AtlantaFX (-color-…), donc elles suivent le thème clair/sombre.</p>
 */
public class Timeline extends Region {

    private static final double BAR_HEIGHT = 14;
    private static final double LABEL_HEIGHT = 18;

    /** Durée de la vidéo, début et fin du générique, instant de l'aperçu (secondes). */
    private final DoubleProperty duration = new SimpleDoubleProperty(0);
    private final DoubleProperty creditsStart = new SimpleDoubleProperty(0);
    private final DoubleProperty creditsEnd = new SimpleDoubleProperty(0);
    private final DoubleProperty time = new SimpleDoubleProperty(0);

    private final Region bar = new Region();
    private final Region credits = new Region();
    private final Region head = new Region();
    private final Label startLabel = new Label("0 s");
    private final Label endLabel = new Label();
    private final Label creditsLabel = new Label();
    private DoubleConsumer onSeek = t -> { };

    public Timeline() {
        bar.setStyle("-fx-background-color: -color-bg-subtle; -fx-background-radius: 7;"
                + " -fx-border-color: -color-border-default; -fx-border-radius: 7;");
        credits.setStyle("-fx-background-color: -color-accent-emphasis; -fx-background-radius: 7;");
        head.setStyle("-fx-background-color: -color-fg-default; -fx-background-radius: 2;");
        for (Label l : new Label[]{startLabel, endLabel, creditsLabel}) {
            l.getStyleClass().add("text-small");
            l.getStyleClass().add("text-muted");
        }
        getChildren().addAll(bar, credits, head, startLabel, endLabel, creditsLabel);
        setMinHeight(BAR_HEIGHT + LABEL_HEIGHT + 8);
        setPrefHeight(BAR_HEIGHT + LABEL_HEIGHT + 8);
        // Toute modification d'une des valeurs redemande une mise en page (donc un redessin).
        for (DoubleProperty p : new DoubleProperty[]{duration, creditsStart, creditsEnd, time}) {
            p.addListener((obs, old, v) -> requestLayout());
        }
        // Clic ou glissé : on convertit l'abscisse de la souris en temps.
        setOnMousePressed(this::seek);
        setOnMouseDragged(this::seek);
        setStyle("-fx-cursor: hand;");
    }

    private void seek(MouseEvent e) {
        if (duration.get() <= 0) {
            return;
        }
        double ratio = Math.max(0, Math.min(1, e.getX() / getWidth()));
        onSeek.accept(ratio * duration.get());
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double d = duration.get();
        bar.resizeRelocate(0, 0, w, BAR_HEIGHT);
        if (d <= 0) {
            credits.setVisible(false);
            head.setVisible(false);
            endLabel.setText("");
            creditsLabel.setText("");
            return;
        }
        // Règle de trois : un instant t est à t / d de la largeur.
        double x0 = w * creditsStart.get() / d;
        double x1 = w * Math.min(d, creditsEnd.get()) / d;
        credits.setVisible(true);
        credits.resizeRelocate(x0, 0, Math.max(4, x1 - x0), BAR_HEIGHT);
        head.setVisible(true);
        double xh = w * Math.max(0, Math.min(d, time.get())) / d;
        head.resizeRelocate(xh - 1.5, -4, 3, BAR_HEIGHT + 8);

        endLabel.setText(format(d));
        creditsLabel.setText("générique " + format(creditsStart.get()) + " → " + format(creditsEnd.get()));
        double y = BAR_HEIGHT + 6;
        layoutInArea(startLabel, 0, y, 60, LABEL_HEIGHT, 0, javafx.geometry.HPos.LEFT, javafx.geometry.VPos.TOP);
        layoutInArea(endLabel, w - 80, y, 80, LABEL_HEIGHT, 0, javafx.geometry.HPos.RIGHT, javafx.geometry.VPos.TOP);
        double cw = creditsLabel.prefWidth(-1);
        double cx = Math.max(60, Math.min(w - 80 - cw, (x0 + x1) / 2 - cw / 2)); // centré sous la zone, sans déborder
        layoutInArea(creditsLabel, cx, y, cw, LABEL_HEIGHT, 0, javafx.geometry.HPos.LEFT, javafx.geometry.VPos.TOP);
    }

    static String format(double seconds) {
        return String.format(Locale.FRANCE, "%.1f s", seconds);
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
}
