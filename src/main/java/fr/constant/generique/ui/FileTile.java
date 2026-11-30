package fr.constant.generique.ui;

import atlantafx.base.controls.Tile;
import atlantafx.base.theme.Styles;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Une ligne « fichier » de l'interface : une icône, un titre, une description (nom du fichier choisi + ce qu'on en
 * sait) et un bouton « Choisir… ». On peut aussi y GLISSER un fichier depuis le Finder.
 * Basé sur le composant {@code Tile} d'AtlantaFX (titre + description + action).
 */
public class FileTile extends Tile {

    private final List<String> extensions;
    private final Consumer<Path> onFile;
    private final String emptyText;
    private Path file;

    /**
     * @param icon       un symbole simple (ex. « 🎬 »)
     * @param extensions extensions acceptées en glisser-déposer, sans le point (ex. "mp4", "mov")
     * @param onChoose   ouvre le sélecteur de fichier (appelé par le bouton)
     * @param onFile     prévenu quand un fichier est choisi ou déposé
     */
    public FileTile(String icon, String title, String emptyText, List<String> extensions, Runnable onChoose,
                    Consumer<Path> onFile) {
        super(title, emptyText);
        this.extensions = extensions;
        this.onFile = onFile;
        this.emptyText = emptyText;
        Label graphic = new Label(icon);
        graphic.getStyleClass().add(Styles.TITLE_2);
        setGraphic(graphic);
        Button choose = new Button("Choisir…");
        choose.setOnAction(e -> onChoose.run());
        setAction(choose);
        getStyleClass().add(Styles.BORDERED);

        // Glisser-déposer : on n'accepte le dépôt que si c'est UN fichier avec une bonne extension.
        setOnDragOver(this::dragOver);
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
        }
        e.consume();
    }

    private File accepted(DragEvent e) {
        if (!e.getDragboard().hasFiles() || e.getDragboard().getFiles().size() != 1) {
            return null;
        }
        File f = e.getDragboard().getFiles().get(0);
        String name = f.getName().toLowerCase(Locale.ROOT);
        return extensions.stream().anyMatch(ext -> name.endsWith("." + ext)) ? f : null;
    }

    /** Affiche le fichier choisi et ce qu'on en sait (ex. « 1280 × 720 · 20,6 s · son »). */
    public void show(Path file, String details) {
        this.file = file;
        setDescription(file == null ? emptyText : file.getFileName() + (details.isBlank() ? "" : "  ·  " + details));
    }

    public Path file() {
        return file;
    }

    /** Pour ré-émettre un fichier choisi par le bouton (même chemin que le glisser-déposer). */
    public void choose(Path path) {
        onFile.accept(path);
    }
}
