package fr.constant.generique.ui;

import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.error.RenduAnnuleException;
import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.video.VideoProcessor;
import javafx.application.HostServices;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Fenêtre principale (étape 09). Construite en code (pas de FXML) pour rester simple.
 *
 * <pre>
 * ┌ Générique vidéo ──────────────────────────────────────────┐
 * │ Vidéo d'entrée   [ … ]                         [Choisir…] │
 * │ Générique (.txt) [ … ]                         [Choisir…] │
 * │ Vidéo de sortie  [ … ]                         [Choisir…] │
 * │ Vitesse          ──────●──────  80 px/s                    │
 * │ Taille de police ────●────────  36 px                      │
 * │ Forme            (•) Droit  ( ) Perspective                │
 * │ Son              [x] Conserver la bande son d'origine      │
 * │ [Lancer] [Annuler] [Ouvrir la vidéo]                        │
 * │ ███████░░░░░░  Incrustation — image 512 / 1140              │
 * │ ┌ messages ───────────────────────────────────────────┐    │
 * └────────────────────────────────────────────────────────────┘
 * </pre>
 */
public class MainView {

    private static final Logger LOG = Logger.getLogger("generique");
    static final List<String> VIDEO_EXTENSIONS = List.of("*.mp4", "*.mov", "*.avi", "*.mkv", "*.m4v");

    private final Stage stage;
    private final HostServices hostServices;

    // Contrôles (champs pour pouvoir les lire au lancement et les désactiver pendant le rendu).
    final TextField inputField = readOnlyField("Choisissez une vidéo…");
    final TextField creditsField = readOnlyField("Choisissez un fichier texte…");
    final TextField outputField = readOnlyField("Choisissez où enregistrer…");
    final Slider speedSlider = new Slider(20, 400, 80);
    final Slider fontSlider = new Slider(12, 120, 36);
    final RadioButton straightRadio = new RadioButton("Droit");
    final RadioButton perspectiveRadio = new RadioButton("Perspective");
    final CheckBox audioCheck = new CheckBox("Conserver la bande son d'origine");
    final Button launchButton = new Button("Lancer le rendu");
    final Button cancelButton = new Button("Annuler");
    final Button openButton = new Button("Ouvrir la vidéo");
    final ProgressBar progressBar = new ProgressBar(0);
    final Label statusLabel = new Label("Prêt.");
    final TextArea messages = new TextArea();
    /** Tout ce qu'il faut griser pendant un rendu. */
    private VBox form;

    /** Vrai tant qu'un des trois fichiers n'est pas choisi. */
    private BooleanBinding missingFile;
    private RenderTask currentTask;
    private Path lastOutput;

    public MainView(Stage stage, HostServices hostServices) {
        this.stage = stage;
        this.hostServices = hostServices;
    }

    /** Construit et renvoie la racine de la scène. */
    public Parent build() {
        // 09.2 — une grille à 3 colonnes : libellé | contrôle (extensible) | bouton.
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(130);
        ColumnConstraints controls = new ColumnConstraints();
        controls.setHgrow(Priority.ALWAYS); // la colonne du milieu prend la place disponible
        grid.getColumnConstraints().addAll(labels, controls, new ColumnConstraints());

        int row = 0;
        // 09.3 — les trois fichiers.
        grid.addRow(row++, new Label("Vidéo d'entrée"), inputField, chooseButton(this::chooseInput));
        grid.addRow(row++, new Label("Générique (.txt)"), creditsField, chooseButton(this::chooseCredits));
        grid.addRow(row++, new Label("Vidéo de sortie"), outputField, chooseButton(this::chooseOutput));

        // 09.4 — les curseurs, avec leur valeur affichée à côté (liaison de propriétés : mise à jour automatique).
        grid.addRow(row++, new Label("Vitesse"), sliderWithValue(speedSlider, "%.0f px/s"));
        grid.addRow(row++, new Label("Taille de police"), sliderWithValue(fontSlider, "%.0f px"));

        // 09.5 — forme et son. Un ToggleGroup rend les deux boutons radio exclusifs.
        ToggleGroup shape = new ToggleGroup();
        straightRadio.setToggleGroup(shape);
        perspectiveRadio.setToggleGroup(shape);
        perspectiveRadio.setSelected(true);
        grid.addRow(row++, new Label("Forme"), new HBox(20, straightRadio, perspectiveRadio));
        audioCheck.setSelected(true);
        grid.addRow(row++, new Label("Son"), audioCheck);

        // Boutons d'action.
        launchButton.setDefaultButton(true);
        launchButton.setOnAction(e -> launch());
        cancelButton.setOnAction(e -> {
            if (currentTask != null) {
                currentTask.cancel(); // le moteur le verra via isCancelled() à l'image suivante
            }
        });
        cancelButton.setDisable(true);
        openButton.setDisable(true);
        openButton.setOnAction(e -> hostServices.showDocument(lastOutput.toUri().toString()));

        // 10 — on ne peut lancer que si les trois fichiers sont choisis (le bouton se grise tout seul).
        missingFile = Bindings.createBooleanBinding(
                () -> inputField.getText().isBlank() || creditsField.getText().isBlank()
                        || outputField.getText().isBlank(),
                inputField.textProperty(), creditsField.textProperty(), outputField.textProperty());
        launchButton.disableProperty().bind(missingFile);

        HBox actions = new HBox(10, launchButton, cancelButton, openButton);
        actions.setAlignment(Pos.CENTER_LEFT);

        progressBar.setMaxWidth(Double.MAX_VALUE);
        messages.setEditable(false);
        messages.setWrapText(true);
        messages.setPrefRowCount(4);
        messages.setPromptText("Les avertissements et informations s'afficheront ici.");

        Label title = new Label("Générique vidéo");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        Label subtitle = new Label("Incruste un générique défilant à la fin d'une vidéo.");
        subtitle.setStyle("-fx-text-fill: #666;");

        form = new VBox(12, grid);
        VBox root = new VBox(14, new VBox(2, title, subtitle), form, actions,
                progressBar, statusLabel, messages);
        root.setPadding(new Insets(18));
        VBox.setVgrow(messages, Priority.ALWAYS);
        return root;
    }

