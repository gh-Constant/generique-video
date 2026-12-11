package fr.constant.generique.ui;

import atlantafx.base.controls.Spacer;
import atlantafx.base.theme.Styles;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Onglet « éditeur » : modifier le texte du générique dans l'application.
 *
 * <p>Comme dans un éditeur de code : un point ● sur l'onglet tant que le texte n'est pas enregistré (propriété
 * {@code dirty}), ⌘S pour enregistrer. À l'enregistrement, MainView relit le fichier : l'aperçu se met à jour
 * tout seul. On n'enregistre jamais à la place de l'utilisateur ; fermer un onglet modifié demande quoi faire.</p>
 */
final class EditorTab extends Tab {

    final Path file;
    final TextArea area = new TextArea();
    private final BooleanProperty dirty = new SimpleBooleanProperty(false);
    private String saved;

    /** @param onSaved prévenu après chaque enregistrement réussi (MainView relit le fichier → nouvel aperçu) */
    EditorTab(Path file, Consumer<Path> onSaved) throws IOException {
        super(file.getFileName().toString());
        this.file = file;
        getStyleClass().add("doc-tab");
        // UTF-8 explicite : c'est l'encodage que lit CreditsReader (sinon les accents seraient abîmés).
        saved = Files.readString(file, StandardCharsets.UTF_8);
        area.setText(saved);
        area.getStyleClass().add("editor");
        area.setWrapText(true);
        VBox.setVgrow(area, Priority.ALWAYS);
        // « Modifié » = le texte n'est plus celui du disque (revenir au texte d'origine efface le point).
        area.textProperty().addListener((obs, old, t) -> dirty.set(!t.equals(saved)));

        FontIcon fileIcon = new FontIcon(Feather.FILE_TEXT);
        Circle dot = new Circle(3.5);
        dot.getStyleClass().add("dirty-dot");
        dirty.addListener((obs, old, d) -> setGraphic(d ? dot : fileIcon));
        setGraphic(fileIcon);

        Button save = new Button("Enregistrer", new FontIcon(Feather.SAVE));
        save.getStyleClass().add(Styles.SMALL);
        save.disableProperty().bind(dirty.not());
        save.setOnAction(e -> save(onSaved));
        save.setTooltip(new Tooltip("Enregistrer (⌘S) : l'aperçu se met à jour"));
        FontIcon help = new FontIcon(Feather.HELP_CIRCLE);
        Label syntax = new Label(null, help);
        syntax.getStyleClass().add("editor-help");
        syntax.setTooltip(new Tooltip("Une ligne du fichier = une ligne du générique.\n"
                + "Ligne vide = un espace.\n« # » au début = un titre (plus gros)."));
        HBox bar = new HBox(8, syntax, new Spacer(), save);
        bar.getStyleClass().add("editor-bar");
        bar.setAlignment(Pos.CENTER_LEFT);
        setContent(new VBox(bar, area));
    }

    /** Écrit le texte sur le disque. Une erreur (disque plein, droits…) est affichée, pas avalée. */
    boolean save(Consumer<Path> onSaved) {
        try {
            Files.writeString(file, area.getText(), StandardCharsets.UTF_8);
            saved = area.getText();
            dirty.set(false);
            onSaved.accept(file);
            return true;
        } catch (IOException e) {
            Dialogs.error(getTabPane() == null ? null : getTabPane().getScene().getWindow(),
                    "Texte non enregistré", e);
            return false;
        }
    }

    BooleanProperty dirtyProperty() {
        return dirty;
    }
}
