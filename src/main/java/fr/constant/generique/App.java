package fr.constant.generique;

import fr.constant.generique.ui.AppTheme;
import fr.constant.generique.ui.MainView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.FileHandler;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Point d'entrée de l'interface graphique (mvn javafx:run).
 *
 * <p>Options de développement (essais automatisés, captures de la doc) :
 * {@code --fill <video> <generique.txt> <sortie>}, {@code --run}, {@code --snapshot <png>},
 * {@code --snapshot-mid <png>}. Voir {@link fr.constant.generique.ui.DevRun}.</p>
 */
public class App extends Application {

    /** Gardée pour pouvoir arrêter proprement un rendu en cours à la fermeture (voir stop()). */
    private MainView view;

    /** Journal des erreurs complètes (trace technique), en plus des messages affichés à l'utilisateur. */
    static final Path LOG_FILE = Path.of(System.getProperty("user.home"), ".generique-video", "generique.log");

    @Override
    public void init() {
        // init() tourne hors du thread JavaFX : bon endroit pour charger les librairies natives.
        OpenCvLoader.load();
        setupLogFile();
    }

    @Override
    public void start(Stage stage) {
        // AtlantaFX : la feuille de base doit être posée AVANT de créer la scène, pour que tout soit dessiné
        // avec dès le début (clair ou sombre selon le choix mémorisé, ou selon macOS en mode « Système »).
        AppTheme.applyUserAgent();
        view = new MainView(stage, getHostServices());
        stage.setTitle("Générique");
        // Icône de la fenêtre (Windows/Linux ; sur Mac, celle du Dock vient de -Xdock:icon, voir pom.xml).
        for (int size : new int[]{16, 32, 64, 128, 256}) {
            stage.getIcons().add(new javafx.scene.image.Image(
                    App.class.getResourceAsStream("/fr/constant/generique/icon-" + size + ".png")));
        }
        // Fenêtre large : panneaux de chaque côté, l'aperçu au centre doit rester assez grand pour être utile.
        Scene scene = new Scene(view.build(), 1440, 900);
        AppTheme.install(scene); // nos couleurs (generique.css) + suivi du thème du système
        stage.setScene(scene);
        stage.setMinWidth(960);
        stage.setMinHeight(620);
        // Fermeture de la fenêtre avec un texte modifié non enregistré : on demande (consume = on annule).
        stage.setOnCloseRequest(e -> {
            if (!view.confirmClose()) {
                e.consume();
            }
        });
        stage.show();

        List<String> args = getParameters().getRaw();
        if (!args.isEmpty()) {
            fr.constant.generique.ui.DevRun.handle(view, stage, args);
        }
    }

    private static void setupLogFile() {
        try {
            Files.createDirectories(LOG_FILE.getParent());
            FileHandler handler = new FileHandler(LOG_FILE.toString(), true); // true = ajout en fin de fichier
            handler.setFormatter(new SimpleFormatter());
            Logger.getLogger("generique").addHandler(handler);
        } catch (IOException e) {
            System.err.println("Journal indisponible : " + e.getMessage()); // pas bloquant
        }
    }

    public static void main(String[] args) {
        // Le texte est dessiné avec Java2D (AWT) en arrière-plan : mode headless pour qu'AWT n'essaie pas
        // d'ouvrir sa propre interface à côté de celle de JavaFX (conflit sur macOS).
        System.setProperty("java.awt.headless", "true");
        launch(args);
    }

    /** Appelée par JavaFX à la fermeture (fenêtre fermée ou Platform.exit()). */
    @Override
    public void stop() {
        if (view != null) {
            view.shutdown();
        }
    }
}
