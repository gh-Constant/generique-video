package fr.constant.generique.ui;

import atlantafx.base.controls.ModalPane;
import atlantafx.base.controls.Spacer;
import atlantafx.base.controls.ToggleSwitch;
import atlantafx.base.theme.Styles;
import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.error.RenduAnnuleException;
import fr.constant.generique.io.CreditsReader;
import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.CreditsText;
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
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import org.opencv.core.Core;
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
 * Fenêtre principale, organisée comme un logiciel de montage (voir docs/notions/interface-ergonomie.md) :
 *
 * <pre>
 * ┌────────────┬──────────────────────────────────────────────┬──────────────────┐
 * │ ▣ Générique│ film · 1280×720 · 20,0 s   ● Aperçu à jour [Exporter] │ Réglages      ↺ │
 * │            ├──────────────────────────────────────────────┤ DÉFILEMENT       │
 * │ SOURCES    │                                              │ Forme [Droit|Persp]
 * │ 🎞 film.mp4 │               APERÇU (recalculé              │ Durée ───●── 12 s│
 * │ 📄 credits  │                tout seul)                    │ Taille ──●── 36  │
 * │            │  ⚠ conseils en direct                        │ APPARENCE        │
 * │            ├──────────────────────────────────────────────┤ Couleur ● ● ● ●  │
 * │            │ Vidéo     [━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━]   │ Police [ … ]     │
 * │ ⚙ Réglages │ Générique            [━━━━━━━━━━━━━━━━━━]    │ SON ET VOIX      │
 * │ [▣ ☀ ☾]    │ 81 px/s · traverse l'écran en 8,9 s          │ Garder le son [■]│
 * └────────────┴──────────────────────────────────────────────┴──────────────────┘
 *  barre latérale        scène d'aperçu + frise + barre d'état        inspecteur
 * </pre>
 *
 * <p>Trois idées : <b>on voit avant de lancer</b> (aperçu toujours là, recalculé 0,25 s après chaque réglage),
 * <b>on ne peut pas casser la vidéo</b> (on choisit une durée bornée par la vidéo, la vitesse en est déduite),
 * <b>peu de choses à la fois</b> (l'export est une feuille à part, les options de voix n'apparaissent que si
 * elles servent).</p>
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
    /** Couleurs proposées en un clic (la pipette permet n'importe quelle autre). */
    private static final List<Color> SWATCHES = List.of(toFx(RenderSettings.STAR_YELLOW), Color.WHITE,
            Color.web("#f35f43"), Color.web("#7dd3fc"), Color.web("#c4b5fd"));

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
    final SourceRow videoSource = new SourceRow(Feather.FILM, "Ajouter une vidéo", "Cliquez ou glissez un fichier",
            VIDEO_EXTENSIONS, this::chooseInput, this::setInput);
    final SourceRow creditsSource = new SourceRow(Feather.FILE_TEXT, "Ajouter le texte", "Un fichier .txt",
            List.of("txt"), this::chooseCredits, this::setCredits);
    final ToggleButton straightToggle = new ToggleButton("Droit");
    final ToggleButton perspectiveToggle = new ToggleButton("Perspective");
    final Slider durationSlider = new Slider(3, 60, 12);
    final Slider fontSlider = new Slider(16, 96, 36);
    final ColorPicker colorPicker = new ColorPicker(toFx(RenderSettings.STAR_YELLOW));
    final ComboBox<String> fontCombo = new ComboBox<>();
    final ToggleSwitch darkenSwitch = new ToggleSwitch();
    final ToggleSwitch audioSwitch = new ToggleSwitch();
    final ToggleSwitch narrationSwitch = new ToggleSwitch();
    final ComboBox<String> voiceCombo = new ComboBox<>();
    final TextField referenceField = new TextField();
    final CheckBox consentCheck = new CheckBox("J'ai l'accord de la personne enregistrée");
    final Button exportButton = new Button("Exporter", new FontIcon(Feather.DOWNLOAD));
    final ExportSheet exportSheet = new ExportSheet();
    private final ModalPane modal = new ModalPane();
    // ---- Barre d'outils, aperçu, frise, barre d'état.
    private final Label docTitle = new Label("Nouveau générique");
    private final Label docMeta = new Label("Ajoutez une vidéo et un texte pour commencer");
    private final HBox statusChip = new HBox();
    private final Label statusChipText = new Label();
    final ImageView previewImage = new ImageView();
    private final StackPane previewWell = new StackPane();
    private final Label emptyTitle = new Label();
    private final Label emptyText = new Label();
    private final VBox emptyState = new VBox();
    final Timeline timeline = new Timeline();
    private final Label timeReadout = new Label();
    private final Label speedInfo = new Label();
    private final Label engineInfo = new Label();
    /** Conseils calculés en direct (trop rapide, pas de son…) et messages d'erreur d'aperçu. */
    final VBox adviceBox = new VBox(6);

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
    private Node sidebar;
    private Node inspector;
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
        BorderPane workspace = new BorderPane();
        workspace.setTop(buildToolbar());
        workspace.setCenter(buildStage());
        workspace.setBottom(new VBox(buildTimelinePanel(), buildStatusBar()));

        BorderPane shell = new BorderPane();
        shell.setLeft(sidebar = buildSidebar());
        shell.setCenter(workspace);
        shell.setRight(inspector = buildInspector());

        // La feuille d'export s'affiche PAR-DESSUS la fenêtre. ModalPane d'AtlantaFX : placé en premier (donc
        // derrière) il ne gêne pas les clics ; quand on l'affiche, il passe devant et assombrit le reste.
        modal.setPersistent(true); // un clic à côté ne ferme pas la feuille (on ne perd pas un rendu en cours)
        StackPane root = new StackPane(modal, shell);
        wireExportSheet();
        wireLivePreview();
        // Raccourcis clavier, posés dès que la racine est dans une scène.
        root.sceneProperty().addListener((obs, old, scene) -> {
            if (scene != null) {
                installShortcuts(scene);
            }
        });
        // 11.5 — les réglages de la dernière fois sont rechargés au démarrage (s'ils existent).
        if (Files.isRegularFile(SettingsStore.defaultFile())) {
            try {
                applySettings(settingsStore.load(SettingsStore.defaultFile()));
            } catch (Exception e) {
                LOG.log(Level.INFO, "Réglages précédents illisibles, valeurs par défaut utilisées", e);
            }
        }
        updateHeader();
        return root;
    }

    private void installShortcuts(Scene scene) {
        // « Shortcut » = ⌘ sur Mac, Ctrl ailleurs.
        scene.getAccelerators().put(KeyCombination.valueOf("Shortcut+E"), this::openExport);
        scene.getAccelerators().put(KeyCombination.valueOf("Shortcut+O"), this::chooseInput);
        scene.getAccelerators().put(KeyCombination.valueOf("Shortcut+Shift+O"), this::chooseCredits);
    }

    /** Barre latérale sombre : la marque, les deux sources, puis réglages et thème en bas. */
    private Node buildSidebar() {
        ImageView icon = new ImageView(new Image(
                MainView.class.getResourceAsStream("/fr/constant/generique/icon-64.png"), 30, 30, true, true));
        Label name = styled(new Label("Générique"), "brand-name");
        Label sub = styled(new Label("Génériques de fin"), "brand-sub");
        HBox brand = new HBox(icon, new VBox(0, name, sub));
        brand.getStyleClass().add("brand");
        brand.setAlignment(Pos.CENTER_LEFT);

        MenuButton settingsMenu = new MenuButton("Réglages", new FontIcon(Feather.SETTINGS));
        MenuItem save = new MenuItem("Enregistrer les réglages…");
        save.setOnAction(e -> saveSettingsAs());
        MenuItem load = new MenuItem("Charger des réglages…");
        load.setOnAction(e -> loadSettingsFrom());
        MenuItem reset = new MenuItem("Revenir aux réglages par défaut");
        reset.setOnAction(e -> resetSettings());
        settingsMenu.getItems().addAll(save, load, reset);
        settingsMenu.setMinWidth(Region.USE_PREF_SIZE); // jamais « Régl… » : un libellé ne se coupe pas

        Region push = new Region();
        VBox.setVgrow(push, Priority.ALWAYS); // pousse les réglages tout en bas
        HBox bottom = new HBox(6, settingsMenu, new Spacer(), themeSwitch());
        bottom.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(brand, styled(new Label("SOURCES"), "side-label"), videoSource, creditsSource, push,
                bottom);
        box.getStyleClass().add("sidebar");
        box.setPrefWidth(250);
        box.setMinWidth(220);
        return box;
    }

    /** Trois boutons : comme le système / clair / sombre. Le choix est mémorisé par AppTheme. */
    private Node themeSwitch() {
        ToggleGroup group = new ToggleGroup();
        HBox box = new HBox();
        box.getStyleClass().add("theme-switch");
        Ikon[] icons = {Feather.MONITOR, Feather.SUN, Feather.MOON};
        for (AppTheme.Mode mode : AppTheme.Mode.values()) {
            ToggleButton b = new ToggleButton(null, new FontIcon(icons[mode.ordinal()]));
            b.setToggleGroup(group);
            b.setTooltip(new Tooltip("Thème : " + mode.label));
            b.setOnAction(e -> AppTheme.set(mode));
            b.setUserData(mode);
            box.getChildren().add(b);
        }
        // Le bouton enfoncé suit le mode courant, même s'il change ailleurs (au démarrage, par DevRun…).
        Runnable sync = () -> group.getToggles().forEach(t -> t.setSelected(t.getUserData() == AppTheme.modeProperty().get()));
        AppTheme.modeProperty().addListener((obs, old, m) -> sync.run());
        sync.run();
        keepOneSelected(group);
        return box;
    }

    /** Barre d'outils : le « document » en cours, son état, et le bouton principal. */
    private Node buildToolbar() {
        docTitle.getStyleClass().add("doc-title");
        docMeta.getStyleClass().add("doc-meta");
        Circle dot = new Circle(3.5);
        dot.getStyleClass().add("dot");
        statusChip.getChildren().addAll(dot, statusChipText);
        statusChip.getStyleClass().add("status-chip");
        statusChip.setAlignment(Pos.CENTER_LEFT);
        exportButton.getStyleClass().add(Styles.ACCENT);
        exportButton.setTooltip(new Tooltip("Exporter la vidéo (⌘E)"));
        exportButton.setOnAction(e -> openExport());
        // On ne peut exporter que si la vidéo et le texte sont choisis (le bouton se grise tout seul).
        missingFile = input.isNull().or(credits.isNull());
        exportButton.disableProperty().bind(missingFile);

        HBox bar = new HBox(new VBox(1, docTitle, docMeta), new Spacer(), statusChip, exportButton);
        bar.getStyleClass().add("toolbar");
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    /** La scène : l'aperçu (ou l'invitation à déposer des fichiers) puis les conseils. */
    private Node buildStage() {
        // L'image s'adapte à la place disponible (en gardant ses proportions) : sa taille suit celle du cadre.
        previewImage.setPreserveRatio(true);
        previewImage.setSmooth(true);
        previewImage.fitWidthProperty().bind(previewWell.widthProperty().subtract(32));
        previewImage.fitHeightProperty().bind(previewWell.heightProperty().subtract(32));

        StackPane emptyIcon = new StackPane(new FontIcon(Feather.UPLOAD));
        emptyIcon.getStyleClass().add("empty-icon");
        emptyTitle.getStyleClass().add("empty-title");
        emptyText.getStyleClass().add("empty-text");
        emptyText.setWrapText(true);
        emptyText.setMaxWidth(380);
        Button pickVideo = new Button("Choisir une vidéo…", new FontIcon(Feather.FILM));
        pickVideo.setOnAction(e -> chooseInput());
        Button pickText = new Button("Choisir le texte…", new FontIcon(Feather.FILE_TEXT));
        pickText.setOnAction(e -> chooseCredits());
        HBox picks = new HBox(8, pickVideo, pickText);
        picks.setAlignment(Pos.CENTER);
        emptyState.getChildren().setAll(emptyIcon, emptyTitle, emptyText, picks);
        emptyState.getStyleClass().add("empty-state");
        emptyState.setAlignment(Pos.CENTER);

        previewWell.getChildren().setAll(previewImage, emptyState);
        previewWell.getStyleClass().add("preview-well");
        previewWell.setMinSize(0, 0);
        VBox.setVgrow(previewWell, Priority.ALWAYS);
        acceptDrops(previewWell);

        VBox box = new VBox(previewWell, adviceBox);
        box.getStyleClass().add("stage-area");
        return box;
    }

    /** On peut aussi déposer la vidéo ET le texte d'un coup sur l'aperçu : chaque fichier va à sa place. */
    private void acceptDrops(Region target) {
        target.setOnDragOver(e -> {
            if (e.getDragboard().hasFiles() && e.getDragboard().getFiles().stream().map(File::toPath)
                    .anyMatch(p -> videoSource.accepts(p) || creditsSource.accepts(p))) {
                e.acceptTransferModes(TransferMode.COPY);
                if (!target.getStyleClass().contains("drag-over")) {
                    target.getStyleClass().add("drag-over");
                }
            }
            e.consume();
        });
        target.setOnDragExited(e -> target.getStyleClass().remove("drag-over"));
        target.setOnDragDropped(e -> {
            boolean used = false;
            for (File f : e.getDragboard().getFiles()) {
                if (videoSource.accepts(f.toPath())) {
                    setInput(f.toPath());
                    used = true;
                } else if (creditsSource.accepts(f.toPath())) {
                    setCredits(f.toPath());
                    used = true;
                }
            }
            e.setDropCompleted(used);
            e.consume();
        });
    }

    private Node buildTimelinePanel() {
        timeline.setOnSeek(t -> {
            timeAuto = false;
            previewTime = t;
            timeline.timeProperty().set(t); // la tête de lecture bouge tout de suite, l'image suit après le calcul
            requestPreview();
        });
        timeline.voiceProperty().bind(narrationSwitch.selectedProperty());
        timeReadout.getStyleClass().add("time-readout");
        Label hint = styled(new Label("Cliquez sur la frise pour voir un autre instant"), "help");
        HBox header = new HBox(12, styled(new Label("FRISE"), "panel-title"), new Spacer(), hint, timeReadout);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(header, timeline);
        panel.getStyleClass().add("timeline-panel");
        return panel;
    }

    private Node buildStatusBar() {
        engineInfo.setText("OpenCV " + Core.VERSION);
        HBox bar = new HBox(speedInfo, new Spacer(), engineInfo);
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    /** Inspecteur : tous les réglages, en trois sections courtes. */
    private Node buildInspector() {
        // --- DÉFILEMENT : les 3 réglages qui changent le plus le résultat.
        ToggleGroup shape = new ToggleGroup();
        straightToggle.setToggleGroup(shape);
        perspectiveToggle.setToggleGroup(shape);
        perspectiveToggle.setSelected(true);
        keepOneSelected(shape); // un groupe de boutons bascule peut tout désélectionner : on l'empêche
        Label durationValue = new Label();
        durationValue.textProperty().bind(durationSlider.valueProperty().asString(Locale.FRANCE, "%.1f s"));
        Label fontValue = new Label();
        fontValue.textProperty().bind(fontSlider.valueProperty().asString("%.0f px"));
        VBox scroll = section(Feather.MOVE, "Défilement",
                field("Forme", segmented(straightToggle, perspectiveToggle)),
                sliderField("Durée", durationValue, durationSlider,
                        "Se termine avec la vidéo : plus il dure, plus il défile lentement."),
                sliderField("Taille du texte", fontValue, fontSlider, null));

        // --- APPARENCE.
        fontCombo.getItems().setAll(fontFamilies());
        fontCombo.setValue("SansSerif");
        fontCombo.setVisibleRowCount(15);
        fontCombo.setMaxWidth(Double.MAX_VALUE);
        VBox look = section(Feather.DROPLET, "Apparence",
                field("Couleur du texte", colorRow()),
                field("Police", fontCombo),
                switchRow("Assombrir la vidéo", darkenSwitch, "Le texte ressort mieux sur une vidéo claire."));

        // --- SON ET VOIX : les options de voix n'apparaissent que si la narration est activée, et celles du
        //     clonage que si on clone une voix (moins de choses à l'écran = moins d'erreurs).
        audioSwitch.setSelected(true);
        voiceCombo.getItems().setAll(VOICE_SAY, VOICE_XTTS, VOICE_F5, VOICE_PIPER, VOICE_TEST);
        voiceCombo.setValue(SayVoiceEngine.french() != null ? VOICE_SAY : VOICE_TEST);
        voiceCombo.setMaxWidth(Double.MAX_VALUE);
        referenceField.setEditable(false);
        referenceField.setPromptText("Échantillon WAV (10–30 s de parole)");
        HBox.setHgrow(referenceField, Priority.ALWAYS);
        Button chooseReference = new Button("Choisir…");
        chooseReference.setOnAction(e -> chooseReference());
        Label consentHelp = styled(new Label("Uniquement la voix d'une personne qui a donné son accord. Jamais"
                + " celle d'une personne connue."), "help");
        consentHelp.setWrapText(true);
        VBox cloneBox = new VBox(8, new HBox(8, referenceField, chooseReference), consentCheck, consentHelp);
        showOnlyWhen(cloneBox, Bindings.createBooleanBinding(() -> isCloning(voiceCombo.getValue()),
                voiceCombo.valueProperty()));
        VBox voiceBox = new VBox(10, field("Voix", voiceCombo), cloneBox);
        showOnlyWhen(voiceBox, narrationSwitch.selectedProperty());
        VBox sound = section(Feather.VOLUME_2, "Son et voix",
                switchRow("Garder le son de la vidéo", audioSwitch, null),
                switchRow("Lire le générique à voix haute", narrationSwitch, null),
                voiceBox);

        Button reset = new Button(null, new FontIcon(Feather.ROTATE_CCW));
        reset.getStyleClass().addAll(Styles.FLAT, Styles.BUTTON_ICON);
        reset.setTooltip(new Tooltip("Revenir aux réglages par défaut"));
        reset.setOnAction(e -> resetSettings());
        HBox header = new HBox(styled(new Label("Réglages"), "inspector-title"), new Spacer(), reset);
        header.getStyleClass().add("inspector-header");
        header.setAlignment(Pos.CENTER_LEFT);

        ScrollPane pane = new ScrollPane(new VBox(scroll, look, sound));
        pane.setFitToWidth(true);
        pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(pane, Priority.ALWAYS);
        VBox box = new VBox(header, pane);
        box.getStyleClass().add("inspector");
        box.setPrefWidth(310);
        box.setMinWidth(290);
        return box;
    }

    /** Pastilles de couleur + pipette. La pastille entourée est celle qui correspond à la couleur actuelle. */
    private Node colorRow() {
        HBox row = new HBox(4);
        row.setAlignment(Pos.CENTER_LEFT);
        List<Button> swatches = new ArrayList<>();
        for (Color c : SWATCHES) {
            Circle dot = new Circle(8, c);
            dot.getStyleClass().add("swatch-dot");
            Button b = new Button(null, dot);
            b.getStyleClass().add("swatch");
            b.setOnAction(e -> colorPicker.setValue(c));
            swatches.add(b);
            row.getChildren().add(b);
        }
        Runnable mark = () -> {
            for (int i = 0; i < swatches.size(); i++) {
                swatches.get(i).getStyleClass().remove("selected");
                if (SWATCHES.get(i).equals(colorPicker.getValue())) {
                    swatches.get(i).getStyleClass().add("selected");
                }
            }
        };
        colorPicker.valueProperty().addListener((obs, old, v) -> mark.run());
        mark.run();
        row.getChildren().addAll(new Spacer(), colorPicker);
        return row;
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
        if (isRendering()) {
            return; // une demande programmée juste avant l'export : inutile pendant le rendu
        }
        if (previewRunning) {
            previewPending = true;
            return;
        }
        previewRunning = true;
        setChip("busy", "Calcul de l'aperçu…");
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
        if (previewPending) {
            previewPending = false;
            startPreview(); // le résultat est déjà dépassé : inutile de l'afficher
            return;
        }
        adviceBox.getChildren().clear();
        if (error != null) {
            lastPreview = null;
            previewImage.setImage(null);
            updateEmptyState();
            setChip("error", "Aperçu impossible");
            adviceBox.getChildren().add(advice("danger", "Impossible d'afficher l'aperçu",
                    Dialogs.userMessage(error)));
            return;
        }
        lastPreview = r;
        previewImage.setImage(r.image());
        updateEmptyState();
        if (!isRendering()) { // un aperçu qui finit pendant un rendu ne doit pas effacer « Rendu en cours »
            setChip("ok", "Aperçu à jour");
        }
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
        timeReadout.setText(String.format(Locale.FRANCE, "%.1f s / %.1f s", r.time(), videoDuration));
        speedInfo.setText(String.format(Locale.FRANCE, "Défilement %.0f px/s · traverse l'écran en %.1f s ·"
                        + " %d lignes", r.speed(), r.analysis().video().height() / r.speed(),
                r.analysis().lineCount()));
        engineInfo.setText("OpenCV " + Core.VERSION + "  ·  ffmpeg " + (r.ffmpeg() ? "installé" : "absent"));
        adviceBox.getChildren().addAll(liveAdvice(r));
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
            list.add(advice("warning", "Texte très rapide",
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
                list.add(advice("warning", "La voix aura du retard sur le texte",
                        "Une voix lit environ une ligne toutes les 2 s. " + fix));
            }
        }
        if (!r.ffmpeg()) {
            list.add(advice("warning", "ffmpeg n'est pas installé",
                    "Sans lui : pas de son, pas de WebM/GIF ni de narration. Installez-le avec « brew install ffmpeg »."));
        } else if (audioSwitch.isSelected() && !r.hasAudio()) {
            list.add(advice("info", "Cette vidéo n'a pas de son",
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

    /** Un conseil : icône + titre + phrase. kind = warning (ambre), info (neutre) ou danger (rouge). */
    private static Node advice(String kind, String title, String text) {
        Ikon icon = switch (kind) {
            case "info" -> Feather.INFO;
            case "danger" -> Feather.ALERT_CIRCLE;
            default -> Feather.ALERT_TRIANGLE;
        };
        Label t = styled(new Label(title), "advice-title");
        Label s = styled(new Label(text), "advice-text");
        s.setWrapText(true);
        VBox texts = new VBox(1, t, s);
        HBox.setHgrow(texts, Priority.ALWAYS);
        HBox box = new HBox(new FontIcon(icon), texts);
        box.getStyleClass().addAll("advice", kind);
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    /** Pastille d'état de la barre d'outils : ok (vert), busy (ambre), error (rouge), ou neutre. */
    private void setChip(String kind, String text) {
        statusChip.getStyleClass().removeAll("ok", "busy", "error");
        if (kind != null) {
            statusChip.getStyleClass().add(kind);
        }
        statusChipText.setText(text);
    }

    /** Titre de la barre d'outils, de la fenêtre et texte de l'écran vide selon les fichiers choisis. */
    private void updateHeader() {
        Path v = input.get();
        if (v == null) {
            docTitle.setText("Nouveau générique");
            docMeta.setText("Ajoutez une vidéo et un texte pour commencer");
            stage.setTitle("Générique vidéo");
            setChip(null, "Aucune vidéo");
        } else {
            docTitle.setText(baseName(v));
            docMeta.setText(videoSource.metaText() + (credits.get() == null ? "" : "  ·  "
                    + credits.get().getFileName()));
            stage.setTitle(v.getFileName() + " — Générique vidéo");
            if (credits.get() == null) {
                setChip(null, "Texte manquant");
            }
        }
        timeline.videoNameProperty().set(v == null ? "" : v.getFileName().toString());
        updateEmptyState();
    }

    private void updateEmptyState() {
        boolean empty = previewImage.getImage() == null;
        emptyState.setVisible(empty);
        previewImage.setVisible(!empty);
        if (input.get() == null && credits.get() == null) {
            emptyTitle.setText("Glissez une vidéo et un texte ici");
            emptyText.setText("Le générique défilera sur la fin de la vidéo. L'aperçu se met à jour à chaque"
                    + " réglage, sans rien lancer.");
        } else if (input.get() == null) {
            emptyTitle.setText("Il manque la vidéo");
            emptyText.setText("Ajoutez la vidéo sur laquelle le générique doit défiler.");
        } else if (credits.get() == null) {
            emptyTitle.setText("Il manque le texte du générique");
            emptyText.setText("Un fichier .txt : une ligne par ligne du générique, « # » devant un titre.");
        } else {
            emptyTitle.setText("Aperçu impossible");
            emptyText.setText("Le détail du problème est affiché en dessous.");
        }
    }

    // =================================================================================== fichiers

    void chooseInput() {
        File f = chooser("Choisir la vidéo", new FileChooser.ExtensionFilter("Vidéos",
                VIDEO_EXTENSIONS.stream().map(e -> "*." + e).toList())).showOpenDialog(stage);
        if (f != null) {
            setInput(f.toPath());
        }
    }

    void chooseCredits() {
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
            videoSource.show(path, String.format(Locale.FRANCE, "%d × %d · %.1f s · %.0f im/s", info.width(),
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
        updateHeader();
    }

    void setCredits(Path path) {
        try {
            CreditsText text = new CreditsReader().read(path);
            long titles = text.lines().stream().filter(l -> l.title()).count();
            creditsSource.show(path, text.spokenLines().size() + " lignes · " + titles + " titres");
        } catch (Exception e) {
            Dialogs.warning(stage, "Texte illisible", Dialogs.userMessage(e));
            return;
        }
        credits.set(path.toAbsolutePath());
        updateHeader();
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
        return input.resolveSibling(baseName(input) + "-generique.mp4");
    }

    private static String baseName(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static Path withExtension(Path file, String ext) {
        return file.resolveSibling(baseName(file) + "." + ext);
    }

    private String selectedExtension() {
        return FORMATS.stream().filter(f -> f[0].equals(exportSheet.formatCombo.getValue())).findFirst()
                .orElse(FORMATS.get(0))[1];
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
                .ifPresent(f -> exportSheet.formatCombo.setValue(f[0]));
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

    // =================================================================================== export (09.6 / 10)

    /** Branche les boutons de la feuille d'export sur la logique de cette classe. */
    private void wireExportSheet() {
        for (String[] f : FORMATS) {
            exportSheet.formatCombo.getItems().add(f[0]);
        }
        exportSheet.formatCombo.setValue(FORMATS.get(0)[0]);
        exportSheet.formatCombo.setOnAction(e -> applyFormatToOutput());
        exportSheet.outputName.textProperty().bind(Bindings.createStringBinding(
                () -> output.get() == null ? "—" : output.get().getFileName().toString(), output));
        exportSheet.changeOutput.setOnAction(e -> chooseOutput());
        exportSheet.onClose = () -> modal.hide();
        exportSheet.onExport = this::launch;
        exportSheet.onCancel = () -> {
            if (currentTask != null) {
                currentTask.cancel(); // le moteur le verra via isCancelled() à l'image suivante
            }
        };
        exportSheet.onOpen = () -> hostServices.showDocument(lastOutput.toUri().toString());
        exportSheet.onReveal = () -> hostServices.showDocument(lastOutput.getParent().toUri().toString());
    }

    /** Ouvre la feuille d'export sur l'étape « prête », avec le résumé de ce qui va être produit. */
    void openExport() {
        if (missingFile.get() || isRendering()) {
            return;
        }
        exportSheet.showReady(summary());
        modal.show(exportSheet);
    }

    /** Résumé lisible du rendu à venir, tiré du dernier aperçu (donc exactement ce qu'on a vu). */
    private List<String[]> summary() {
        List<String[]> rows = new ArrayList<>();
        if (lastPreview != null) {
            VideoInfo v = lastPreview.analysis().video();
            rows.add(new String[]{"Vidéo", String.format(Locale.FRANCE, "%d × %d · %.1f s · %.0f im/s",
                    v.width(), v.height(), v.durationSeconds(), v.fps())});
            rows.add(new String[]{"Générique", String.format(Locale.FRANCE, "de %.1f s à %.1f s · %.0f px/s",
                    lastPreview.creditsStart(), v.durationSeconds(), lastPreview.speed())});
            rows.add(new String[]{"Son", !audioSwitch.isSelected() ? "Retiré"
                    : lastPreview.hasAudio() ? "Conservé" : "La vidéo n'en a pas"});
        }
        rows.add(new String[]{"Forme", perspectiveToggle.isSelected() ? "Perspective" : "Droit"});
        rows.add(new String[]{"Voix", narrationSwitch.isSelected() ? voiceCombo.getValue() : "Aucune"});
        return rows;
    }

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

    /** Valide puis lance le rendu (bouton « Exporter » de la feuille). Accessible pour les essais automatisés. */
    void launch() {
        if (!modal.isDisplay()) {
            modal.show(exportSheet);
        }
        RenderSettings settings;
        try {
            settings = settingsForRender();
        } catch (Exception e) {
            exportSheet.showProblem("Impossible de lancer le rendu", Dialogs.userMessage(e), null, null);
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
            exportSheet.showProblem("Impossible de lancer le rendu", problem, null, null);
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
        Instant startTime = Instant.now();
        VideoProcessor processor = new VideoProcessor();
        processor.setVoiceEngine(selectedVoice); // 12 — ignoré si la narration n'est pas demandée
        List<String> warnings = new ArrayList<>();
        RenderTask task = new RenderTask(settings, processor, warnings::add);
        currentTask = task;

        // Liaisons : la barre et le texte d'état suivent la tâche ; le reste est grisé pendant le rendu.
        exportSheet.showRunning();
        exportSheet.progress.progressProperty().bind(task.progressProperty());
        exportSheet.status.textProperty().bind(task.messageProperty());
        sidebar.disableProperty().bind(task.runningProperty());
        inspector.disableProperty().bind(task.runningProperty());
        exportButton.disableProperty().bind(missingFile.or(task.runningProperty()));
        setChip("busy", "Rendu en cours");

        // Ces trois callbacks s'exécutent sur le thread JavaFX : on peut y toucher aux contrôles.
        task.setOnSucceeded(e -> {
            finish();
            lastOutput = task.getValue();
            long seconds = java.time.Duration.between(startTime, Instant.now()).toSeconds();
            exportSheet.showDone("Vidéo prête en " + seconds + " s", lastOutput.toString()
                    + (warnings.isEmpty() ? "" : "\n\n" + String.join("\n", warnings)));
            setChip("ok", "Vidéo exportée");
        });
        task.setOnCancelled(e -> cancelled());
        task.setOnFailed(e -> {
            finish();
            Throwable error = task.getException();
            if (error instanceof RenduAnnuleException) {
                cancelled();
                return;
            }
            LOG.log(Level.WARNING, "Échec du rendu", error);
            setChip("error", "Échec du rendu");
            // 10 — ffmpeg absent alors que le son est demandé : on propose de continuer sans le son.
            if (error instanceof FfmpegException && settings.keepAudio() && !new FfmpegRunner().isAvailable()) {
                exportSheet.showProblem("ffmpeg est introuvable", error.getMessage()
                        + " Vous pouvez exporter la vidéo sans la bande son.", "Exporter sans le son", () -> {
                    audioSwitch.setSelected(false);
                    start(settings.withKeepAudio(false));
                });
                return;
            }
            exportSheet.showProblem("Le rendu a échoué", Dialogs.userMessage(error), "Détails techniques",
                    () -> Dialogs.error(stage, "Le rendu a échoué", error));
        });

        // 09.6 — le rendu tourne dans un thread SÉPARÉ. Daemon : il ne retient pas la fermeture de l'appli.
        Thread thread = new Thread(task, "rendu-video");
        thread.setDaemon(true);
        renderThread = thread;
        thread.start();
    }

    private void cancelled() {
        finish();
        setChip(null, "Rendu annulé");
        exportSheet.showProblem("Rendu annulé", "Aucun fichier n'a été écrit.", "Recommencer", this::launch);
    }

    /**
     * Vrai entre le lancement du rendu et sa fin. On teste « pas encore fini » (isDone) plutôt que isRunning :
     * une Task ne passe à l'état RUNNING qu'un instant APRÈS thread.start() (le changement d'état est transmis
     * au thread JavaFX par Platform.runLater), et un aperçu pouvait se glisser dans ce petit trou.
     */
    private boolean isRendering() {
        return currentTask != null && !currentTask.isDone();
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
        exportSheet.progress.progressProperty().unbind();
        exportSheet.status.textProperty().unbind();
        sidebar.disableProperty().unbind();
        sidebar.setDisable(false);
        inspector.disableProperty().unbind();
        inspector.setDisable(false);
        exportButton.disableProperty().bind(missingFile);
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

    /** Texte de l'état du rendu et des conseils affichés (pour DevRun). */
    String statusText() {
        StringBuilder sb = new StringBuilder(statusChipText.getText()).append(" — ")
                .append(exportSheet.status.getText());
        for (Node n : adviceBox.getChildren()) {
            n.lookupAll(".label").forEach(l -> sb.append(" | ").append(((Label) l).getText()));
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

    /** Un groupe de boutons bascule où il reste toujours un choix (recliquer le choix actif ne le décoche pas). */
    private static void keepOneSelected(ToggleGroup group) {
        group.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null && old != null) {
                old.setSelected(true);
            }
        });
    }

    private static <T extends Node> T styled(T node, String styleClass) {
        node.getStyleClass().add(styleClass);
        return node;
    }

    /** Une section de l'inspecteur : titre en petites capitales, puis ses réglages. */
    private static VBox section(Ikon icon, String title, Node... content) {
        Label label = styled(new Label(title.toUpperCase(Locale.FRANCE), new FontIcon(icon)), "section-label");
        label.setGraphicTextGap(6);
        VBox box = new VBox(label);
        box.getChildren().addAll(content);
        box.getStyleClass().add("section");
        return box;
    }

    /** Un réglage : son nom au-dessus, puis le contrôle. */
    private static VBox field(String label, Node control) {
        return new VBox(6, styled(new Label(label), "field-label"), control);
    }

    /** Un curseur : nom à gauche, valeur à droite, curseur dessous, aide éventuelle en petit. */
    private static VBox sliderField(String label, Label value, Slider slider, String help) {
        value.getStyleClass().add("field-value");
        HBox top = new HBox(styled(new Label(label), "field-label"), new Spacer(), value);
        slider.setMaxWidth(Double.MAX_VALUE);
        VBox box = new VBox(4, top, slider);
        if (help != null) {
            Label h = styled(new Label(help), "help");
            h.setWrapText(true);
            box.getChildren().add(h);
        }
        return box;
    }

    /** Un interrupteur : nom à gauche, interrupteur à droite (comme dans les Réglages de macOS). */
    private static VBox switchRow(String label, ToggleSwitch toggle, String help) {
        Label l = styled(new Label(label), "field-label");
        l.setWrapText(true);
        HBox row = new HBox(10, l, new Spacer(), toggle);
        row.setAlignment(Pos.CENTER_LEFT);
        // Cliquer sur le libellé bascule aussi l'interrupteur (zone de clic plus grande).
        l.setOnMouseClicked(e -> toggle.setSelected(!toggle.isSelected()));
        VBox box = new VBox(2, row);
        if (help != null) {
            Label h = styled(new Label(help), "help");
            h.setWrapText(true);
            box.getChildren().add(h);
        }
        return box;
    }

    /** Contrôle segmenté : boutons collés dans un « creux », le choix actif en relief (voir generique.css). */
    private static HBox segmented(ToggleButton... buttons) {
        HBox box = new HBox();
        box.getStyleClass().add("segmented");
        for (ToggleButton b : buttons) {
            b.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(b, Priority.ALWAYS);
            box.getChildren().add(b);
        }
        return box;
    }
}