    // ------------------------------------------------------------------ choix des fichiers (09.3)

    private void chooseInput() {
        File f = chooser("Choisir la vidéo d'entrée",
                new FileChooser.ExtensionFilter("Vidéos", VIDEO_EXTENSIONS)).showOpenDialog(stage);
        if (f != null) {
            inputField.setText(f.getAbsolutePath());
            // Proposition automatique : film.mp4 → film-generique.mp4, dans le même dossier.
            if (outputField.getText().isBlank()) {
                outputField.setText(defaultOutput(f.toPath()).toString());
            }
        }
    }

    private void chooseCredits() {
        File f = chooser("Choisir le fichier du générique",
                new FileChooser.ExtensionFilter("Texte", "*.txt")).showOpenDialog(stage);
        if (f != null) {
            creditsField.setText(f.getAbsolutePath());
        }
    }

    private void chooseOutput() {
        FileChooser fc = chooser("Enregistrer la vidéo sous",
                new FileChooser.ExtensionFilter("Vidéo MP4", "*.mp4"),
                new FileChooser.ExtensionFilter("Vidéo AVI", "*.avi"));
        if (!outputField.getText().isBlank()) {
            Path current = Path.of(outputField.getText());
            fc.setInitialFileName(current.getFileName().toString());
        }
        File f = fc.showSaveDialog(stage);
        if (f != null) {
            outputField.setText(f.getAbsolutePath());
        }
    }

    static Path defaultOutput(Path input) {
        String name = input.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return input.resolveSibling(base + "-generique.mp4");
    }

    private FileChooser chooser(String title, FileChooser.ExtensionFilter... filters) {
        FileChooser fc = new FileChooser();
        fc.setTitle(title);
        fc.getExtensionFilters().addAll(filters);
        // On rouvre dans le dossier de la vidéo déjà choisie : moins de clics.
        if (!inputField.getText().isBlank()) {
            File dir = Path.of(inputField.getText()).getParent().toFile();
            if (dir.isDirectory()) {
                fc.setInitialDirectory(dir);
            }
        }
        return fc;
    }

    // ------------------------------------------------------------------ lancement (09.6 / 10)

    /** Valide les champs puis lance le rendu dans un thread de fond. Accessible pour les essais automatisés. */
    void launch() {
        RenderSettings settings = readSettings();
        String problem = validate(settings);
        if (problem != null) {
            Dialogs.warning(stage, "Impossible de lancer le rendu", problem);
            return;
        }
        start(settings);
    }

