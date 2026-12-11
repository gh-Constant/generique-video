package fr.constant.generique.ui;

import fr.constant.generique.error.GeneriqueException;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;
import javafx.stage.Window;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Optional;

/** Boîtes de dialogue de l'application (étape 10) : messages compréhensibles, détails techniques repliés. */
public final class Dialogs {

    private Dialogs() {
    }

    /** Erreur : le message lisible en clair, la trace technique dans « Afficher les détails ». */
    public static void error(Window owner, String header, Throwable error) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(owner);
        AppTheme.style(alert.getDialogPane()); // mêmes couleurs que la fenêtre principale
        alert.setTitle("Générique vidéo");
        alert.setHeaderText(header);
        alert.setContentText(userMessage(error));
        // Contenu « dépliable » : utile pour un développeur, invisible par défaut pour l'utilisateur.
        TextArea details = new TextArea(stackTrace(error));
        details.setEditable(false);
        details.setWrapText(false);
        details.setPrefRowCount(12);
        alert.getDialogPane().setExpandableContent(details);
        alert.showAndWait();
    }

    /** Avertissement simple (ex. champ manquant). */
    public static void warning(Window owner, String header, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK);
        alert.initOwner(owner);
        AppTheme.style(alert.getDialogPane()); // mêmes couleurs que la fenêtre principale
        alert.setTitle("Générique vidéo");
        alert.setHeaderText(header);
        alert.showAndWait();
    }

    /** Question oui/non. */
    public static boolean confirm(Window owner, String header, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO);
        alert.initOwner(owner);
        AppTheme.style(alert.getDialogPane()); // mêmes couleurs que la fenêtre principale
        alert.setTitle("Générique vidéo");
        alert.setHeaderText(header);
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == ButtonType.YES;
    }

    /** Réponse à « Enregistrer les modifications ? ». */
    enum SaveChoice { SAVE, DISCARD, CANCEL }

    /** Texte modifié non enregistré : Enregistrer / Ne pas enregistrer / Annuler (comme tous les éditeurs). */
    public static SaveChoice askSave(Window owner, String fileName) {
        ButtonType save = new ButtonType("Enregistrer", ButtonBar.ButtonData.YES);
        ButtonType discard = new ButtonType("Ne pas enregistrer", ButtonBar.ButtonData.NO);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, "Vos modifications seront perdues si vous ne les"
                + " enregistrez pas.", save, discard, ButtonType.CANCEL);
        alert.initOwner(owner);
        AppTheme.style(alert.getDialogPane());
        alert.setTitle("Générique vidéo");
        alert.setHeaderText("Enregistrer les modifications de « " + fileName + " » ?");
        ButtonType answer = alert.showAndWait().orElse(ButtonType.CANCEL);
        return answer == save ? SaveChoice.SAVE : answer == discard ? SaveChoice.DISCARD : SaveChoice.CANCEL;
    }

    /**
     * Nos exceptions (GeneriqueException) portent déjà un message écrit pour l'utilisateur.
     * Les autres sont des bugs ou des cas imprévus : on le dit franchement.
     */
    static String userMessage(Throwable error) {
        if (error instanceof GeneriqueException) {
            return error.getMessage();
        }
        return "Erreur inattendue : " + error + "\nLes détails techniques sont disponibles ci-dessous.";
    }

    static String stackTrace(Throwable error) {
        StringWriter sw = new StringWriter();
        error.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }
}
