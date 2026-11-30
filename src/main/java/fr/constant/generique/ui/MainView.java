package fr.constant.generique.ui;

import javafx.scene.Parent;
import javafx.stage.Stage;

/**
 * Fenêtre principale (étape 09). Construite en code (pas de FXML) pour rester simple.
 *
 * <p>Contenu attendu : 3 sélecteurs de fichiers (vidéo, texte, sortie), slider vitesse + valeur,
 * slider taille de police + valeur, choix droit/perspective, case « conserver le son », bouton
 * Lancer / Annuler, barre de progression + texte d'état.</p>
 */
public class MainView {

    private final Stage stage;

    public MainView(Stage stage) {
        this.stage = stage;
    }

    /** Construit et renvoie la racine de la scène. */
    public Parent build() {
        // TODO étape 09.2 — GridPane : une ligne par réglage (Label + contrôle)
        // TODO étape 09.3 — FileChooser (showOpenDialog / showSaveDialog) avec filtres d'extension
        // TODO étape 09.4 — Slider + Label lié (textProperty().bind(...asString("%.0f px/s")))
        // TODO étape 09.5 — RadioButton + ToggleGroup, CheckBox
        // TODO étape 09.6 — bouton Lancer → new RenderTask(settings) dans un Thread daemon
        throw new UnsupportedOperationException("TODO étape 09 — voir docs/09-interface-javafx.md");
    }
}
