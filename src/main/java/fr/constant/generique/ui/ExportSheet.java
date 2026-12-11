package fr.constant.generique.ui;

import atlantafx.base.controls.Spacer;
import atlantafx.base.theme.Styles;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.List;

/**
 * La feuille « Exporter la vidéo », affichée par-dessus la fenêtre (ModalPane d'AtlantaFX). Une seule carte qui
 * change de contenu selon l'étape :
 *
 * <pre>
 *  prête ──Exporter──▶ en cours (barre + %) ──▶ terminée (Ouvrir / Afficher dans le dossier)
 *                            │                └─▶ échec (message + Réessayer / action proposée)
 *                            └──Annuler──▶ annulée
 * </pre>
 *
 * Cette classe ne fait QUE l'affichage : MainView lui dit quoi montrer et réagit aux boutons (séparation
 * vue / logique, plus facile à lire et à tester à la main).
 */
public class ExportSheet extends VBox {

    final ComboBox<String> formatCombo = new ComboBox<>();
    final Label outputName = new Label();
    final Button changeOutput = new Button("Changer…");
    final ProgressBar progress = new ProgressBar(0);
    final Label status = new Label();
    private final Label percent = new Label();

    // Actions branchées par MainView.
    Runnable onClose = () -> { };
    Runnable onExport = () -> { };
    Runnable onCancel = () -> { };
    Runnable onOpen = () -> { };
    Runnable onReveal = () -> { };

    public ExportSheet() {
        getStyleClass().add("sheet");
        setMaxSize(480, USE_PREF_SIZE);
        setPrefWidth(480);
        formatCombo.setMaxWidth(Double.MAX_VALUE);
        progress.setMaxWidth(Double.MAX_VALUE);
        outputName.getStyleClass().add("value");
        changeOutput.getStyleClass().add(Styles.FLAT);
        status.getStyleClass().add("sheet-text");
        percent.getStyleClass().add("percent");
        // Le pourcentage suit la barre : une liaison calculée (0,42 → « 42 % »).
        percent.textProperty().bind(progress.progressProperty().multiply(100).asString("%.0f %%"));
    }

    /** Étape 1 : résumé de ce qui va être produit, choix du format et du fichier. */
    void showReady(List<String[]> summary) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("summary");
        for (int i = 0; i < summary.size(); i++) {
            grid.add(styled(new Label(summary.get(i)[0]), "key"), 0, i);
            grid.add(styled(new Label(summary.get(i)[1]), "value"), 1, i);
        }
        HBox file = new HBox(8, new FontIcon(Feather.FILE), outputName, new Spacer(), changeOutput);
        file.setAlignment(Pos.CENTER_LEFT);
        Button cancel = button("Annuler", Styles.FLAT, onClose);
        Button export = button("Exporter", Styles.ACCENT, onExport);
        export.setGraphic(new FontIcon(Feather.DOWNLOAD));
        export.setDefaultButton(true);
        set(header("Exporter la vidéo", "La vidéo d'origine n'est pas modifiée : un nouveau fichier est créé."),
                grid, field("Format", formatCombo), field("Enregistrer sous", file), buttons(cancel, export));
    }

    /** Étape 2 : le rendu tourne. La barre et le texte sont liés à la Task par MainView. */
    void showRunning() {
        Button cancel = button("Annuler le rendu", Styles.DANGER, onCancel);
        HBox top = new HBox(percent, new Spacer());
        set(header("Rendu en cours…", "Vous pouvez continuer à régler l'aperçu après la fin du rendu."),
                new VBox(8, top, progress, status), buttons(cancel));
    }

    /** Étape 3 : c'est fini. */
    void showDone(String title, String path) {
        Label where = styled(new Label(path), "path");
        where.setWrapText(true);
        Button close = button("Fermer", Styles.FLAT, onClose);
        Button reveal = button("Afficher dans le dossier", null, onReveal);
        Button open = button("Ouvrir la vidéo", Styles.ACCENT, onOpen);
        open.setGraphic(new FontIcon(Feather.PLAY));
        open.setDefaultButton(true);
        set(result(Feather.CHECK_CIRCLE, "ok", title), where, buttons(close, reveal, open));
    }

    /** Échec ou annulation : un message clair et, si on en a une, une action pour s'en sortir. */
    void showProblem(String title, String message, String actionLabel, Runnable action) {
        Label text = styled(new Label(message), "sheet-text");
        text.setWrapText(true);
        Button close = button("Fermer", actionLabel == null ? Styles.ACCENT : Styles.FLAT, onClose);
        if (actionLabel == null) {
            set(result(Feather.ALERT_CIRCLE, "error", title), text, buttons(close));
        } else {
            set(result(Feather.ALERT_CIRCLE, "error", title), text,
                    buttons(close, button(actionLabel, Styles.ACCENT, action)));
        }
    }

    // ------------------------------------------------------------------------------------- petits morceaux

    private void set(Node... nodes) {
        getChildren().setAll(nodes);
    }

    private static VBox header(String title, String text) {
        Label t = styled(new Label(title), "sheet-title");
        Label s = styled(new Label(text), "sheet-text");
        s.setWrapText(true);
        return new VBox(4, t, s);
    }

    private static HBox result(Ikon icon, String kind, String title) {
        StackPane i = new StackPane(new FontIcon(icon));
        i.getStyleClass().addAll("result-icon", kind);
        HBox box = new HBox(12, i, styled(new Label(title), "sheet-title"));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static VBox field(String label, Node control) {
        return new VBox(6, styled(new Label(label), "field-label"), control);
    }

    private static HBox buttons(Button... buttons) {
        HBox box = new HBox(8);
        box.getChildren().add(new Spacer());
        box.getChildren().addAll(buttons);
        box.setAlignment(Pos.CENTER_RIGHT);
        return box;
    }

    private static Button button(String text, String style, Runnable action) {
        Button b = new Button(text);
        if (style != null) {
            b.getStyleClass().add(style);
        }
        b.setOnAction(e -> action.run());
        return b;
    }

    private static <T extends Node> T styled(T node, String styleClass) {
        node.getStyleClass().add(styleClass);
        return node;
    }
}
