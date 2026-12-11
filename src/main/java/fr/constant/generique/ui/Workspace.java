package fr.constant.generique.ui;

import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.input.MouseEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * L'espace de travail : où sont les panneaux, et quelle taille ils ont. Comme dans les logiciels de création,
 * l'utilisateur peut les redimensionner (en tirant les séparations), les fermer et les rouvrir (menu Fenêtre),
 * replier la frise. Tout est mémorisé d'un lancement à l'autre.
 *
 * <pre>
 *  horizontal : [ Médias | vertical | Réglages ]
 *  vertical   :          [ onglets ]
 *                        [ Frise   ]
 * </pre>
 *
 * <p>Deux {@link SplitPane} imbriqués font tout le travail (séparations déplaçables). On retire simplement un
 * panneau fermé de la liste des éléments du SplitPane, et on le remet quand on le rouvre.</p>
 *
 * <p>Piège : un SplitPane place ses séparations en FRACTIONS de sa taille (0,2 = 20 %), mais on veut garder des
 * tailles en PIXELS (un panneau de 250 px doit rester de 250 px si la fenêtre grandit : c'est l'aperçu qui doit
 * grandir). Donc :</p>
 * <ul>
 *   <li>on mémorise des pixels (Preferences) quand l'UTILISATEUR lâche une séparation qu'il a tirée ;</li>
 *   <li>à chaque changement de taille de la fenêtre, on recalcule les fractions à partir de ces pixels.</li>
 * </ul>
 * <p>Second piège rencontré : appeler setDividerPositions PENDANT la mise en page (depuis un écouteur de taille)
 * ne « tient » pas toujours, le SplitPane la refait derrière. On repousse donc l'appel avec Platform.runLater,
 * juste après la mise en page en cours.</p>
 */
final class Workspace {

    static final double MEDIA_WIDTH = 250;
    static final double SETTINGS_WIDTH = 310;
    static final double TIMELINE_HEIGHT = 190;

    private static final Preferences PREFS = Preferences.userNodeForPackage(Workspace.class).node("espace");

    final DockPanel media;
    final DockPanel settings;
    final DockPanel timeline;
    private final Node center;
    private final SplitPane horizontal = new SplitPane();
    private final SplitPane vertical = new SplitPane();

    Workspace(DockPanel media, Node center, DockPanel timeline, DockPanel settings) {
        this.media = media;
        this.center = center;
        this.timeline = timeline;
        this.settings = settings;
        vertical.setOrientation(Orientation.VERTICAL);
        horizontal.getStyleClass().add("workspace");
        vertical.getStyleClass().add("workspace");
        for (DockPanel p : List.of(media, settings, timeline)) {
            p.shownProperty().set(PREFS.getBoolean(key(p) + ".visible", true));
            p.shownProperty().addListener((obs, old, v) -> {
                PREFS.putBoolean(key(p) + ".visible", v);
                refresh();
            });
        }
        timeline.collapsedProperty().set(PREFS.getBoolean("frise.repliee", false));
        timeline.collapsedProperty().addListener((obs, old, c) -> {
            PREFS.putBoolean("frise.repliee", c);
            placeLater(); // dépliée : on lui redonne sa hauteur d'avant
        });
        // La fenêtre change de taille : les panneaux gardent leurs pixels, l'aperçu prend la différence.
        horizontal.widthProperty().addListener((obs, old, w) -> placeLater());
        vertical.heightProperty().addListener((obs, old, h) -> placeLater());
        // Le SplitPane déplace AUSSI ses séparations tout seul (fenêtre redimensionnée…) : écouter les positions
        // mémoriserait ces tailles-là. Le vrai geste de l'utilisateur, c'est RELÂCHER la souris sur une séparation.
        horizontal.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> {
            if (onDivider(e.getTarget())) {
                rememberSizes();
            }
        });
        refresh();
    }

    /** La racine à mettre dans la fenêtre. */
    Node root() {
        return horizontal;
    }

    /** Remet chaque panneau ouvert à sa place, dans l'ordre, puis replace les séparations. */
    private void refresh() {
        List<Node> rows = new ArrayList<>(List.of(center));
        if (timeline.shownProperty().get()) {
            rows.add(timeline);
        }
        vertical.getItems().setAll(rows);
        List<Node> columns = new ArrayList<>();
        if (media.shownProperty().get()) {
            columns.add(media);
        }
        columns.add(vertical);
        if (settings.shownProperty().get()) {
            columns.add(settings);
        }
        horizontal.getItems().setAll(columns);
        placeLater();
    }

    private void placeLater() {
        Platform.runLater(this::placeDividers);
    }

    /** Pixels mémorisés → fractions des SplitPane. */
    private void placeDividers() {
        double w = horizontal.getWidth();
        double h = vertical.getHeight();
        if (w > 0) {
            List<Double> positions = new ArrayList<>();
            if (media.shownProperty().get()) {
                positions.add(PREFS.getDouble("medias.largeur", MEDIA_WIDTH) / w);
            }
            if (settings.shownProperty().get()) {
                positions.add(1 - PREFS.getDouble("reglages.largeur", SETTINGS_WIDTH) / w);
            }
            horizontal.setDividerPositions(positions.stream().mapToDouble(Double::doubleValue).toArray());
        }
        if (h > 0 && timeline.shownProperty().get()) {
            // Repliée, la frise ne peut pas dépasser la hauteur de son en-tête (maxHeight) : le SplitPane
            // arrête lui-même la séparation au bon endroit.
            double frise = timeline.collapsedProperty().get() ? 0 : PREFS.getDouble("frise.hauteur", TIMELINE_HEIGHT);
            vertical.setDividerPositions(1 - frise / h);
        }
    }

    /** L'utilisateur a tiré une séparation : fractions → pixels, mémorisés. */
    private void rememberSizes() {
        double w = horizontal.getWidth();
        double h = vertical.getHeight();
        if (w <= 0) {
            return;
        }
        double[] pos = horizontal.getDividerPositions();
        int i = 0;
        if (media.shownProperty().get() && pos.length > i) {
            PREFS.putDouble("medias.largeur", Math.max(160, pos[i++] * w));
        }
        if (settings.shownProperty().get() && pos.length > i) {
            PREFS.putDouble("reglages.largeur", Math.max(240, (1 - pos[i]) * w));
        }
        double[] v = vertical.getDividerPositions();
        if (h > 0 && v.length == 1 && timeline.shownProperty().get() && !timeline.collapsedProperty().get()) {
            PREFS.putDouble("frise.hauteur", Math.max(90, (1 - v[0]) * h));
        }
    }

    /** Menu Fenêtre › Réinitialiser l'espace de travail. */
    void reset() {
        for (String k : new String[]{"medias.largeur", "reglages.largeur", "frise.hauteur"}) {
            PREFS.remove(k);
        }
        timeline.collapsedProperty().set(false);
        for (DockPanel p : List.of(media, settings, timeline)) {
            p.shownProperty().set(true);
        }
        placeLater();
    }

    /** Vrai si le clic a eu lieu sur une séparation de SplitPane (ou sur sa poignée). */
    private static boolean onDivider(Object target) {
        for (Node n = target instanceof Node node ? node : null; n != null; n = n.getParent()) {
            if (n.getStyleClass().contains("split-pane-divider")) {
                return true;
            }
        }
        return false;
    }

    private static String key(DockPanel p) {
        return p.title().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]", "");
    }
}
