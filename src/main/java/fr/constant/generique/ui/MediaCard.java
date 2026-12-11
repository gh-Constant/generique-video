package fr.constant.generique.ui;

import atlantafx.base.theme.Styles;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.DragEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Une « carte » du panneau Médias, comme dans le panneau Projet d'After Effects ou de Premiere : une VIGNETTE qui
 * montre le contenu du fichier (une image de la vidéo, la page du texte), puis son nom.
 *
 * <pre>
 *  ┌──────────────────────┐      ┌ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─┐
 *  │  [image de la vidéo] │      │        ⊕              │   ← vide : pointillés, « Ajouter une vidéo »
 *  │                 0:20 │      │   Ajouter une vidéo   │
 *  └──────────────────────┘      └ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─┘
 *  film.mp4             ⋯
 * </pre>
 *
 * Clic sur une carte vide : choisir un fichier. Clic sur une carte remplie : l'ouvrir dans l'espace de travail
 * (lecteur ou éditeur). Le bouton ⋯ et le clic droit proposent Remplacer / Afficher dans le Finder / Retirer.
 * On peut aussi y glisser un fichier depuis le Finder.
 */
final class MediaCard extends VBox {

    enum Kind { VIDEO, TEXT }

    private final Kind kind;
    private final List<String> extensions;
    private final StackPane thumb = new StackPane();
    private final Label name = new Label();
    private final Button more = new Button(null, new FontIcon(Feather.MORE_HORIZONTAL));
    private final ContextMenu menu = new ContextMenu();
    private Path file;
    /** Page affichée dans la vignette d'un texte (mise à l'échelle quand la vignette change de taille). */
    private Node page;

    /** Actions branchées par MainView. */
    Runnable onChoose = () -> { };
    Runnable onOpen = () -> { };
    Runnable onReveal = () -> { };
    Runnable onRemove = () -> { };
    Consumer<Path> onFile = p -> { };

