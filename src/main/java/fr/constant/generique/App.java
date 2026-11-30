package fr.constant.generique;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Point d'entrée de l'interface graphique (mvn javafx:run).
 *
 * <p>Pour l'instant : une fenêtre vide. À l'étape 09 on remplacera le contenu par
 * {@link fr.constant.generique.ui.MainView}. Voir docs/09-interface-javafx.md.</p>
 */
public class App extends Application {

    @Override
    public void init() {
        // init() tourne hors du thread JavaFX : bon endroit pour charger les librairies natives.
        OpenCvLoader.load();
    }

    @Override
    public void start(Stage stage) {
        // TODO étape 09.1 — remplacer ce label par new MainView(stage) (voir docs/09-interface-javafx.md)
        Label placeholder = new Label("Générique vidéo — interface à construire (étape 09)");
        stage.setTitle("Générique vidéo");
        stage.setScene(new Scene(new StackPane(placeholder), 720, 520));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
