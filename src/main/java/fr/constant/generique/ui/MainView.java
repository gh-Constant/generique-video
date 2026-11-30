package fr.constant.generique.ui;

import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.error.RenduAnnuleException;
import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
import fr.constant.generique.render.ImageConverter;
import fr.constant.generique.settings.SettingsStore;
import fr.constant.generique.video.VideoProcessor;
import fr.constant.generique.voice.CloneVoiceEngine;
import fr.constant.generique.voice.PiperVoiceEngine;
import fr.constant.generique.voice.SayVoiceEngine;
import fr.constant.generique.voice.VoiceEngine;
import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import javafx.concurrent.Task;
import javafx.scene.layout.Region;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TitledPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import org.opencv.core.Mat;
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
import javafx.scene.control.ScrollPane;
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

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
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
    // Étape 11 — options.
    final ColorPicker colorPicker = new ColorPicker(toFx(RenderSettings.STAR_YELLOW));
    final ComboBox<String> fontCombo = new ComboBox<>();
    final CheckBox darkenCheck = new CheckBox("Assombrir la vidéo pendant le générique");
    final ComboBox<String> formatCombo = new ComboBox<>();
    final Slider previewSlider = new Slider(0, 1, 0);
    final Button previewButton = new Button("Calculer l'aperçu");
    final ImageView previewImage = new ImageView();
    final TitledPane previewPane = new TitledPane();
    private final SettingsStore settingsStore = new SettingsStore();
    // Étape 12 — narration.
    final ComboBox<String> themeCombo = new ComboBox<>();
    final CheckBox narrationCheck = new CheckBox("Lire le générique à voix haute");
    final ComboBox<String> voiceCombo = new ComboBox<>();
    final TextField referenceField = readOnlyField("Échantillon WAV de la voix à cloner (10–30 s)");
    final CheckBox consentCheck = new CheckBox("J'ai l'accord de la personne enregistrée");
    static final String VOICE_SAY = "Voix macOS (say)";
    static final String VOICE_XTTS = "Voix clonée — XTTS-v2";
    static final String VOICE_F5 = "Voix clonée — F5-TTS";
    static final String VOICE_PIPER = "Piper (modèle dans voice/models)";
    static final String VOICE_TEST = "Bips de test (sans IA)";
    /** Moteur choisi au lancement, transmis au VideoProcessor. */
    private VoiceEngine selectedVoice;
    /** Formats proposés : libellé → extension de fichier (le format est déduit de l'extension). */
    static final List<String[]> FORMATS = List.of(
            new String[]{"MP4 (H.264)", "mp4"}, new String[]{"MOV (H.264)", "mov"},
            new String[]{"AVI (Motion-JPEG)", "avi"}, new String[]{"WebM (VP9)", "webm"},
            new String[]{"GIF animé", "gif"});
    /** Tout ce qu'il faut griser pendant un rendu. */
    private VBox form;

    /** Vrai tant qu'un des trois fichiers n'est pas choisi. */
    private BooleanBinding missingFile;
    private RenderTask currentTask;
    /** Thread du rendu en cours (ou du dernier), pour pouvoir l'attendre à la fermeture. */
    private Thread renderThread;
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

        // 11.1 / 11.2 — couleur et police.
        fontCombo.getItems().setAll(fontFamilies());
        fontCombo.setValue("SansSerif");
        fontCombo.setVisibleRowCount(15);
        grid.addRow(row++, new Label("Couleur / police"), new HBox(10, colorPicker, fontCombo));
        // 11.3 — fondu vidéo.
        grid.addRow(row++, new Label("Fondu"), darkenCheck);
        // 11.4 — format : choisir un format change l'extension du fichier de sortie.
        for (String[] f : FORMATS) {
            formatCombo.getItems().add(f[0]);
        }
        formatCombo.setValue(FORMATS.get(0)[0]);
        formatCombo.setOnAction(e -> applyFormatToOutput());
        // 11.5 — réglages.
        Button saveSettings = new Button("Enregistrer les réglages…");
        saveSettings.setOnAction(e -> saveSettingsAs());
        Button loadSettings = new Button("Charger des réglages…");
        loadSettings.setOnAction(e -> loadSettingsFrom());
        grid.addRow(row++, new Label("Format"), new HBox(10, formatCombo, saveSettings, loadSettings));
        // 12 — narration : moteur de voix, puis (pour le clonage seulement) échantillon + consentement.
        voiceCombo.getItems().setAll(VOICE_SAY, VOICE_XTTS, VOICE_F5, VOICE_PIPER, VOICE_TEST);
        voiceCombo.setValue(SayVoiceEngine.french() != null ? VOICE_SAY : VOICE_TEST);
        voiceCombo.disableProperty().bind(narrationCheck.selectedProperty().not());
        grid.addRow(row++, new Label("Narration IA"), new HBox(10, narrationCheck, voiceCombo));
        // Les contrôles du clonage ne sont actifs que si on clone une voix : on lie leur état au choix.
        BooleanBinding notCloning = narrationCheck.selectedProperty().not().or(Bindings.createBooleanBinding(
                () -> !isCloning(voiceCombo.getValue()), voiceCombo.valueProperty()));
        Button chooseReference = chooseButton(this::chooseReference);
        referenceField.disableProperty().bind(notCloning);
        chooseReference.disableProperty().bind(notCloning);
        consentCheck.disableProperty().bind(notCloning);
        HBox.setHgrow(referenceField, Priority.ALWAYS);
        grid.addRow(row++, new Label("Voix clonée"), new HBox(10, referenceField, consentCheck), chooseReference);

        // Boutons d'action.
        launchButton.setDefaultButton(true);
        // AtlantaFX : couleur d'accent pour l'action principale, rouge « danger » pour l'annulation.
        launchButton.getStyleClass().add(Styles.ACCENT);
        cancelButton.getStyleClass().add(Styles.DANGER);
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

        // AtlantaFX : au lieu de couleurs et tailles écrites en dur (setStyle), on ajoute des CLASSES CSS que le thème
        // définit. Le titre et le texte grisé s'adaptent alors tout seuls au thème clair ou sombre.
        Label title = new Label("Générique vidéo");
        title.getStyleClass().add(Styles.TITLE_2);
        Label subtitle = new Label("Incruste un générique défilant à la fin d'une vidéo.");
        subtitle.getStyleClass().add(Styles.TEXT_MUTED);
        // Choix du thème : changer la feuille « user agent » redessine toute la fenêtre immédiatement.
        themeCombo.getItems().setAll(Themes.ALL.stream().map(atlantafx.base.theme.Theme::getName).toList());
        themeCombo.setValue(Themes.DEFAULT.getName());
        themeCombo.setOnAction(e -> Themes.apply(Themes.byName(themeCombo.getValue())));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS); // pousse le choix du thème tout à droite
        HBox header = new HBox(10, new VBox(2, title, subtitle), spacer, new Label("Thème"), themeCombo);
        header.setAlignment(Pos.CENTER_LEFT);

        form = new VBox(12, grid);
        VBox root = new VBox(14, header, form, buildPreviewPane(), actions,
                progressBar, statusLabel, messages);
        root.setPadding(new Insets(18));
        // Fond = la couleur de fond DU THÈME (variable CSS AtlantaFX), sinon le blanc de la fenêtre transparaît
        // sous le thème sombre. Une variable et pas « #fff » : elle change toute seule avec le thème.
        root.setStyle("-fx-background-color: -color-bg-default;");
        VBox.setVgrow(messages, Priority.ALWAYS);
        messages.setMinHeight(70);

        // 11.5 — les réglages de la dernière fois sont rechargés au démarrage (s'ils existent).
        if (Files.isRegularFile(SettingsStore.defaultFile())) {
            try {
                applySettings(settingsStore.load(SettingsStore.defaultFile()));
            } catch (Exception e) {
                LOG.log(Level.INFO, "Réglages précédents illisibles, valeurs par défaut utilisées", e);
            }
        }
        // Défilement si la fenêtre est trop petite (petit écran, panneau d'aperçu ouvert) : rien n'est jamais coupé.
        ScrollPane scroll = new ScrollPane(root);
        scroll.getStyleClass().add(Tweaks.EDGE_TO_EDGE); // AtlantaFX : pas de bordure autour de toute la fenêtre
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        return scroll;
    }

    /** 11.7 — Panneau repliable : curseur de temps, bouton, image. */
    private TitledPane buildPreviewPane() {
        Label time = new Label();
        time.setMinWidth(60);
        time.textProperty().bind(previewSlider.valueProperty().asString("%.1f s"));
        HBox.setHgrow(previewSlider, Priority.ALWAYS);
        previewSlider.setMaxWidth(Double.MAX_VALUE);
        previewButton.setOnAction(e -> computePreview());
        previewImage.setFitWidth(480);
        previewImage.setPreserveRatio(true);
        HBox controlsRow = new HBox(10, previewSlider, time, previewButton);
        controlsRow.setAlignment(Pos.CENTER_LEFT);
        VBox content = new VBox(10, controlsRow, previewImage);
        content.setAlignment(Pos.CENTER);
        previewPane.setText("Aperçu (une image avec le générique, sans lancer le rendu)");
        previewPane.setContent(content);
        previewPane.setExpanded(false);
        return previewPane;
    }

    // ------------------------------------------------------------------ choix des fichiers (09.3)

    private void chooseInput() {
        File f = chooser("Choisir la vidéo d'entrée",
                new FileChooser.ExtensionFilter("Vidéos", VIDEO_EXTENSIONS)).showOpenDialog(stage);
        if (f != null) {
            inputField.setText(f.getAbsolutePath());
            updatePreviewRange();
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
        List<FileChooser.ExtensionFilter> filters = new ArrayList<>();
        for (String[] format : FORMATS) {
            filters.add(new FileChooser.ExtensionFilter(format[0], "*." + format[1]));
        }
        FileChooser fc = chooser("Enregistrer la vidéo sous", filters.toArray(FileChooser.ExtensionFilter[]::new));
        if (!outputField.getText().isBlank()) {
            Path current = Path.of(outputField.getText());
            fc.setInitialFileName(current.getFileName().toString());
        }
        File f = fc.showSaveDialog(stage);
        if (f != null) {
            outputField.setText(f.getAbsolutePath());
            syncFormatWithOutput();
        }
    }

    static Path defaultOutput(Path input) {
        String name = input.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return input.resolveSibling(base + "-generique.mp4");
    }

    /** 12 — échantillon de la voix à cloner. */
    private void chooseReference() {
        File f = chooser("Choisir l'échantillon de voix (WAV)",
                new FileChooser.ExtensionFilter("Son WAV", "*.wav")).showOpenDialog(stage);
        if (f != null) {
            referenceField.setText(f.getAbsolutePath());
        }
    }

    static boolean isCloning(String voice) {
        return VOICE_XTTS.equals(voice) || VOICE_F5.equals(voice);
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
        if (problem == null && settings.narration()) {
            problem = validateVoice(voiceCombo.getValue(), referenceField.getText(), consentCheck.isSelected());
        }
        if (problem == null && settings.narration()) {
            selectedVoice = createVoiceEngine();
            if (selectedVoice == null || !selectedVoice.isAvailable()) {
                problem = "Le moteur « " + voiceCombo.getValue() + " » n'est pas installé sur cette machine."
                        + " Choisissez « " + VOICE_SAY + " » ou voir voice/README.md pour installer la voix clonée.";
            }
        }
        if (problem != null) {
            Dialogs.warning(stage, "Impossible de lancer le rendu", problem);
            return;
        }
        start(settings);
    }

    /**
     * 12 — Règles de la narration, vérifiées AVANT de lancer. Le consentement n'est jamais mémorisé :
     * il faut le confirmer à chaque utilisation d'une voix clonée.
     */
    static String validateVoice(String voice, String reference, boolean consent) {
        if (!isCloning(voice)) {
            return null;
        }
        if (reference == null || reference.isBlank() || !Files.isRegularFile(Path.of(reference))) {
            return "Choisissez l'échantillon WAV de la voix à cloner (10 à 30 secondes de parole).";
        }
        if (!consent) {
            return "Le clonage de voix n'est autorisé qu'avec l'accord de la personne enregistrée :"
                    + " cochez « J'ai l'accord de la personne enregistrée ».";
        }
        return null;
    }

    /** 12 — Fabrique le moteur correspondant au choix de l'utilisateur (patron Stratégie). */
    private VoiceEngine createVoiceEngine() {
        String voice = voiceCombo.getValue();
        if (VOICE_SAY.equals(voice)) {
            return SayVoiceEngine.french();
        }
        if (isCloning(voice)) {
            return new CloneVoiceEngine(CloneVoiceEngine.defaultPython(), CloneVoiceEngine.defaultScript(),
                    Path.of(referenceField.getText()), VOICE_XTTS.equals(voice) ? "xtts" : "f5");
        }
        if (VOICE_PIPER.equals(voice)) {
            return new PiperVoiceEngine(PiperVoiceEngine.defaultExecutable(), firstPiperModel());
        }
        return new CloneVoiceEngine(CloneVoiceEngine.defaultPython(), CloneVoiceEngine.defaultScript(), null, "test");
    }

    /** Premier modèle .onnx trouvé dans voice/models (ou un chemin inexistant : le moteur sera « indisponible »). */
    private static Path firstPiperModel() {
        Path dir = Path.of("voice", "models");
        try (var files = Files.list(dir)) {
            return files.filter(f -> f.toString().endsWith(".onnx")).sorted().findFirst()
                    .orElse(dir.resolve("absent.onnx"));
        } catch (java.io.IOException e) {
            return dir.resolve("absent.onnx");
        }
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
        if (FORMATS.stream().noneMatch(f -> name.endsWith("." + f[1]))) {
            return "Le fichier de sortie doit se terminer par .mp4, .mov, .avi, .webm ou .gif.";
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
                .withKeepAudio(audioCheck.isSelected())
                .withTextColor(toAwt(colorPicker.getValue()))
                .withFontFamily(fontCombo.getValue())
                .withDarkenVideo(darkenCheck.isSelected())
                .withNarration(narrationCheck.isSelected());
    }

    /** 11.5 — L'inverse de readSettings : remplit les contrôles à partir de réglages chargés. */
    void applySettings(RenderSettings s) {
        if (Files.isRegularFile(s.inputVideo())) {
            inputField.setText(s.inputVideo().toAbsolutePath().toString());
            updatePreviewRange();
        }
        if (Files.isRegularFile(s.creditsFile())) {
            creditsField.setText(s.creditsFile().toAbsolutePath().toString());
        }
        if (!s.outputVideo().toString().isBlank()) {
            outputField.setText(s.outputVideo().toAbsolutePath().toString());
            syncFormatWithOutput();
        }
        speedSlider.setValue(s.speedPxPerSec());
        fontSlider.setValue(s.fontSize());
        (s.mode() == CreditsMode.PERSPECTIVE ? perspectiveRadio : straightRadio).setSelected(true);
        audioCheck.setSelected(s.keepAudio());
        colorPicker.setValue(toFx(s.textColor()));
        fontCombo.setValue(s.fontFamily());
        darkenCheck.setSelected(s.darkenVideo());
        narrationCheck.setSelected(s.narration());
    }

    private void saveSettingsAs() {
        FileChooser fc = chooser("Enregistrer les réglages", new FileChooser.ExtensionFilter("Réglages", "*.properties"));
        fc.setInitialFileName("reglages.properties");
        File f = fc.showSaveDialog(stage);
        if (f != null) {
            try {
                settingsStore.save(readSettings(), f.toPath());
            } catch (Exception e) {
                Dialogs.error(stage, "Réglages non enregistrés", e);
            }
        }
    }

    private void loadSettingsFrom() {
        File f = chooser("Charger des réglages", new FileChooser.ExtensionFilter("Réglages", "*.properties"))
                .showOpenDialog(stage);
        if (f != null) {
            try {
                applySettings(settingsStore.load(f.toPath()));
            } catch (Exception e) {
                Dialogs.error(stage, "Réglages illisibles", e);
            }
        }
    }

    /** 11.4 — Format choisi dans la liste → même nom de fichier, nouvelle extension. */
    private void applyFormatToOutput() {
        if (outputField.getText().isBlank()) {
            return;
        }
        String ext = FORMATS.stream().filter(f -> f[0].equals(formatCombo.getValue())).findFirst().orElseThrow()[1];
        Path out = Path.of(outputField.getText());
        String name = out.getFileName().toString();
        int dot = name.lastIndexOf('.');
        outputField.setText(out.resolveSibling((dot > 0 ? name.substring(0, dot) : name) + "." + ext).toString());
    }

    /** Extension de la sortie → format affiché dans la liste. */
    private void syncFormatWithOutput() {
        String name = outputField.getText().toLowerCase(Locale.ROOT);
        FORMATS.stream().filter(f -> name.endsWith("." + f[1])).findFirst()
                .ifPresent(f -> formatCombo.setValue(f[0]));
    }

    // ------------------------------------------------------------------ aperçu (11.7)

    /** Après le choix d'une vidéo : le curseur va de 0 à sa durée, placé vers la fin (là où est le générique). */
    void updatePreviewRange() {
        try {
            VideoInfo info = VideoProcessor.probe(Path.of(inputField.getText()));
            previewSlider.setMax(Math.max(0.1, info.durationSeconds()));
            previewSlider.setValue(info.durationSeconds() * 0.8);
        } catch (Exception e) {
            previewSlider.setMax(1);
        }
    }

    /** Calcule l'image d'aperçu dans une Task : lire la vidéo et rendre le texte prend quelques centaines de ms. */
    void computePreview() {
        if (inputField.getText().isBlank() || creditsField.getText().isBlank()) {
            Dialogs.warning(stage, "Aperçu impossible", "Choisissez d'abord la vidéo et le fichier de générique.");
            return;
        }
        RenderSettings settings = readSettings();
        double t = previewSlider.getValue();
        Task<Image> task = new Task<>() {
            @Override
            protected Image call() throws Exception {
                Mat frame = new VideoProcessor().preview(settings, t);
                try {
                    return ImageConverter.toFxImage(frame); // une Image peut être créée hors du thread JavaFX
                } finally {
                    frame.release();
                }
            }
        };
        previewButton.disableProperty().bind(task.runningProperty());
        task.setOnSucceeded(e -> {
            previewButton.disableProperty().unbind();
            previewImage.setImage(task.getValue());
        });
        task.setOnFailed(e -> {
            previewButton.disableProperty().unbind();
            Dialogs.error(stage, "Aperçu impossible", task.getException());
        });
        Thread thread = new Thread(task, "apercu");
        thread.setDaemon(true);
        thread.start();
    }

    private void start(RenderSettings settings) {
        // 11.5 — on mémorise les réglages de chaque rendu lancé (rechargés au prochain démarrage).
        try {
            settingsStore.save(settings, SettingsStore.defaultFile());
        } catch (Exception e) {
            LOG.log(Level.INFO, "Réglages non mémorisés", e);
        }
        messages.clear();
        openButton.setDisable(true);
        Instant startTime = Instant.now();

        VideoProcessor processor = new VideoProcessor();
        processor.setVoiceEngine(selectedVoice); // 12 — ignoré si la narration n'est pas demandée
        RenderTask task = new RenderTask(settings, processor, this::addMessage);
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
        renderThread = thread;
        thread.start();
    }

    /**
     * 13 — Appelé à la fermeture de l'application. Un thread daemon est tué net quand la JVM s'arrête, SANS
     * exécuter ses blocs finally : les fichiers temporaires resteraient sur le disque. On annule donc le rendu et
     * on lui laisse jusqu'à 3 s pour sortir proprement (il vérifie l'annulation à chaque image / ligne de voix).
     */
    public void shutdown() {
        if (currentTask != null && currentTask.isRunning()) {
            currentTask.cancel();
        }
        Thread thread = renderThread;
        if (thread != null && thread.isAlive()) {
            try {
                thread.join(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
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
        updatePreviewRange();
        syncFormatWithOutput();
    }

    RenderTask currentTask() {
        return currentTask;
    }

    /** 11.2 — Polices connues de Java2D (c'est lui qui dessine le texte), les polices logiques en tête. */
    static List<String> fontFamilies() {
        List<String> families = new ArrayList<>(List.of("SansSerif", "Serif", "Monospaced"));
        for (String f : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
            if (!families.contains(f) && !f.startsWith(".")) { // les polices « .XXX » sont internes à macOS
                families.add(f);
            }
        }
        return families;
    }

    /** 11.1 — JavaFX et Java2D ont chacun leur classe Color : conversions dans les deux sens. */
    static java.awt.Color toAwt(Color c) {
        return new java.awt.Color((float) c.getRed(), (float) c.getGreen(), (float) c.getBlue());
    }

    static Color toFx(java.awt.Color c) {
        return Color.rgb(c.getRed(), c.getGreen(), c.getBlue());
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
