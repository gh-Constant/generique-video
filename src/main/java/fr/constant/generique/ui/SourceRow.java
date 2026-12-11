package fr.constant.generique.ui;

import atlantafx.base.controls.Spacer;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Une « source » dans la barre latérale (la vidéo, le texte du générique) :
 *
 * <pre>
 *  ┌────┐  film.mp4
 *  │ 🎞 │  1280 × 720 · 20,0 s
 *  └────┘
 * </pre>
 *
 * Un clic ouvre le sélecteur de fichier ; on peut aussi y GLISSER un fichier depuis le Finder. Vide, la ligne a
 * une bordure en pointillés qui invite à déposer quelque chose (classe CSS {@code empty}).
 */
public class SourceRow extends HBox {

    private final List<String> extensions;
    private final Consumer<Path> onFile;
    private final String emptyName;
    private final String emptyMeta;
    private final Label name = new Label();
    private final Label meta = new Label();
    private Path file;

    /**
     * @param icon       icône Feather (ex. Feather.FILM)
     * @param extensions extensions acceptées en glisser-déposer, sans le point (ex. "mp4", "mov")
     * @param onChoose   ouvre le sélecteur de fichier (appelé par un clic)
     * @param onFile     prévenu quand un fichier est déposé
     */
    public SourceRow(Ikon icon, String emptyName, String emptyMeta, List<String> extensions, Runnable onChoose,
                     Consumer<Path> onFile) {
        this.extensions = extensions;
        this.onFile = onFile;
        this.emptyName = emptyName;
        this.emptyMeta = emptyMeta;
        getStyleClass().add("source-row");
        setAlignment(Pos.CENTER_LEFT);

        StackPane iconBox = new StackPane(new FontIcon(icon));
        iconBox.getStyleClass().add("source-icon");
        name.getStyleClass().add("source-name");
        meta.getStyleClass().add("source-meta");
        VBox text = new VBox(1, name, meta);
        text.setMinWidth(0); // autorise le texte à se raccourcir (« … ») au lieu d'élargir la barre
        getChildren().addAll(iconBox, text, new Spacer());
        show(null, "");

        setOnMouseClicked(e -> onChoose.run());
        // Glisser-déposer : on n'accepte le dépôt que si c'est UN fichier avec une bonne extension.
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
    }

    private void dragOver(DragEvent e) {
        if (accepted(e) != null) {
            e.acceptTransferModes(TransferMode.COPY);
            if (!getStyleClass().contains("drag-over")) {
                getStyleClass().add("drag-over"); // bordure corail : « vous pouvez lâcher ici »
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

    /** Vrai si l'extension du fichier fait partie de celles de cette source. */
    public boolean accepts(Path path) {
        String n = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return extensions.stream().anyMatch(ext -> n.endsWith("." + ext));
    }

    /** Affiche le fichier choisi et ce qu'on en sait (ex. « 1280 × 720 · 20,0 s »), ou l'invitation si null. */
    public void show(Path path, String details) {
        this.file = path;
        getStyleClass().removeAll("empty", "filled");
        getStyleClass().add(path == null ? "empty" : "filled");
        name.setText(path == null ? emptyName : path.getFileName().toString());
        meta.setText(path == null ? emptyMeta : details);
        // Nom trop long pour la barre : il est raccourci avec « … », le chemin complet est dans l'infobulle.
        Tooltip.install(this, new Tooltip(path == null ? emptyMeta : path.toString()));
    }

    /** Le texte de détail affiché sous le nom (ex. « 1280 × 720 · 20,0 s »). */
    public String metaText() {
        return meta.getText();
    }

    public Path file() {
        return file;
    }
}
