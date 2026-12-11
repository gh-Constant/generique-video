package fr.constant.generique.ui;

import atlantafx.base.controls.Spacer;
import atlantafx.base.theme.Styles;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

/**
 * Un panneau de l'espace de travail, comme dans Photoshop ou After Effects :
 *
 * <pre>
 *  ┌ MÉDIAS ─────────────── [actions]  ⌄  ✕ ┐   ← en-tête : titre, actions propres, replier, fermer
 *  │ contenu                                │
 *  └────────────────────────────────────────┘
 * </pre>
 *
 * Deux états observables, utilisés par {@link Workspace} (qui place les panneaux) et par le menu Fenêtre :
 * <ul>
 *   <li>{@code shown} : le panneau est dans la fenêtre. ✕ le retire ; le menu Fenêtre le remet.</li>
 *   <li>{@code collapsed} : seul l'en-tête reste visible (bouton ⌄ ou double-clic sur l'en-tête). Utile pour
 *       la frise : on garde la place pour l'aperçu sans perdre le panneau.</li>
 * </ul>
 */
final class DockPanel extends VBox {

    private final String title;
    private final BooleanProperty shown = new SimpleBooleanProperty(true);
    private final BooleanProperty collapsed = new SimpleBooleanProperty(false);
    private final HBox header;
    private final Node content;

    /**
     * @param collapsible vrai si le panneau peut se replier sur son en-tête (panneau du bas)
     * @param actions     boutons propres au panneau, placés à droite du titre (peut être vide)
     */
    DockPanel(String title, Node content, boolean collapsible, Node... actions) {
        this.title = title;
        this.content = content;
        getStyleClass().add("dock-panel");

        Label label = new Label(title.toUpperCase(java.util.Locale.FRANCE));
        label.getStyleClass().add("dock-title");
        header = new HBox(2, label, new Spacer());
        header.getChildren().addAll(actions);
        header.getStyleClass().add("dock-header");
        header.setAlignment(Pos.CENTER_LEFT);
        if (collapsible) {
            FontIcon chevron = new FontIcon(Feather.CHEVRON_DOWN);
            Button fold = iconButton(chevron, "Replier / déplier");
            fold.setOnAction(e -> collapsed.set(!collapsed.get()));
            // La flèche pointe vers le bas quand c'est ouvert, vers le haut quand c'est replié.
            collapsed.addListener((obs, old, c) -> chevron.setRotate(c ? 180 : 0));
            header.getChildren().add(fold);
            header.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2) {
                    collapsed.set(!collapsed.get());
                }
            });
        }
        Button close = iconButton(new FontIcon(Feather.X), "Fermer le panneau (menu Fenêtre pour le rouvrir)");
        close.setOnAction(e -> shown.set(false));
        header.getChildren().add(close);

        VBox.setVgrow(content, Priority.ALWAYS);
        getChildren().addAll(header, content);
        // Replié : le contenu est caché ET ne prend plus de place ; le panneau ne peut plus grandir (maxHeight),
        // donc le SplitPane donne toute la place restante à l'aperçu.
        collapsed.addListener((obs, old, c) -> {
            content.setVisible(!c);
            content.setManaged(!c);
            setMaxHeight(c ? Region.USE_PREF_SIZE : Double.MAX_VALUE);
            pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("collapsed"), c);
        });
    }

    static Button iconButton(Node icon, String tooltip) {
        Button b = new Button(null, icon);
        b.getStyleClass().addAll(Styles.FLAT, Styles.BUTTON_ICON, "dock-button");
        b.setTooltip(new Tooltip(tooltip));
        b.setFocusTraversable(false);
        return b;
    }

    String title() {
        return title;
    }

    Node content() {
        return content;
    }

    BooleanProperty shownProperty() {
        return shown;
    }

    BooleanProperty collapsedProperty() {
        return collapsed;
    }
}
