package fr.constant.generique;

/**
 * Main « classique » qui n'hérite pas de Application.
 *
 * <p>Utile pour lancer l'appli depuis un jar ou certains IDE : la JVM refuse de démarrer
 * directement une classe qui étend javafx.application.Application si JavaFX n'est pas
 * sur le module-path. Passer par cette classe contourne le problème.</p>
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        App.main(args);
    }
}
