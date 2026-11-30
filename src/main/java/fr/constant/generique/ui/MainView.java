package fr.constant.generique.ui;

import atlantafx.base.controls.Message;
import atlantafx.base.controls.Spacer;
import atlantafx.base.controls.ToggleSwitch;
import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.error.RenduAnnuleException;
import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.CreditsText;
import fr.constant.generique.io.CreditsReader;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
import fr.constant.generique.render.ImageConverter;
import fr.constant.generique.settings.SettingsStore;
import fr.constant.generique.video.VideoProcessor;
import fr.constant.generique.voice.CloneVoiceEngine;
import fr.constant.generique.voice.PiperVoiceEngine;
import fr.constant.generique.voice.SayVoiceEngine;
import fr.constant.generique.voice.VoiceEngine;
import javafx.animation.PauseTransition;
import javafx.application.HostServices;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Accordion;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.opencv.core.Mat;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Fenêtre principale (étapes 09 à 12, refaite pour l'ergonomie). Construite en code, sans FXML.
 *
 * <pre>
 * ┌ ▣ Générique vidéo                                           [Réglages ▾] [Thème ▾] ┐
 * ├───────────────────────────────┬─────────────────────────────────────────────────────┤
 * │ FICHIERS                      │                                                     │
 * │ 🎬 Vidéo   film.mp4 · 1280×720 │              APERÇU (toujours affiché,              │
 * │ 📄 Texte   credits.txt · 25 l. │               recalculé tout seul)                  │
 * │ ▾ Défilement                  │                                                     │
 * │   Forme [Droit|Perspective]   │  0 s ━━━━━━━━━━━━━━━━━━━━████████┃████ 20,6 s         │
 * │   Durée ────●──── 12 s        │  Générique de 8,6 s à 20,6 s · 85 px/s              │
 * │   Taille ───●──── 36 px       │  ⚠ messages en direct (trop rapide, pas de son…)    │
 * │ ▸ Apparence                   │                                                     │
 * │ ▸ Son et voix                 │                                                     │
 * ├───────────────────────────────┴─────────────────────────────────────────────────────┤
 * │ Format [MP4 ▾]  Fichier film-generique.mp4 [Changer…]   ████░░ 40 %  [Lancer le rendu] │
 * └─────────────────────────────────────────────────────────────────────────────────────┘
 * </pre>
 *
 * <p>Trois idées d'ergonomie (voir docs/notions/interface-ergonomie.md) :</p>
 * <ol>
 *   <li><b>On voit avant de lancer</b> : l'aperçu est toujours là et se recalcule tout seul 0,25 s après le
 *       dernier réglage modifié (pas de bouton « Calculer »).</li>
 *   <li><b>On ne peut pas casser la vidéo</b> : on choisit la DURÉE du générique (au plus celle de la vidéo), la
 *       vitesse en px/s en est déduite. Un générique coupé n'est donc plus possible.</li>
 *   <li><b>Peu d'options à la fois</b> : sections repliables, options avancées (voix clonée) affichées seulement
 *       quand elles servent.</li>
 * </ol>
 */
public class MainView {

    private static final Logger LOG = Logger.getLogger("generique");
    static final List<String> VIDEO_EXTENSIONS = List.of("mp4", "mov", "avi", "mkv", "m4v");
    /** Vitesse « naturelle » proposée au départ : le générique dure (H + hTexte) / 60 s, sans dépasser la vidéo. */
    static final double DEFAULT_SPEED = 60;
    /** Au-delà, le texte défile trop vite pour être lu confortablement : on prévient. */
    static final double FAST_SPEED = 250;
    /** Durée moyenne pour dire une ligne (mesurée avec say à l'étape 12) : sert à prévenir pour la narration. */
    static final double SECONDS_PER_SPOKEN_LINE = 2.15;
    /** Délai entre le dernier réglage modifié et le recalcul de l'aperçu. */
    private static final Duration PREVIEW_DELAY = Duration.millis(250);

    static final String VOICE_SAY = "Voix macOS (say)";
    static final String VOICE_XTTS = "Voix clonée — XTTS-v2";
    static final String VOICE_F5 = "Voix clonée — F5-TTS";
    static final String VOICE_PIPER = "Piper (modèle dans voice/models)";
    static final String VOICE_TEST = "Bips de test (sans IA)";
    /** Formats proposés : libellé → extension de fichier (le format est déduit de l'extension). */
    static final List<String[]> FORMATS = List.of(
            new String[]{"MP4 (H.264)", "mp4"}, new String[]{"MOV (H.264)", "mov"},
            new String[]{"AVI (Motion-JPEG)", "avi"}, new String[]{"WebM (VP9)", "webm"},
            new String[]{"GIF animé", "gif"});

    private final Stage stage;
    private final HostServices hostServices;
    private final SettingsStore settingsStore = new SettingsStore();

    // ---- Les fichiers : des propriétés observables, pour que l'interface réagisse toute seule à leur changement.
    final ObjectProperty<Path> input = new SimpleObjectProperty<>();
    final ObjectProperty<Path> credits = new SimpleObjectProperty<>();
    final ObjectProperty<Path> output = new SimpleObjectProperty<>();
    /** Vrai si l'utilisateur a choisi la sortie lui-même (sinon elle suit la vidéo : film.mp4 → film-generique.mp4). */
    private boolean outputChosen;

    // ---- Contrôles (package-private : utilisés par DevRun et les tests).
    final FileTile videoTile = new FileTile("🎬", "Vidéo", "Glissez une vidéo ici, ou cliquez sur Choisir…",
            VIDEO_EXTENSIONS, this::chooseInput, this::setInput);
    final FileTile creditsTile = new FileTile("📄", "Texte du générique",
            "Glissez un fichier .txt ici (une ligne = une ligne, « # » = titre)", List.of("txt"),
            this::chooseCredits, this::setCredits);
    final ToggleButton straightToggle = new ToggleButton("Droit");
    final ToggleButton perspectiveToggle = new ToggleButton("Perspective");
    final Slider durationSlider = new Slider(3, 60, 12);
    final Slider fontSlider = new Slider(16, 96, 36);
    final ColorPicker colorPicker = new ColorPicker(toFx(RenderSettings.STAR_YELLOW));
    final ComboBox<String> fontCombo = new ComboBox<>();
    final ToggleSwitch darkenSwitch = new ToggleSwitch("Assombrir la vidéo sous le générique");
    final ToggleSwitch audioSwitch = new ToggleSwitch("Garder le son de la vidéo");
    final ToggleSwitch narrationSwitch = new ToggleSwitch("Lire le générique à voix haute");
    final ComboBox<String> voiceCombo = new ComboBox<>();
    final TextField referenceField = new TextField();
    final CheckBox consentCheck = new CheckBox("J'ai l'accord de la personne enregistrée");
    final ComboBox<String> formatCombo = new ComboBox<>();
    final ComboBox<String> themeCombo = new ComboBox<>();
    final Label outputLabel = new Label();
    final Button launchButton = new Button("Lancer le rendu");
    final Button cancelButton = new Button("Annuler");
    final Button openButton = new Button("Ouvrir la vidéo");
    final ProgressBar progressBar = new ProgressBar(0);
    final Label statusLabel = new Label();
    final Accordion sections = new Accordion();
    // ---- Aperçu.
    final ImageView previewImage = new ImageView();
    final Timeline timeline = new Timeline();
    final Label previewInfo = new Label();
    private final Label placeholder = new Label("Choisissez une vidéo et un texte :\nl'aperçu s'affichera ici.");
    private final ProgressIndicator previewBusy = new ProgressIndicator();
    /** Messages calculés en direct (trop rapide, pas de son…) puis ceux du rendu. */
    final VBox liveMessages = new VBox(8);
    final VBox renderMessages = new VBox(8);

    // ---- État de l'aperçu.
    /** Tant que l'utilisateur n'a pas touché la durée, elle est choisie automatiquement (vitesse DEFAULT_SPEED). */
    private boolean durationAuto = true;
    /** Tant que l'utilisateur n'a pas cliqué sur la frise, l'aperçu montre le milieu du générique. */
    private boolean timeAuto = true;
    private double previewTime;
    /** Vitesse de départ pour la durée automatique (DEFAULT_SPEED, ou celle des réglages rechargés). */
    private double preferredSpeed = DEFAULT_SPEED;
    /** Vrai pendant qu'on modifie un curseur par programme (pour ne pas le prendre pour un geste de l'utilisateur). */
    private boolean updating;
    private final PauseTransition previewDelay = new PauseTransition(PREVIEW_DELAY);
    private boolean previewRunning;
    private boolean previewPending;
    private PreviewResult lastPreview;
    private Runnable onPreviewReady;

    // ---- État du rendu.
    private VBox sidebar;
    private Node exportControls;
    private BooleanBinding missingFile;
    private RenderTask currentTask;
    /** Thread du rendu en cours (ou du dernier), pour pouvoir l'attendre à la fermeture. */
    private Thread renderThread;
    private Path lastOutput;
    /** Moteur choisi au lancement, transmis au VideoProcessor. */
    private VoiceEngine selectedVoice;

    public MainView(Stage stage, HostServices hostServices) {
        this.stage = stage;
        this.hostServices = hostServices;
    }

    /** Ce qu'une Task d'aperçu calcule en arrière-plan, rendu au thread JavaFX d'un seul bloc. */
    record PreviewResult(Image image, VideoProcessor.Analysis analysis, double creditsDuration, double speed,
                         double creditsStart, double time, boolean hasAudio, boolean ffmpeg) {
    }

    // =================================================================================== construction

    /** Construit et renvoie la racine de la scène. */
    public Parent build() {
        BorderPane root = new BorderPane();
        root.setTop(buildHeader());
        root.setLeft(buildSidebar());
        root.setCenter(buildPreview());
        root.setBottom(buildExportBar());
        // Fond = la couleur de fond du thème (variable CSS AtlantaFX), sinon le blanc de la fenêtre transparaît.
        root.setStyle("-fx-background-color: -color-bg-default;");

        wireLivePreview();
        // 11.5 — les réglages de la dernière fois sont rechargés au démarrage (s'ils existent).
        if (Files.isRegularFile(SettingsStore.defaultFile())) {
            try {
                applySettings(settingsStore.load(SettingsStore.defaultFile()));
            } catch (Exception e) {
                LOG.log(Level.INFO, "Réglages précédents illisibles, valeurs par défaut utilisées", e);
            }
        }
        return root;
    }

    private Node buildHeader() {
        ImageView icon = new ImageView(new Image(
                MainView.class.getResourceAsStream("/fr/constant/generique/icon-64.png"), 40, 40, true, true));
        Label title = new Label("Générique vidéo");
        title.getStyleClass().add(Styles.TITLE_3);
        Label subtitle = new Label("Ajoute un générique de fin qui défile sur votre vidéo.");
        subtitle.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TEXT_SMALL);

        MenuButton settingsMenu = new MenuButton("Réglages");
        MenuItem save = new MenuItem("Enregistrer les réglages…");
        save.setOnAction(e -> saveSettingsAs());
        MenuItem load = new MenuItem("Charger des réglages…");
        load.setOnAction(e -> loadSettingsFrom());
        MenuItem reset = new MenuItem("Revenir aux réglages par défaut");
        reset.setOnAction(e -> resetSettings());
        settingsMenu.getItems().addAll(save, load, reset);

        // Choix du thème : changer la feuille « user agent » redessine toute la fenêtre immédiatement.
        themeCombo.getItems().setAll(Themes.ALL.stream().map(atlantafx.base.theme.Theme::getName).toList());
        themeCombo.setValue(Themes.DEFAULT.getName());
        themeCombo.setOnAction(e -> Themes.apply(Themes.byName(themeCombo.getValue())));

        HBox header = new HBox(12, icon, new VBox(0, title, subtitle), new Spacer(), settingsMenu, themeCombo);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 18, 12, 18));
        header.setStyle("-fx-border-color: transparent transparent -color-border-default transparent;");
        return header;
    }

    private Node buildSidebar() {
        Label filesTitle = sectionTitle("Fichiers");
        Button editCredits = new Button("Modifier le texte");
        editCredits.getStyleClass().addAll(Styles.FLAT, Styles.SMALL);
        editCredits.setOnAction(e -> hostServices.showDocument(credits.get().toUri().toString()));
        editCredits.disableProperty().bind(credits.isNull());

        // --- Section « Défilement » : les 3 réglages qui changent le plus le résultat.
        ToggleGroup shape = new ToggleGroup();
        straightToggle.setToggleGroup(shape);
        perspectiveToggle.setToggleGroup(shape);
        straightToggle.getStyleClass().add(Styles.LEFT_PILL);
        perspectiveToggle.getStyleClass().add(Styles.RIGHT_PILL);
        perspectiveToggle.setSelected(true);
        // Un groupe de boutons bascule peut tout désélectionner : on l'empêche (il faut toujours une forme).
        shape.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) {
                old.setSelected(true);
            }
        });
        Label durationValue = new Label();
        durationValue.textProperty().bind(durationSlider.valueProperty().asString(Locale.FRANCE, "%.1f s"));
        Label fontValue = new Label();
        fontValue.textProperty().bind(fontSlider.valueProperty().asString("%.0f px"));
        VBox scroll = new VBox(14,
                field("Forme", new HBox(straightToggle, perspectiveToggle)),
                field("Durée du générique", sliderRow(durationSlider, durationValue),
                        "Il se termine toujours avec la vidéo : plus il dure, plus il défile lentement."),
                field("Taille du texte", sliderRow(fontSlider, fontValue)));

        // --- Section « Apparence ».
        fontCombo.getItems().setAll(fontFamilies());
        fontCombo.setValue("SansSerif");
        fontCombo.setVisibleRowCount(15);
        fontCombo.setMaxWidth(Double.MAX_VALUE);
        VBox look = new VBox(14, field("Couleur du texte", colorPicker), field("Police", fontCombo), darkenSwitch);

        // --- Section « Son et voix » : les options de voix n'apparaissent que si la narration est activée,
        //     et celles du clonage que si on clone une voix (moins de choses à l'écran = moins d'erreurs).
        audioSwitch.setSelected(true);
        voiceCombo.getItems().setAll(VOICE_SAY, VOICE_XTTS, VOICE_F5, VOICE_PIPER, VOICE_TEST);
        voiceCombo.setValue(SayVoiceEngine.french() != null ? VOICE_SAY : VOICE_TEST);
        voiceCombo.setMaxWidth(Double.MAX_VALUE);
        referenceField.setEditable(false);
        referenceField.setPromptText("Échantillon WAV (10–30 s de parole)");
        HBox.setHgrow(referenceField, Priority.ALWAYS);
        Button chooseReference = new Button("Choisir…");
        chooseReference.setOnAction(e -> chooseReference());
        Label consentHelp = new Label("Uniquement la voix d'une personne qui a donné son accord. Jamais celle d'une"
                + " personne connue.");
        consentHelp.setWrapText(true);
        consentHelp.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TEXT_SMALL);
        VBox cloneBox = new VBox(8, new HBox(8, referenceField, chooseReference), consentCheck, consentHelp);
        showOnlyWhen(cloneBox, Bindings.createBooleanBinding(() -> isCloning(voiceCombo.getValue()),
                voiceCombo.valueProperty()));
        VBox voiceBox = new VBox(10, field("Voix", voiceCombo), cloneBox);
        showOnlyWhen(voiceBox, narrationSwitch.selectedProperty());
        VBox sound = new VBox(14, audioSwitch, narrationSwitch, voiceBox);

        sections.getPanes().addAll(new TitledPane("Défilement", scroll), new TitledPane("Apparence", look),
                new TitledPane("Son et voix", sound));
        // On ouvre la section via le TitledPane lui-même : l'Accordion referme alors les autres tout seul
        // (setExpandedPane ne fait que mémoriser laquelle est ouverte, il ne l'ouvre pas).
        sections.getPanes().get(0).setExpanded(true);

        HBox filesHeader = new HBox(filesTitle, new Spacer(), editCredits);
        filesHeader.setAlignment(Pos.CENTER_LEFT);
        sidebar = new VBox(10, filesHeader, videoTile, creditsTile, sectionTitle("Réglages"), sections);
        sidebar.setPadding(new Insets(16));
        ScrollPane pane = new ScrollPane(sidebar);
        pane.setFitToWidth(true);
        pane.getStyleClass().add(Tweaks.EDGE_TO_EDGE);
        pane.setPrefWidth(410);
        pane.setMinWidth(360);
        pane.setStyle("-fx-border-color: transparent -color-border-default transparent transparent;");
        return pane;
    }

    private Node buildPreview() {
        // L'image s'adapte à la place disponible (en gardant ses proportions) : on lie sa taille à celle du cadre.
        StackPane frame = new StackPane(previewImage, placeholder, previewBusy);
        frame.setMinSize(0, 0);
        frame.setStyle("-fx-background-color: -color-bg-inset; -fx-background-radius: 10;");
        previewImage.setPreserveRatio(true);
        previewImage.setSmooth(true);
        previewImage.fitWidthProperty().bind(frame.widthProperty().subtract(24));
        previewImage.fitHeightProperty().bind(frame.heightProperty().subtract(24));
        placeholder.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TITLE_4);
        placeholder.setStyle("-fx-text-alignment: center;");
        previewBusy.setMaxSize(36, 36);
        previewBusy.setVisible(false);
        StackPane.setAlignment(previewBusy, Pos.TOP_RIGHT);
        StackPane.setMargin(previewBusy, new Insets(12));
        VBox.setVgrow(frame, Priority.ALWAYS);

        timeline.setOnSeek(t -> {
            timeAuto = false;
            previewTime = t;
            timeline.timeProperty().set(t); // la tête de lecture bouge tout de suite, l'image suit après le calcul
            requestPreview();
        });
        Label timelineHelp = new Label("Cliquez sur la frise pour voir un autre instant.");
        timelineHelp.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TEXT_SMALL);
        previewInfo.getStyleClass().add(Styles.TEXT_BOLD);

        VBox box = new VBox(10, sectionTitle("Aperçu"), frame, timeline, new HBox(10, previewInfo, new Spacer(),
                timelineHelp), liveMessages, renderMessages);
        box.setPadding(new Insets(16, 18, 12, 18));
        return box;
    }

    private Node buildExportBar() {
        for (String[] f : FORMATS) {
            formatCombo.getItems().add(f[0]);
        }
        formatCombo.setValue(FORMATS.get(0)[0]);
        formatCombo.setOnAction(e -> applyFormatToOutput());
        Button change = new Button("Changer…");
        change.getStyleClass().add(Styles.FLAT);
        change.setOnAction(e -> chooseOutput());
        outputLabel.textProperty().bind(Bindings.createStringBinding(
                () -> output.get() == null ? "—" : output.get().getFileName().toString(), output));
        outputLabel.getStyleClass().add(Styles.TEXT_BOLD);
        HBox exportBox = new HBox(10, new Label("Format"), formatCombo, new Label("Enregistrer sous"), outputLabel,
                change);
        exportBox.setAlignment(Pos.CENTER_LEFT);
        exportControls = exportBox;

        // Progression : visible seulement pendant le rendu. « managed » lié à « visible » : un nœud invisible
        // ne prend alors plus de place dans la mise en page.
        progressBar.setPrefWidth(220);
        statusLabel.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TEXT_SMALL);
        VBox progressBox = new VBox(4, progressBar, statusLabel);
        progressBox.setAlignment(Pos.CENTER_LEFT);
        progressBox.setVisible(false);
        progressBox.managedProperty().bind(progressBox.visibleProperty());
        progressBox.visibleProperty().bind(progressBar.progressProperty().isNotEqualTo(0, 0));
        cancelButton.getStyleClass().add(Styles.DANGER);
        cancelButton.setOnAction(e -> {
            if (currentTask != null) {
                currentTask.cancel(); // le moteur le verra via isCancelled() à l'image suivante
            }
        });
        showOnlyWhen(cancelButton, cancelButton.disableProperty().not());
        cancelButton.setDisable(true);
        openButton.setDisable(true);
        showOnlyWhen(openButton, openButton.disableProperty().not());
        openButton.setOnAction(e -> hostServices.showDocument(lastOutput.toUri().toString()));
        launchButton.getStyleClass().addAll(Styles.ACCENT, Styles.LARGE);
        launchButton.setDefaultButton(true);
        launchButton.setOnAction(e -> launch());
        // 10 — on ne peut lancer que si la vidéo et le texte sont choisis (le bouton se grise tout seul).
        missingFile = input.isNull().or(credits.isNull()).or(output.isNull());
        launchButton.disableProperty().bind(missingFile);

        HBox bar = new HBox(14, exportBox, new Spacer(), progressBox, cancelButton, openButton, launchButton);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12, 18, 12, 18));
        bar.setStyle("-fx-background-color: -color-bg-subtle;"
                + " -fx-border-color: -color-border-default transparent transparent transparent;");
        return bar;
    }

    // =================================================================================== aperçu en direct

    /** Branche tous les réglages sur le recalcul de l'aperçu. */
    private void wireLivePreview() {
        previewDelay.setOnFinished(e -> startPreview());
        // Un réglage modifié = un aperçu redemandé. Le délai regroupe les changements rapprochés (curseur glissé).
        for (javafx.beans.Observable o : List.<javafx.beans.Observable>of(input, credits, fontSlider.valueProperty(),
                colorPicker.valueProperty(), fontCombo.valueProperty(), darkenSwitch.selectedProperty(),
                perspectiveToggle.selectedProperty(), narrationSwitch.selectedProperty(),
                audioSwitch.selectedProperty())) {
            o.addListener(obs -> requestPreview());
        }
        durationSlider.valueProperty().addListener((obs, old, v) -> {
            if (!updating) {
                durationAuto = false; // l'utilisateur a choisi sa durée : on ne la change plus à sa place
                requestPreview();
            }
        });
    }

    /** (Re)lance le compte à rebours : l'aperçu sera calculé 0,25 s après la DERNIÈRE demande. */
    void requestPreview() {
        if (input.get() == null || credits.get() == null || isRendering()) {
            return;
        }
        previewDelay.playFromStart();
    }

    /**
     * Lance le calcul dans une Task. Un seul calcul à la fois : si une demande arrive pendant un calcul, on note
     * qu'il faudra recommencer (previewPending) au lieu d'empiler des threads qui se termineraient dans le désordre.
     */
    private void startPreview() {
        if (previewRunning) {
            previewPending = true;
            return;
        }
        previewRunning = true;
        previewBusy.setVisible(true);
        // On copie l'état des contrôles MAINTENANT (thread JavaFX) : la Task ne doit pas lire les contrôles.
        RenderSettings settings = baseSettings();
        boolean autoDuration = durationAuto;
        double chosenDuration = durationSlider.getValue();
        double speedForAuto = preferredSpeed;
        boolean autoTime = timeAuto;
        double chosenTime = previewTime;

        Task<PreviewResult> task = new Task<>() {
            @Override
            protected PreviewResult call() throws Exception {
                VideoProcessor.Analysis a = VideoProcessor.analyze(settings);
                double dur = creditsDuration(a, autoDuration, chosenDuration, speedForAuto);
                double speed = a.speedForDuration(dur);
                double start = Math.max(0, a.video().durationSeconds() - dur);
                // Par défaut on montre le générique vers le milieu de son passage : c'est là qu'on le voit le mieux.
                double t = autoTime ? start + 0.45 * dur : Math.min(chosenTime, a.video().durationSeconds());
                Mat frame = new VideoProcessor().preview(settings.withSpeed(speed), t);
                try {
                    FfmpegRunner ffmpeg = new FfmpegRunner();
                    boolean ffmpegOk = ffmpeg.isAvailable();
                    boolean audio = ffmpegOk && ffmpeg.hasAudio(settings.inputVideo());
                    return new PreviewResult(ImageConverter.toFxImage(frame), a, dur, speed, start, t, audio,
                            ffmpegOk);
                } finally {
                    frame.release(); // mémoire native OpenCV : libérée dès que l'image JavaFX est faite
                }
            }
        };
        task.setOnSucceeded(e -> previewDone(task.getValue(), null));
        task.setOnFailed(e -> previewDone(null, task.getException()));
        Thread thread = new Thread(task, "apercu");
        thread.setDaemon(true);
        thread.start();
    }

    /** Sur le thread JavaFX : affiche le résultat (ou l'erreur), puis relance si une demande est arrivée entre-temps. */
    private void previewDone(PreviewResult r, Throwable error) {
        previewRunning = false;
        previewBusy.setVisible(false);
        if (previewPending) {
            previewPending = false;
            startPreview(); // le résultat est déjà dépassé : inutile de l'afficher
            return;
        }
        liveMessages.getChildren().clear();
        if (error != null) {
            lastPreview = null;
            previewImage.setImage(null);
            placeholder.setVisible(true);
            placeholder.setText("Aperçu impossible");
            liveMessages.getChildren().add(message(Styles.DANGER, "Impossible d'afficher l'aperçu",
                    Dialogs.userMessage(error)));
            return;
        }
        lastPreview = r;
        placeholder.setVisible(false);
        previewImage.setImage(r.image());
        double videoDuration = r.analysis().video().durationSeconds();
        // La durée choisie ne peut jamais dépasser la vidéo : le curseur va de 3 s (ou moins) à la durée de la vidéo.
        updating = true;
        durationSlider.setMin(Math.min(3, videoDuration));
        durationSlider.setMax(Math.max(durationSlider.getMin() + 0.1, videoDuration));
        durationSlider.setValue(r.creditsDuration());
        updating = false;
        previewTime = r.time();
        timeline.durationProperty().set(videoDuration);
        timeline.creditsStartProperty().set(r.creditsStart());
        timeline.creditsEndProperty().set(videoDuration);
        timeline.timeProperty().set(r.time());
        previewInfo.setText(String.format(Locale.FRANCE, "Le texte défile à %.0f px/s et met %.1f s à traverser"
                + " l'écran.", r.speed(), r.analysis().video().height() / r.speed()));
        liveMessages.getChildren().addAll(liveAdvice(r));
        if (onPreviewReady != null) {
            Runnable hook = onPreviewReady;
            onPreviewReady = null;
            hook.run();
        }
    }

    /**
     * Conseils calculés en direct : on prévient AVANT le rendu de ce qui donnerait un résultat décevant, en disant
     * comment le corriger. (Le générique coupé n'existe plus : la durée est bornée par celle de la vidéo.)
     */
    List<Node> liveAdvice(PreviewResult r) {
        List<Node> list = new ArrayList<>();
        VideoProcessor.Analysis a = r.analysis();
        double videoDuration = a.video().durationSeconds();
        if (r.speed() > FAST_SPEED) {
            list.add(message(Styles.WARNING, "Texte très rapide",
                    String.format(Locale.FRANCE, "%.0f px/s : difficile à lire. Allongez la durée ou réduisez la"
                            + " taille du texte.", r.speed())));
        }
        if (narrationSwitch.isSelected() && a.minLineGap() > 0) {
            // Une voix lit ≈ 2 s par ligne ; deux lignes espacées de « gap » px passent à gap / v s d'écart.
            double maxSpeed = a.minLineGap() / SECONDS_PER_SPOKEN_LINE;
            if (r.speed() > maxSpeed) {
                double needed = a.durationAtSpeed(maxSpeed);
                String fix = needed <= videoDuration
                        ? String.format(Locale.FRANCE, "Pour qu'elle suive, mettez la durée à %.0f s au moins.", needed)
                        : "Même sur toute la vidéo ce serait trop rapide : espacez les lignes ou raccourcissez le texte.";
                list.add(message(Styles.WARNING, "La voix aura du retard sur le texte",
                        "Une voix lit environ une ligne toutes les 2 s. " + fix));
            }
        }
        if (!r.ffmpeg()) {
            list.add(message(Styles.WARNING, "ffmpeg n'est pas installé",
                    "Sans lui : pas de son, pas de WebM/GIF ni de narration. Installez-le avec « brew install ffmpeg »."));
        } else if (audioSwitch.isSelected() && !r.hasAudio()) {
            list.add(message(Styles.ACCENT, "Cette vidéo n'a pas de son",
                    "La vidéo produite sera muette" + (narrationSwitch.isSelected() ? ", à part la voix." : ".")));
        }
        return list;
    }

    /**
     * Durée du générique (s) : choisie par l'utilisateur, ou automatique (le temps de traverser l'écran à la vitesse
     * préférée). Dans les deux cas, jamais plus que la vidéo : c'est ce qui rend le « générique coupé » impossible.
     */
    static double creditsDuration(VideoProcessor.Analysis a, boolean auto, double chosen, double preferredSpeed) {
        double videoDuration = a.video().durationSeconds();
        double wanted = auto ? a.durationAtSpeed(preferredSpeed) : chosen;
        return Math.max(Math.min(0.5, videoDuration), Math.min(wanted, videoDuration));
    }

    private static Message message(String style, String title, String text) {
        Message m = new Message(title, text);
        m.getStyleClass().add(style);
        return m;
    }

    // =================================================================================== fichiers

    private void chooseInput() {
        File f = chooser("Choisir la vidéo", new FileChooser.ExtensionFilter("Vidéos",
                VIDEO_EXTENSIONS.stream().map(e -> "*." + e).toList())).showOpenDialog(stage);
        if (f != null) {
            setInput(f.toPath());
        }
    }

    private void chooseCredits() {
        File f = chooser("Choisir le texte du générique", new FileChooser.ExtensionFilter("Texte", "*.txt"))
                .showOpenDialog(stage);
        if (f != null) {
            setCredits(f.toPath());
        }
    }

    /** Nouvelle vidéo : on affiche ce qu'on en sait, et durée + instant redeviennent automatiques. */
    void setInput(Path path) {
        try {
            VideoInfo info = VideoProcessor.probe(path);
            videoTile.show(path, String.format(Locale.FRANCE, "%d × %d · %.1f s · %.2f im/s", info.width(),
                    info.height(), info.durationSeconds(), info.fps()));
        } catch (Exception e) {
            Dialogs.warning(stage, "Vidéo illisible", Dialogs.userMessage(e));
            return;
        }
        durationAuto = true;
        timeAuto = true;
        input.set(path.toAbsolutePath());
        if (!outputChosen) {
            output.set(withExtension(defaultOutput(input.get()), selectedExtension()));
        }
    }

    void setCredits(Path path) {
        try {
            CreditsText text = new CreditsReader().read(path);
            long titles = text.lines().stream().filter(l -> l.title()).count();
            creditsTile.show(path, text.spokenLines().size() + " lignes, dont " + titles + " titres");
        } catch (Exception e) {
            Dialogs.warning(stage, "Texte illisible", Dialogs.userMessage(e));
            return;
        }
        credits.set(path.toAbsolutePath());
    }

    private void chooseOutput() {
        List<FileChooser.ExtensionFilter> filters = new ArrayList<>();
        for (String[] format : FORMATS) {
            filters.add(new FileChooser.ExtensionFilter(format[0], "*." + format[1]));
        }
        FileChooser fc = chooser("Enregistrer la vidéo sous", filters.toArray(FileChooser.ExtensionFilter[]::new));
        if (output.get() != null) {
            fc.setInitialFileName(output.get().getFileName().toString());
        }
        File f = fc.showSaveDialog(stage);
        if (f != null) {
            outputChosen = true;
            output.set(f.toPath());
            syncFormatWithOutput();
        }
    }

    static Path defaultOutput(Path input) {
        String name = input.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return input.resolveSibling(base + "-generique.mp4");
    }

    private static Path withExtension(Path file, String ext) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return file.resolveSibling((dot > 0 ? name.substring(0, dot) : name) + "." + ext);
    }

    private String selectedExtension() {
        return FORMATS.stream().filter(f -> f[0].equals(formatCombo.getValue())).findFirst().orElseThrow()[1];
    }

    /** 11.4 — Format choisi dans la liste → même nom de fichier, nouvelle extension. */
    private void applyFormatToOutput() {
        if (output.get() != null) {
            output.set(withExtension(output.get(), selectedExtension()));
        }
    }

    /** Extension de la sortie → format affiché dans la liste. */
    private void syncFormatWithOutput() {
        String name = output.get().toString().toLowerCase(Locale.ROOT);
        FORMATS.stream().filter(f -> name.endsWith("." + f[1])).findFirst()
                .ifPresent(f -> formatCombo.setValue(f[0]));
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
        if (input.get() != null && Files.isDirectory(input.get().getParent())) {
            fc.setInitialDirectory(input.get().getParent().toFile());
        }
        return fc;
    }

    // =================================================================================== réglages

    /** Les réglages lus dans les contrôles, SANS la vitesse (elle dépend de la durée et du texte, voir launch()). */
    RenderSettings baseSettings() {
        return RenderSettings.defaults(input.get(), credits.get(),
                        output.get() == null ? Path.of("sortie.mp4") : output.get())
                .withFontSize((int) Math.round(fontSlider.getValue()))
                .withMode(perspectiveToggle.isSelected() ? CreditsMode.PERSPECTIVE : CreditsMode.STRAIGHT)
                .withKeepAudio(audioSwitch.isSelected())
                .withTextColor(toAwt(colorPicker.getValue()))
                .withFontFamily(fontCombo.getValue())
                .withDarkenVideo(darkenSwitch.isSelected())
                .withNarration(narrationSwitch.isSelected());
    }

    /** 11.5 — Remplit les contrôles à partir de réglages chargés. La vitesse devient la « vitesse préférée ». */
    void applySettings(RenderSettings s) {
        if (Files.isRegularFile(s.inputVideo())) {
            setInput(s.inputVideo());
        }
        if (Files.isRegularFile(s.creditsFile())) {
            setCredits(s.creditsFile());
        }
        preferredSpeed = s.speedPxPerSec();
        durationAuto = true;
        fontSlider.setValue(s.fontSize());
        (s.mode() == CreditsMode.PERSPECTIVE ? perspectiveToggle : straightToggle).setSelected(true);
        audioSwitch.setSelected(s.keepAudio());
        colorPicker.setValue(toFx(s.textColor()));
        fontCombo.setValue(s.fontFamily());
        darkenSwitch.setSelected(s.darkenVideo());
        narrationSwitch.setSelected(s.narration());
        requestPreview();
    }

    private void resetSettings() {
        RenderSettings d = RenderSettings.defaults(Path.of(""), Path.of(""), Path.of(""));
        preferredSpeed = DEFAULT_SPEED;
        durationAuto = true;
        timeAuto = true;
        fontSlider.setValue(d.fontSize());
        perspectiveToggle.setSelected(true);
        audioSwitch.setSelected(true);
        colorPicker.setValue(toFx(d.textColor()));
        fontCombo.setValue(d.fontFamily());
        darkenSwitch.setSelected(false);
        narrationSwitch.setSelected(false);
        requestPreview();
    }

    private void saveSettingsAs() {
        FileChooser fc = chooser("Enregistrer les réglages", new FileChooser.ExtensionFilter("Réglages", "*.properties"));
        fc.setInitialFileName("reglages.properties");
        File f = fc.showSaveDialog(stage);
        if (f != null) {
            try {
                settingsStore.save(settingsForRender(), f.toPath());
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

    // =================================================================================== rendu (09.6 / 10)

    /**
     * Réglages complets pour le rendu : la vitesse est calculée à partir de la durée, exactement comme pour
     * l'aperçu (même analyse du texte), pour que la vidéo produite soit celle qu'on a vue.
     */
    RenderSettings settingsForRender() throws Exception {
        RenderSettings base = baseSettings();
        if (input.get() == null || credits.get() == null) {
            return base;
        }
        VideoProcessor.Analysis a = VideoProcessor.analyze(base);
        return base.withSpeed(a.speedForDuration(
                creditsDuration(a, durationAuto, durationSlider.getValue(), preferredSpeed)));
    }

    /** Valide puis lance le rendu dans un thread de fond. Accessible pour les essais automatisés. */
    void launch() {
        RenderSettings settings;
        try {
            settings = settingsForRender();
        } catch (Exception e) {
            Dialogs.warning(stage, "Impossible de lancer le rendu", Dialogs.userMessage(e));
            return;
        }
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

    private void start(RenderSettings settings) {
        // 11.5 — on mémorise les réglages de chaque rendu lancé (rechargés au prochain démarrage).
        try {
            settingsStore.save(settings, SettingsStore.defaultFile());
        } catch (Exception e) {
            LOG.log(Level.INFO, "Réglages non mémorisés", e);
        }
        renderMessages.getChildren().clear();
        openButton.setDisable(true);
        Instant startTime = Instant.now();

        VideoProcessor processor = new VideoProcessor();
        processor.setVoiceEngine(selectedVoice); // 12 — ignoré si la narration n'est pas demandée
        RenderTask task = new RenderTask(settings, processor,
                w -> renderMessages.getChildren().add(message(Styles.WARNING, "Pendant le rendu", w)));
        currentTask = task;

        // Liaisons : la barre et le texte d'état suivent la tâche ; les réglages sont grisés pendant le rendu.
        progressBar.progressProperty().bind(task.progressProperty());
        statusLabel.textProperty().bind(task.messageProperty());
        sidebar.disableProperty().bind(task.runningProperty());
        exportControls.disableProperty().bind(task.runningProperty());
        cancelButton.disableProperty().bind(task.runningProperty().not());
        // Pas de second rendu en parallèle : « Lancer » grisé tant que celui-ci tourne.
        launchButton.disableProperty().bind(missingFile.or(task.runningProperty()));

        // Ces trois callbacks s'exécutent sur le thread JavaFX : on peut y toucher aux contrôles.
        task.setOnSucceeded(e -> {
            finish();
            lastOutput = task.getValue();
            long seconds = java.time.Duration.between(startTime, Instant.now()).toSeconds();
            progressBar.setProgress(0);
            renderMessages.getChildren().add(0, message(Styles.SUCCESS, "Vidéo prête en " + seconds + " s",
                    lastOutput.toString()));
            openButton.setDisable(false);
        });
        task.setOnCancelled(e -> {
            finish();
            progressBar.setProgress(0);
            renderMessages.getChildren().add(0, message(Styles.ACCENT, "Rendu annulé", "Aucun fichier n'a été écrit."));
        });
        task.setOnFailed(e -> {
            finish();
            progressBar.setProgress(0);
            Throwable error = task.getException();
            if (error instanceof RenduAnnuleException) {
                renderMessages.getChildren().add(0, message(Styles.ACCENT, "Rendu annulé",
                        "Aucun fichier n'a été écrit."));
                return;
            }
            LOG.log(Level.WARNING, "Échec du rendu", error);
            // 10 — ffmpeg absent alors que le son est demandé : on propose de continuer sans le son.
            if (error instanceof FfmpegException && settings.keepAudio() && !new FfmpegRunner().isAvailable()) {
                if (Dialogs.confirm(stage, "ffmpeg est introuvable",
                        error.getMessage() + "\n\nContinuer sans la bande son ?")) {
                    audioSwitch.setSelected(false);
                    start(settings.withKeepAudio(false));
                }
                return;
            }
            renderMessages.getChildren().add(0, message(Styles.DANGER, "Le rendu a échoué",
                    Dialogs.userMessage(error)));
            Dialogs.error(stage, "Le rendu a échoué", error);
        });

        // 09.6 — le rendu tourne dans un thread SÉPARÉ. Daemon : il ne retient pas la fermeture de l'appli.
        Thread thread = new Thread(task, "rendu-video");
        thread.setDaemon(true);
        renderThread = thread;
        thread.start();
    }

    private boolean isRendering() {
        return currentTask != null && currentTask.isRunning();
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

    /** Défait les liaisons de la tâche terminée pour remettre l'interface dans son état normal. */
    private void finish() {
        progressBar.progressProperty().unbind();
        statusLabel.textProperty().unbind();
        sidebar.disableProperty().unbind();
        sidebar.setDisable(false);
        exportControls.disableProperty().unbind();
        exportControls.setDisable(false);
        cancelButton.disableProperty().unbind();
        cancelButton.setDisable(true);
        launchButton.disableProperty().bind(missingFile);
    }

    // =================================================================================== petits utilitaires

    /** Pour les essais automatisés et les captures d'écran de la doc (voir DevRun). */
    void prefill(Path video, Path text, Path out) {
        setInput(video);
        setCredits(text);
        outputChosen = true;
        output.set(out.toAbsolutePath());
        syncFormatWithOutput();
    }

    /** Exécute {@code hook} (une fois) dès que le prochain aperçu est affiché. */
    void whenPreviewReady(Runnable hook) {
        onPreviewReady = hook;
    }

    /** Instant de l'aperçu choisi par programme (comme un clic sur la frise). */
    void showTime(double seconds) {
        timeAuto = false;
        previewTime = seconds;
        requestPreview();
    }

    RenderTask currentTask() {
        return currentTask;
    }

    /** Texte de tous les messages affichés (pour DevRun). */
    String messagesText() {
        StringBuilder sb = new StringBuilder();
        for (VBox box : List.of(liveMessages, renderMessages)) {
            for (Node n : box.getChildren()) {
                if (n instanceof Message m) {
                    sb.append("[").append(m.getTitle()).append("] ").append(m.getDescription()).append(" ");
                }
            }
        }
        return sb.toString();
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

    /** Un nœud visible seulement si la condition est vraie ; caché, il ne prend plus de place (managed). */
    private static void showOnlyWhen(Node node, javafx.beans.value.ObservableBooleanValue condition) {
        node.visibleProperty().bind(condition);
        node.managedProperty().bind(condition);
    }

    private static Label sectionTitle(String text) {
        Label l = new Label(text.toUpperCase(Locale.FRANCE));
        l.getStyleClass().addAll(Styles.TEXT_SMALL, Styles.TEXT_MUTED, Styles.TEXT_BOLD);
        return l;
    }

    /** Un réglage : son nom au-dessus, le contrôle, et éventuellement une phrase d'aide en petit. */
    private static VBox field(String label, Node control, String... help) {
        Label l = new Label(label);
        l.getStyleClass().add(Styles.TEXT_BOLD);
        VBox box = new VBox(6, l, control);
        for (String h : help) {
            Label hl = new Label(h);
            hl.setWrapText(true);
            hl.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TEXT_SMALL);
            box.getChildren().add(hl);
        }
        return box;
    }

    private static HBox sliderRow(Slider slider, Label value) {
        value.setMinWidth(56);
        HBox.setHgrow(slider, Priority.ALWAYS);
        slider.setMaxWidth(Double.MAX_VALUE);
        HBox box = new HBox(10, slider, value);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }
}