    /** 10 — Vérifications AVANT de lancer, avec un message qui dit quoi corriger. null = tout va bien. */
    static String validate(RenderSettings s) {
        if (!Files.isRegularFile(s.inputVideo())) {
            return "La vidéo d'entrée « " + s.inputVideo() + " » n'existe pas.";
        }
        if (!Files.isRegularFile(s.creditsFile())) {
            return "Le fichier de générique « " + s.creditsFile() + " » n'existe pas.";
        }
        Path in = s.inputVideo().toAbsolutePath().normalize();
        Path out = s.outputVideo().toAbsolutePath().normalize();
        if (in.equals(out)) {
            return "Le fichier de sortie doit être différent de la vidéo d'entrée.";
        }
        String name = out.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!(name.endsWith(".mp4") || name.endsWith(".mov") || name.endsWith(".avi"))) {
            return "Le fichier de sortie doit se terminer par .mp4, .mov ou .avi.";
        }
        return null;
    }

    /** Lit l'état des contrôles et construit les réglages (objet immuable). */
    RenderSettings readSettings() {
        return RenderSettings.defaults(Path.of(inputField.getText()), Path.of(creditsField.getText()),
                        Path.of(outputField.getText()))
                .withSpeed(Math.round(speedSlider.getValue()))
                .withFontSize((int) Math.round(fontSlider.getValue()))
                .withMode(perspectiveRadio.isSelected() ? CreditsMode.PERSPECTIVE : CreditsMode.STRAIGHT)
                .withKeepAudio(audioCheck.isSelected());
    }

    private void start(RenderSettings settings) {
        messages.clear();
        openButton.setDisable(true);
        Instant startTime = Instant.now();

        RenderTask task = new RenderTask(settings, new VideoProcessor(), this::addMessage);
        currentTask = task;

        // Liaisons : la barre et le texte d'état suivent la tâche ; le formulaire est grisé pendant le rendu.
        progressBar.progressProperty().bind(task.progressProperty());
        statusLabel.textProperty().bind(task.messageProperty());
        form.disableProperty().bind(task.runningProperty());
        cancelButton.disableProperty().bind(task.runningProperty().not());
        // Pas de second rendu en parallèle : « Lancer » grisé tant que celui-ci tourne.
        launchButton.disableProperty().bind(missingFile.or(task.runningProperty()));

        // Ces trois callbacks s'exécutent sur le thread JavaFX : on peut y toucher aux contrôles.
        task.setOnSucceeded(e -> {
            finish();
            lastOutput = task.getValue();
            long seconds = Duration.between(startTime, Instant.now()).toSeconds();
            statusLabel.setText("Terminé en " + seconds + " s : " + lastOutput);
            progressBar.setProgress(1);
            openButton.setDisable(false);
        });
        task.setOnCancelled(e -> {
            finish();
            statusLabel.setText("Rendu annulé.");
            progressBar.setProgress(0);
        });
        task.setOnFailed(e -> {
            finish();
            Throwable error = task.getException();
            if (error instanceof RenduAnnuleException) {
                statusLabel.setText("Rendu annulé.");
                return;
            }
            statusLabel.setText("Échec du rendu.");
            progressBar.setProgress(0);
            LOG.log(Level.WARNING, "Échec du rendu", error);
            // 10 — ffmpeg absent alors que le son est demandé : on propose de continuer sans le son.
            if (error instanceof FfmpegException && settings.keepAudio() && !new FfmpegRunner().isAvailable()) {
                if (Dialogs.confirm(stage, "ffmpeg est introuvable",
                        error.getMessage() + "\n\nContinuer sans la bande son ?")) {
                    audioCheck.setSelected(false);
                    start(settings.withKeepAudio(false));
                }
                return;
            }
            Dialogs.error(stage, "Le rendu a échoué", error);
        });

        // 09.6 — le rendu tourne dans un thread SÉPARÉ. Daemon : il ne retient pas la fermeture de l'appli.
        Thread thread = new Thread(task, "rendu-video");
        thread.setDaemon(true);
        thread.start();
    }

    /** Défait les liaisons de la tâche terminée pour pouvoir remettre l'interface dans son état normal. */
    private void finish() {
        progressBar.progressProperty().unbind();
        statusLabel.textProperty().unbind();
        form.disableProperty().unbind();
        form.setDisable(false);
        cancelButton.disableProperty().unbind();
        cancelButton.setDisable(true);
        launchButton.disableProperty().bind(missingFile);
    }

    private void addMessage(String message) {
        messages.appendText("⚠ " + message + "\n");
    }

    // ------------------------------------------------------------------ petits utilitaires

    /** Pour les essais automatisés et les captures d'écran de la doc (voir App). */
    void prefill(Path video, Path credits, Path output) {
        inputField.setText(video.toAbsolutePath().toString());
        creditsField.setText(credits.toAbsolutePath().toString());
        outputField.setText(output.toAbsolutePath().toString());
    }

    RenderTask currentTask() {
        return currentTask;
    }

    private static TextField readOnlyField(String prompt) {
        TextField f = new TextField();
        f.setEditable(false); // on passe par « Choisir… » : pas de chemin mal tapé
        f.setPromptText(prompt);
        f.setMaxWidth(Double.MAX_VALUE);
        return f;
    }

    private static Button chooseButton(Runnable action) {
        Button b = new Button("Choisir…");
        b.setOnAction(e -> action.run());
        return b;
    }

    private static HBox sliderWithValue(Slider slider, String format) {
        Label value = new Label();
        value.setMinWidth(70);
        // Liaison : le texte du label est recalculé automatiquement à chaque mouvement du curseur.
        value.textProperty().bind(slider.valueProperty().asString(format));
        HBox.setHgrow(slider, Priority.ALWAYS);
        slider.setMaxWidth(Double.MAX_VALUE);
        HBox box = new HBox(10, slider, value);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }
}
