package fr.constant.generique.ui;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import javafx.application.Application;
import javafx.application.ColorScheme;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;

import java.util.Objects;
import java.util.prefs.Preferences;

/**
 * Apparence de l'application : clair, sombre, ou comme le système. Voir docs/notions/atlantafx-themes.md.
 *
 * <p>Deux étages de CSS :</p>
 * <ol>
 *   <li><b>AtlantaFX Primer</b> (feuille « user agent ») dessine tous les contrôles : boutons, curseurs, listes…
 *       Version claire ou sombre selon le mode.</li>
 *   <li><b>generique.css</b> (feuille de la scène) remplace les COULEURS d'AtlantaFX par les nôtres (fond papier
 *       chaud, accent corail, comme l'application Prior) et dessine nos propres zones : barre latérale,
 *       inspecteur, frise… Le mode sombre = la classe CSS {@code dark} posée sur la racine, qui redéfinit les
 *       mêmes variables de couleur.</li>
 * </ol>
 */
public final class AppTheme {

    /** Les trois choix proposés (comme dans macOS et dans Prior). */
    public enum Mode {
        SYSTEME("Système"), CLAIR("Clair"), SOMBRE("Sombre");

        final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    static final String STYLESHEET = Objects.requireNonNull(
            AppTheme.class.getResource("generique.css"), "generique.css introuvable").toExternalForm();
    /** Le choix est mémorisé d'un lancement à l'autre (registre utilisateur Java, pas un fichier du projet). */
    private static final Preferences PREFS = Preferences.userNodeForPackage(AppTheme.class);

    /** Mode courant, OBSERVABLE : les boutons soleil/lune de la barre latérale le suivent. */
    private static final ObjectProperty<Mode> MODE = new SimpleObjectProperty<>(load());
    private static Scene scene;
    /** Vrai quand la fenêtre est en sombre (mode Sombre, ou Système + macOS sombre) : l'icône soleil/lune le suit. */
    private static final javafx.beans.property.BooleanProperty DARK = new javafx.beans.property.SimpleBooleanProperty();

    private AppTheme() {
    }

    /** À appeler une fois la scène créée : pose notre feuille et suit le thème du système s'il change. */
    public static void install(Scene s) {
        scene = s;
        s.getStylesheets().add(STYLESHEET);
        // Mode « Système » : si l'utilisateur passe macOS en sombre pendant que l'appli tourne, on suit.
        Platform.getPreferences().colorSchemeProperty().addListener((obs, old, now) -> {
            if (MODE.get() == Mode.SYSTEME) {
                apply();
            }
        });
        apply();
    }

    public static javafx.beans.property.ReadOnlyBooleanProperty darkProperty() {
        return DARK;
    }

    public static ObjectProperty<Mode> modeProperty() {
        return MODE;
    }

    /** Change de mode (boutons soleil/lune), l'applique et le mémorise pour le prochain lancement. */
    public static void set(Mode m) {
        use(m);
        PREFS.put("theme", m.name());
    }

    /** Change de mode SANS le mémoriser (captures automatiques de la doc). */
    public static void use(Mode m) {
        MODE.set(m);
        apply();
    }

    /** Vrai si le rendu doit être sombre (mode Sombre, ou mode Système avec macOS en sombre). */
    public static boolean isDark() {
        return MODE.get() == Mode.SOMBRE
                || (MODE.get() == Mode.SYSTEME && Platform.getPreferences().getColorScheme() == ColorScheme.DARK);
    }

    /** Feuille AtlantaFX à poser AVANT de créer la scène (pour que tout soit dessiné dès le début). */
    public static void applyUserAgent() {
        atlantafx.base.theme.Theme theme = isDark() ? new PrimerDark() : new PrimerLight();
        // PIÈGE (bug « le thème ne change pas quand on clique ») : AtlantaFX donne un chemin SANS schéma
        // (« /atlantafx/base/theme/primer-dark.css »). JavaFX le cherche alors avec le « class loader de
        // contexte » du thread courant. Au démarrage (start) il existe ; mais sur macOS le thread JavaFX est le
        // thread AppKit, dont ce class loader vaut null pendant un clic : NullPointerException et thème inchangé.
        // On transforme donc nous-mêmes le chemin en URL complète (jar:file:…) : plus besoin de class loader.
        String url = Objects.requireNonNull(theme.getClass().getResource(theme.getUserAgentStylesheet()),
                "feuille AtlantaFX introuvable").toExternalForm();
        Application.setUserAgentStylesheet(url);
    }

    private static void apply() {
        applyUserAgent();
        DARK.set(isDark());
        if (scene != null) {
            markDark(scene.getRoot());
        }
    }

    /** Les boîtes de dialogue ont leur propre scène : on leur donne la même feuille et le même mode. */
    public static void style(DialogPane pane) {
        pane.getStylesheets().add(STYLESHEET);
        markDark(pane);
    }

    private static void markDark(Parent root) {
        root.getStyleClass().remove("dark");
        if (isDark()) {
            root.getStyleClass().add("dark");
        }
    }

    private static Mode load() {
        try {
            return Mode.valueOf(PREFS.get("theme", Mode.SYSTEME.name()));
        } catch (IllegalArgumentException e) {
            return Mode.SYSTEME;
        }
    }
}
