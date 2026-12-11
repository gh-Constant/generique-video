package fr.constant.generique.ui;

import javafx.scene.Node;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCombination;

import java.util.function.Consumer;

/**
 * La barre de menus : Fichier, Édition, Affichage, Fenêtre, Aide.
 *
 * <p>{@code setUseSystemMenuBar(true)} : sur macOS, les menus vont dans la barre du HAUT DE L'ÉCRAN, comme dans
 * toutes les applications Mac (et la barre disparaît de la fenêtre). Sur Windows/Linux, elle reste en haut de la
 * fenêtre. Le même code sert aux deux.</p>
 *
 * <p>Les raccourcis sont des « accélérateurs » des éléments de menu : « Shortcut » = ⌘ sur Mac, Ctrl ailleurs. Le
 * menu affiche le raccourci à côté de la commande : c'est comme ça que l'utilisateur les découvre.</p>
 */
final class AppMenus {

    private AppMenus() {
    }

    static MenuBar create(MainView v) {
        // ---- Fichier
        Menu file = new Menu("Fichier");
        file.getItems().addAll(
                item("Ajouter une vidéo…", "Shortcut+O", v::chooseInput),
                item("Ajouter un texte…", "Shortcut+Shift+O", v::chooseCredits),
                item("Nouveau texte de générique…", "Shortcut+N", v::newCreditsFile),
                new SeparatorMenuItem(),
                item("Enregistrer le texte", "Shortcut+S", v::saveCurrent),
                item("Fermer l'onglet", "Shortcut+W", v::closeCurrentTab),
                new SeparatorMenuItem(),
                item("Exporter la vidéo…", "Shortcut+E", v::openExport),
                new SeparatorMenuItem(),
                item("Enregistrer les réglages…", null, v::saveSettingsAs),
                item("Charger des réglages…", null, v::loadSettingsFrom),
                item("Revenir aux réglages par défaut", null, v::resetSettings));

        // ---- Édition : agit sur le champ de texte qui a le focus (l'éditeur du générique, un champ…).
        // Indispensable sur Mac : avec la barre de menus du système, ⌘C/⌘V passent par ces éléments de menu.
        Menu edit = new Menu("Édition");
        edit.getItems().addAll(
                text(v, "Annuler", "Shortcut+Z", TextInputControl::undo),
                text(v, "Rétablir", "Shortcut+Shift+Z", TextInputControl::redo),
                new SeparatorMenuItem(),
                text(v, "Couper", "Shortcut+X", TextInputControl::cut),
                text(v, "Copier", "Shortcut+C", TextInputControl::copy),
                text(v, "Coller", "Shortcut+V", TextInputControl::paste),
                text(v, "Tout sélectionner", "Shortcut+A", TextInputControl::selectAll));

        // ---- Affichage : le thème (radio = un seul choix possible), l'onglet d'aperçu.
        Menu view = new Menu("Affichage");
        Menu theme = new Menu("Apparence");
        ToggleGroup group = new ToggleGroup();
        for (AppTheme.Mode mode : AppTheme.Mode.values()) {
            RadioMenuItem r = new RadioMenuItem(mode.label);
            r.setToggleGroup(group);
            r.setSelected(AppTheme.modeProperty().get() == mode);
            r.setOnAction(e -> AppTheme.set(mode));
            // Le choix coché suit le mode, même s'il change ailleurs (bouton soleil/lune de la barre d'outils).
            AppTheme.modeProperty().addListener((obs, old, m) -> r.setSelected(m == mode));
            theme.getItems().add(r);
        }
        view.getItems().addAll(theme, new SeparatorMenuItem(),
                item("Aperçu", "Shortcut+1", v::showPreviewTab));

        // ---- Fenêtre : afficher/masquer chaque panneau (cases cochées liées aux panneaux), réinitialiser.
        Menu window = new Menu("Fenêtre");
        window.getItems().addAll(
                panel(v.workspace.media, "Shortcut+Alt+1"),
                panel(v.workspace.settings, "Shortcut+Alt+2"),
                panel(v.workspace.timeline, "Shortcut+Alt+3"),
                new SeparatorMenuItem(),
                item("Réinitialiser l'espace de travail", null, v.workspace::reset));

        // ---- Aide
        Menu help = new Menu("Aide");
        help.getItems().add(item("Documentation du projet", null, () -> v.hostServices()
                .showDocument("https://github.com/gh-Constant/generique-video#readme")));

        MenuBar bar = new MenuBar(file, edit, view, window, help);
        bar.setUseSystemMenuBar(true);
        // Sur Mac les menus sont dans la barre de l'écran : le nœud ne doit plus prendre de place dans la fenêtre.
        if (System.getProperty("os.name", "").startsWith("Mac")) {
            bar.setManaged(false);
        }
        return bar;
    }

    private static MenuItem item(String text, String shortcut, Runnable action) {
        MenuItem item = new MenuItem(text);
        if (shortcut != null) {
            item.setAccelerator(KeyCombination.valueOf(shortcut));
        }
        item.setOnAction(e -> action.run());
        return item;
    }

    /** Commande d'édition appliquée au champ de texte qui a le focus (s'il y en a un). */
    private static MenuItem text(MainView v, String label, String shortcut, Consumer<TextInputControl> action) {
        return item(label, shortcut, () -> {
            Node focus = v.stage().getScene().getFocusOwner();
            if (focus instanceof TextInputControl t) {
                action.accept(t);
            }
        });
    }

    /** Case cochée « ce panneau est affiché », liée dans les deux sens au panneau. */
    private static CheckMenuItem panel(DockPanel p, String shortcut) {
        CheckMenuItem item = new CheckMenuItem(p.title());
        item.setAccelerator(KeyCombination.valueOf(shortcut));
        item.selectedProperty().bindBidirectional(p.shownProperty());
        return item;
    }
}