    MediaCard(Kind kind, List<String> extensions) {
        this.kind = kind;
        this.extensions = extensions;
        getStyleClass().addAll("media-card", kind == Kind.VIDEO ? "video" : "text");

        // La vignette garde un format 16:9 quelle que soit la largeur du panneau.
        thumb.getStyleClass().add("media-thumb");
        thumb.prefHeightProperty().bind(thumb.widthProperty().multiply(9.0 / 16));
        thumb.minHeightProperty().bind(thumb.prefHeightProperty());
        Rectangle clip = new Rectangle(); // coins arrondis : l'image ne doit pas déborder du cadre
        clip.setArcWidth(12);
        clip.setArcHeight(12);
        clip.widthProperty().bind(thumb.widthProperty());
        clip.heightProperty().bind(thumb.heightProperty());
        thumb.setClip(clip);
        // UN seul écouteur, posé une fois : la page suit la hauteur de la vignette (panneau redimensionné).
        thumb.heightProperty().addListener((obs, old, h) -> {
            if (page != null) {
                scalePage(page, h.doubleValue());
            }
        });

        name.getStyleClass().add("media-name");
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        more.getStyleClass().addAll(Styles.FLAT, Styles.BUTTON_ICON, "media-more");
        more.setOnAction(e -> menu.show(more, javafx.geometry.Side.BOTTOM, 0, 0));
        HBox footer = new HBox(4, name, more);
        footer.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(thumb, footer);

        MenuItem open = item("Ouvrir", Feather.MAXIMIZE_2, () -> onOpen.run());
        MenuItem replace = item("Remplacer…", Feather.REFRESH_CW, () -> onChoose.run());
        MenuItem reveal = item("Afficher dans le Finder", Feather.FOLDER, () -> onReveal.run());
        MenuItem remove = item("Retirer", Feather.X, () -> onRemove.run());
        menu.getItems().addAll(open, replace, reveal, new SeparatorMenuItem(), remove);

        thumb.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                (file == null ? onChoose : onOpen).run();
            }
        });
        setOnContextMenuRequested(e -> {
            if (file != null) {
                menu.show(this, e.getScreenX(), e.getScreenY());
            }
        });
        setOnDragOver(this::dragOver);
        setOnDragExited(e -> getStyleClass().remove("drag-over"));
        setOnDragDropped(e -> {
            File f = accepted(e);
            if (f != null) {
                onFile.accept(f.toPath());
            }
            e.setDropCompleted(f != null);
            e.consume();
        });
        showEmpty();
    }

    // ------------------------------------------------------------------------------------- états

    /** Carte vide : pointillés + invitation. */
    void showEmpty() {
        file = null;
        page = null;
        setState("empty");
        FontIcon icon = new FontIcon(kind == Kind.VIDEO ? Feather.FILM : Feather.FILE_PLUS);
        Label label = new Label(kind == Kind.VIDEO ? "Ajouter une vidéo" : "Ajouter le texte");
        label.getStyleClass().add("media-empty-label");
        VBox box = new VBox(6, icon, label);
        box.setAlignment(Pos.CENTER);
        thumb.getChildren().setAll(box);
        name.setText(kind == Kind.VIDEO ? "Vidéo" : "Texte du générique");
        Tooltip.install(thumb, new Tooltip(kind == Kind.VIDEO
                ? "Cliquez ou glissez une vidéo (mp4, mov…)" : "Cliquez ou glissez un fichier .txt"));
    }

    /** Fichier choisi, vignette en cours de calcul (petite roue). */
    void showLoading(Path path) {
        file = path;
        page = null;
        setState("filled");
        name.setText(path.getFileName().toString());
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.getStyleClass().add("small-spinner");
        thumb.getChildren().setAll(spinner);
        Tooltip.install(thumb, new Tooltip(path.toString()));
    }

    /** Vidéo : l'image « affiche » et la durée en badge, comme dans les panneaux Projet des logiciels de montage. */
    void showVideo(Path path, Image poster, double seconds, String details) {
        showLoading(path);
        ImageView view = new ImageView(poster);
        view.setPreserveRatio(true);
        view.fitWidthProperty().bind(thumb.widthProperty());
        view.fitHeightProperty().bind(thumb.heightProperty());
        Label badge = new Label(clock(seconds));
        badge.getStyleClass().add("media-badge");
        StackPane.setAlignment(badge, Pos.BOTTOM_RIGHT);
        thumb.getChildren().setAll(view, badge);
        Tooltip.install(thumb, new Tooltip(path + "\n" + details));
    }

    /** Texte : une vraie petite page (avec le coin corné) où l'on reconnaît les premières lignes du fichier. */
    void showText(Path path, List<String> lines, List<Boolean> titles, String details) {
        showLoading(path);
        page = page(lines, titles);
        Group group = new Group(page);
        // La page est dessinée à taille « normale » (180 × 230) puis réduite pour tenir dans la vignette :
        // le texte reste net (JavaFX met à l'échelle des formes vectorielles, pas des pixels).
        scalePage(page, thumb.getHeight());
        thumb.getChildren().setAll(group);
        Tooltip.install(thumb, new Tooltip(path + "\n" + details));
    }

    private static void scalePage(Node page, double thumbHeight) {
        double s = Math.max(0.1, (thumbHeight - 16) / PAGE_H);
        page.setScaleX(s);
        page.setScaleY(s);
    }

    private static final double PAGE_W = 180;
    private static final double PAGE_H = 230;
    private static final double EAR = 26; // taille du coin corné

    /** Une page blanche au coin corné, avec les lignes du texte en petit (les titres en gras). */
    static Node page(List<String> lines, List<Boolean> titles) {
        // Forme de la page : un rectangle dont le coin haut-droit est coupé en biais.
        Polygon sheet = new Polygon(0, 0, PAGE_W - EAR, 0, PAGE_W, EAR, PAGE_W, PAGE_H, 0, PAGE_H);
        sheet.getStyleClass().add("page-sheet");
        Polygon ear = new Polygon(PAGE_W - EAR, 0, PAGE_W - EAR, EAR, PAGE_W, EAR);
        ear.getStyleClass().add("page-ear");
        VBox text = new VBox(2);
        text.setFillWidth(false); // chaque ligne garde sa largeur : centrée, comme dans un générique
        text.getStyleClass().add("page-text");
        text.setPrefSize(PAGE_W, PAGE_H);
        text.setMaxSize(PAGE_W, PAGE_H);
        for (int i = 0; i < Math.min(lines.size(), 20); i++) {
            Label l = new Label(lines.get(i).isBlank() ? " " : lines.get(i));
            l.getStyleClass().add(titles.get(i) ? "page-title-line" : "page-line");
            l.setMaxWidth(PAGE_W - 28);
            text.getChildren().add(l);
        }
        Rectangle textClip = new Rectangle(PAGE_W, PAGE_H - 12);
        text.setClip(textClip);
        return new StackPane(sheet, text, ear) {
            {
                StackPane.setAlignment(ear, Pos.TOP_RIGHT);
                StackPane.setAlignment(text, Pos.TOP_LEFT);
                getStyleClass().add("page");
            }
        };
    }

    // ------------------------------------------------------------------------------------- glisser-déposer

    private void dragOver(DragEvent e) {
        if (accepted(e) != null) {
            e.acceptTransferModes(TransferMode.COPY);
            if (!getStyleClass().contains("drag-over")) {
                getStyleClass().add("drag-over");
            }
        }
        e.consume();
    }

    private File accepted(DragEvent e) {
        if (!e.getDragboard().hasFiles() || e.getDragboard().getFiles().size() != 1) {
            return null;
        }
        File f = e.getDragboard().getFiles().get(0);
        return accepts(f.toPath()) ? f : null;
    }

    /** Vrai si l'extension du fichier fait partie de celles de cette carte. */
    boolean accepts(Path path) {
        String n = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return extensions.stream().anyMatch(ext -> n.endsWith("." + ext));
    }

    /** La carte dont l'onglet est affiché est surlignée (comme l'élément sélectionné d'un panneau Projet). */
    void setActive(boolean active) {
        getStyleClass().remove("active");
        if (active) {
            getStyleClass().add("active");
        }
    }

    Path file() {
        return file;
    }

    // ------------------------------------------------------------------------------------- utilitaires

    private void setState(String state) {
        getStyleClass().removeAll("empty", "filled");
        getStyleClass().add(state);
        more.setVisible(state.equals("filled"));
    }

    /** 20,4 s → « 0:20 » (format des logiciels de montage). */
    static String clock(double seconds) {
        int s = (int) Math.round(seconds);
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private static MenuItem item(String text, Ikon icon, Runnable action) {
        MenuItem item = new MenuItem(text, new FontIcon(icon));
        item.setOnAction(e -> action.run());
        return item;
    }
}
