package fr.constant.generique.ui;

import atlantafx.base.theme.CupertinoDark;
import atlantafx.base.theme.CupertinoLight;
import atlantafx.base.theme.Dracula;
import atlantafx.base.theme.NordDark;
import atlantafx.base.theme.NordLight;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import atlantafx.base.theme.Theme;
import javafx.application.Application;

import java.util.List;

/**
 * Thèmes AtlantaFX proposés dans l'interface. Voir docs/notions/atlantafx-themes.md.
 *
 * <p>Un thème AtlantaFX est une feuille de style CSS « user agent » : elle REMPLACE le style par défaut de JavaFX
 * (Modena) pour TOUTE l'application. Aucun contrôle n'est remplacé : ce sont toujours les mêmes Button, Slider...
 * seul leur dessin change. Changer de thème en cours de route = changer de feuille, JavaFX redessine tout.</p>
 */
public final class Themes {

    /** Les thèmes proposés, dans l'ordre du menu. Chaque objet sait donner le chemin de sa feuille CSS. */
    public static final List<Theme> ALL = List.of(new PrimerDark(), new PrimerLight(), new NordDark(),
            new NordLight(), new CupertinoDark(), new CupertinoLight(), new Dracula());

    /** Thème au démarrage : sombre, comme une salle de cinéma. */
    public static final Theme DEFAULT = ALL.get(0);

    private Themes() {
    }

    /** Applique le thème à toute l'application (à appeler sur le thread JavaFX). */
    public static void apply(Theme theme) {
        Application.setUserAgentStylesheet(theme.getUserAgentStylesheet());
    }

    /** Thème dont le nom (ex. « Nord Dark ») correspond, ou le thème par défaut. */
    public static Theme byName(String name) {
        return ALL.stream().filter(t -> t.getName().equalsIgnoreCase(name)).findFirst().orElse(DEFAULT);
    }
}
