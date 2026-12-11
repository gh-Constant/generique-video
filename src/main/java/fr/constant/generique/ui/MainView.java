package fr.constant.generique.ui;

import atlantafx.base.controls.ModalPane;
import atlantafx.base.controls.Spacer;
import atlantafx.base.controls.ToggleSwitch;
import atlantafx.base.theme.Styles;
import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.error.RenduAnnuleException;
import fr.constant.generique.io.CreditsReader;
import fr.constant.generique.model.CreditLine;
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
import fr.constant.generique.voice.VoiceSupport;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.HostServices;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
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
import org.opencv.core.Mat;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;

/**
 * Fenêtre principale, organisée comme un logiciel de création (voir docs/notions/interface-ergonomie.md) :
 *
 * <pre>
 *  Fichier  Édition  Affichage  Fenêtre  Aide                     ← barre de menus (celle du Mac en haut de l'écran)
 * ┌───────────────────────────────────────────────────────────────────────────────┐
 * │ ▤ film                                      ◧ ⬓ ◨   ● À jour   [ Exporter ] │ ← barre d'outils
 * ├ MÉDIAS ──────┬ [Aperçu] [film.mp4] [generique.txt ●] ─────┬ RÉGLAGES ───────┤
 * │ ┌──────────┐ │                                              │ ▾ DÉFILEMENT    │
 * │ │ ▶ image  │ │              aperçu / lecteur / éditeur      │   Forme, Durée  │
 * │ └──────────┘ │                                              │ ▾ TEXTE         │
 * │ ┌──────────┐ │  ⚠ conseil                                   │ ▾ VIDÉO ET SON  │
 * │ │  page    │ ├ FRISE ───────────────────────────── 9,0 s ─┤ ▸ VOIX          │
 * │ └──────────┘ │ Vidéo  ▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣        │                 │
 * │              │ Générique        [━━━━━━━━━━━━━━━━━]        │                 │
 * └──────────────┴──────────────────────────────────────────────┴─────────────────┘
 * </pre>
 *
 * <p>Trois idées : <b>on voit avant de lancer</b> (aperçu recalculé 0,25 s après chaque réglage),
 * <b>on ne peut pas casser la vidéo</b> (une durée bornée par la vidéo, la vitesse en est déduite),
 * <b>peu de texte, les détails quand on les demande</b> (infobulles, sections repliables, export dans une
 * feuille à part, options de voix seulement si elles servent).</p>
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
    /** La roue de chargement n'apparaît que si le calcul dure : sinon elle clignoterait à chaque réglage. */
    private static final Duration SPINNER_DELAY = Duration.millis(180);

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
    /** Sections de l'inspecteur repliées ou non : mémorisé comme la disposition des panneaux. */
    private static final Preferences PREFS = Preferences.userNodeForPackage(MainView.class).node("sections");

    private final Stage stage;
    private final HostServices hostServices;
    private final SettingsStore settingsStore = new SettingsStore();

    // ---- Les fichiers : des propriétés observables, pour que l'interface réagisse toute seule à leur changement.
    final ObjectProperty<Path> input = new SimpleObjectProperty<>();
    final ObjectProperty<Path> credits = new SimpleObjectProperty<>();
    final ObjectProperty<Path> output = new SimpleObjectProperty<>();
    /** Vrai si l'utilisateur a choisi la sortie lui-même (sinon elle suit la vidéo : film.mp4 → film-generique.mp4). */
    private boolean outputChosen;

    // ---- Contrôles (package-private : utilisés par DevRun, AppMenus et les tests).
    final MediaCard videoCard = new MediaCard(MediaCard.Kind.VIDEO, VIDEO_EXTENSIONS);
    final MediaCard creditsCard = new MediaCard(MediaCard.Kind.TEXT, List.of("txt"));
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

    // ---- Barre d'outils, onglets, aperçu, frise.
    private final Label docTitle = new Label();
    private final HBox statusChip = new HBox();
    private final Label statusChipText = new Label();
    final TabPane tabs = new TabPane();
    private final Tab previewTab = new Tab("Aperçu");
    final ImageView previewImage = new ImageView();
    private final StackPane previewWell = new StackPane();
    private final Label emptyTitle = new Label();
    private final Button pickVideo = new Button("Choisir une vidéo…", new FontIcon(Feather.FILM));
    private final Button pickText = new Button("Choisir le texte…", new FontIcon(Feather.FILE_TEXT));
    private final VBox emptyState = new VBox();
    /** Roue de chargement posée sur l'aperçu pendant son calcul. */
    private final StackPane loading = new StackPane();
    private final PauseTransition spinnerDelay = new PauseTransition(SPINNER_DELAY);
    final Timeline timeline = new Timeline();
    private final Label timeReadout = new Label();
    /** Conseils calculés en direct (trop rapide, pas de son…) et messages d'erreur d'aperçu. */
    final VBox adviceBox = new VBox(6);
    Workspace workspace;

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
    private boolean previewFailed;
    private PreviewResult lastPreview;
    private Runnable onPreviewReady;

    // ---- État du rendu.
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
        DockPanel media = new DockPanel("Médias", buildMediaPanel(), false, addMenu());
        Button reset = DockPanel.iconButton(new FontIcon(Feather.ROTATE_CCW), "Revenir aux réglages par défaut");
        reset.setOnAction(e -> resetSettings());
        DockPanel settings = new DockPanel("Réglages", buildInspector(), false, reset);
        timeReadout.getStyleClass().add("time-readout");
        DockPanel frise = new DockPanel("Frise", buildTimeline(), true, timeReadout);
        workspace = new Workspace(media, buildTabs(), frise, settings);

        BorderPane shell = new BorderPane(workspace.root());
        shell.setTop(new VBox(AppMenus.create(this), buildToolbar()));

        // La feuille d'export s'affiche PAR-DESSUS la fenêtre. ModalPane d'AtlantaFX : placé en premier (donc
        // derrière) il ne gêne pas les clics ; quand on l'affiche, il passe devant et assombrit le reste.
        modal.setPersistent(true); // un clic à côté ne ferme pas la feuille (on ne perd pas un rendu en cours)
        StackPane root = new StackPane(modal, shell);
        wireExportSheet();
        wireLivePreview();
        wireCards();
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

    /**
     * Barre d'outils : le logo et le nom du projet à gauche ; à droite, les boutons qui montrent/cachent les
     * panneaux (comme dans Xcode ou Final Cut), l'état, et le SEUL bouton coloré de la fenêtre : Exporter.
     */
    private Node buildToolbar() {
        ImageView logo = new ImageView(new Image(
                MainView.class.getResourceAsStream("/fr/constant/generique/logo.png"), 22, 22, true, true));
        docTitle.getStyleClass().add("doc-title");
        HBox left = new HBox(10, logo, docTitle);
        left.setAlignment(Pos.CENTER_LEFT);

        // Trois boutons comme dans Xcode : la même icône « barre latérale », tournée selon le côté du panneau.
        HBox panels = new HBox(2,
                panelToggle("Médias (⌥⌘1)", workspace.media, 0, false),
                panelToggle("Frise (⌥⌘3)", workspace.timeline, -90, false),
                panelToggle("Réglages (⌥⌘2)", workspace.settings, 0, true));
        panels.getStyleClass().add("panel-toggles");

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

        // Thème : un clic passe de clair à sombre (le menu Affichage › Apparence propose aussi « Système »).
        FontIcon themeIcon = new FontIcon(AppTheme.isDark() ? Feather.SUN : Feather.MOON);
        Button theme = new Button(null, themeIcon);
        theme.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, "panel-toggle");
        theme.setTooltip(new Tooltip("Thème clair / sombre"));
        theme.setFocusTraversable(false);
        theme.setOnAction(e -> AppTheme.set(AppTheme.isDark() ? AppTheme.Mode.CLAIR : AppTheme.Mode.SOMBRE));
        AppTheme.darkProperty().addListener((obs, old, dark) -> themeIcon.setIconCode(dark ? Feather.SUN : Feather.MOON));
        panels.getChildren().add(0, theme);

        HBox bar = new HBox(12, left, new Spacer(), panels, statusChip, exportButton);
        bar.getStyleClass().add("toolbar");
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    /** Bouton bascule lié (dans les deux sens) à « ce panneau est affiché ». */
    private static ToggleButton panelToggle(String name, DockPanel panel, double rotate, boolean mirror) {
        FontIcon i = new FontIcon(Feather.SIDEBAR); // barre à gauche ; tournée = en bas ; miroir = à droite
        i.setRotate(rotate);
        i.setScaleX(mirror ? -1 : 1);
        ToggleButton b = new ToggleButton(null, i);
        b.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, "panel-toggle");
        b.setTooltip(new Tooltip("Afficher / masquer : " + name));
        // Liaison BIDIRECTIONNELLE : cliquer le bouton ferme le panneau, et fermer le panneau (✕, menu
        // Fenêtre) relâche le bouton. Une seule vérité : shownProperty du panneau.
        b.selectedProperty().bindBidirectional(panel.shownProperty());
        b.setFocusTraversable(false);
        return b;
    }

    /** Panneau Médias : les deux fichiers du projet, avec une vraie vignette chacun. */
    private Node buildMediaPanel() {
        VBox cards = new VBox(14, videoCard, creditsCard);
        cards.getStyleClass().add("media-list");
        ScrollPane scroll = new ScrollPane(cards);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("panel-scroll");
        return scroll;
    }

    /** Bouton « + » du panneau Médias. */
    private Node addMenu() {
        MenuButton add = new MenuButton(null, new FontIcon(Feather.PLUS));
        add.getStyleClass().addAll(Styles.FLAT, Styles.BUTTON_ICON, "dock-button", "no-arrow");
        MenuItem video = new MenuItem("Ajouter une vidéo…", new FontIcon(Feather.FILM));
        video.setOnAction(e -> chooseInput());
        MenuItem text = new MenuItem("Ajouter un texte…", new FontIcon(Feather.FILE_TEXT));
        text.setOnAction(e -> chooseCredits());
        MenuItem create = new MenuItem("Nouveau texte de générique…", new FontIcon(Feather.FILE_PLUS));
        create.setOnAction(e -> newCreditsFile());
        add.getItems().addAll(video, text, create);
        add.setTooltip(new Tooltip("Ajouter"));
        return add;
    }

    /** Les onglets de l'espace de travail : l'aperçu (toujours là), puis les vidéos et textes ouverts. */
    private Node buildTabs() {
        previewTab.setClosable(false);
        previewTab.setGraphic(new FontIcon(Feather.EYE));
        previewTab.setContent(buildStage());
        previewTab.getStyleClass().add("doc-tab");
        tabs.getTabs().add(previewTab);
        tabs.getStyleClass().add("doc-tabs");
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.ALL_TABS);
        // La carte du fichier affiché dans l'onglet actif est surlignée dans le panneau Médias.
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, tab) -> markActiveCard());
        return tabs;
    }

    /** L'aperçu : l'image (ou l'invitation à déposer des fichiers), la roue de chargement, les conseils. */
    private Node buildStage() {
        // L'image s'adapte à la place disponible (en gardant ses proportions) : sa taille suit celle du cadre.
        previewImage.setPreserveRatio(true);
        previewImage.setSmooth(true);
        previewImage.fitWidthProperty().bind(previewWell.widthProperty().subtract(48));
        previewImage.fitHeightProperty().bind(previewWell.heightProperty().subtract(48));
        previewImage.getStyleClass().add("preview-image");

        ImageView logo = new ImageView(new Image(
                MainView.class.getResourceAsStream("/fr/constant/generique/logo.png"), 72, 72, true, true));
        logo.setOpacity(0.9);
        emptyTitle.getStyleClass().add("empty-title");
        pickVideo.setOnAction(e -> chooseInput());
        pickText.setOnAction(e -> chooseCredits());
        HBox picks = new HBox(8, pickVideo, pickText);
        picks.setAlignment(Pos.CENTER);
        emptyState.getChildren().setAll(logo, emptyTitle, picks);
        emptyState.getStyleClass().add("empty-state");
        emptyState.setAlignment(Pos.CENTER);

        ProgressIndicator spinner = new ProgressIndicator();
        spinner.getStyleClass().add("preview-spinner");
        loading.getChildren().add(spinner);
        loading.getStyleClass().add("loading");
        loading.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        loading.setVisible(false);
        loading.setMouseTransparent(true);
        spinnerDelay.setOnFinished(e -> {
            loading.setVisible(true);
            previewImage.setOpacity(0.55); // l'image d'avant reste visible, estompée : on sait ce qui change
        });

        adviceBox.getStyleClass().add("advice-box");
        adviceBox.setMaxHeight(Region.USE_PREF_SIZE);
        adviceBox.setPickOnBounds(false);
        StackPane.setAlignment(adviceBox, Pos.BOTTOM_CENTER);

        previewWell.getChildren().setAll(previewImage, emptyState, loading, adviceBox);
        previewWell.getStyleClass().add("preview-well");
        previewWell.setMinSize(0, 0);
        acceptDrops(previewWell);
        return previewWell;
    }

    /** On peut aussi déposer la vidéo ET le texte d'un coup sur l'aperçu : chaque fichier va à sa place. */
    private void acceptDrops(Region target) {
        target.setOnDragOver(e -> {
            if (e.getDragboard().hasFiles() && e.getDragboard().getFiles().stream().map(File::toPath)
                    .anyMatch(p -> videoCard.accepts(p) || creditsCard.accepts(p))) {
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
                if (videoCard.accepts(f.toPath())) {
                    setInput(f.toPath());
                    used = true;
                } else if (creditsCard.accepts(f.toPath())) {
                    setCredits(f.toPath());
                    used = true;
                }
            }
            e.setDropCompleted(used);
            e.consume();
        });
    }

    private Node buildTimeline() {
        timeline.setOnSeek(t -> {
            timeAuto = false;
            previewTime = t;
            timeline.timeProperty().set(t); // la tête de lecture bouge tout de suite, l'image suit après le calcul
            tabs.getSelectionModel().select(previewTab); // on veut voir l'instant choisi
            requestPreview();
        });
        timeline.voiceProperty().bind(narrationSwitch.selectedProperty());
        Tooltip.install(timeline, new Tooltip("Cliquez ou glissez pour voir un autre instant"));
        VBox box = new VBox(timeline);
        box.getStyleClass().add("timeline-box");
        return box;
    }

    /** Inspecteur : les réglages, en sections repliables. Les explications sont dans les infobulles. */
    private Node buildInspector() {
        // --- DÉFILEMENT : les 2 réglages qui changent le plus le résultat.
        ToggleGroup shape = new ToggleGroup();
        straightToggle.setToggleGroup(shape);
        perspectiveToggle.setToggleGroup(shape);
        perspectiveToggle.setSelected(true);
        keepOneSelected(shape); // un groupe de boutons bascule peut tout désélectionner : on l'empêche
        Label durationValue = new Label();
        durationValue.textProperty().bind(durationSlider.valueProperty().asString(Locale.FRANCE, "%.1f s"));
        Node scroll = section("Défilement", false,
                field("Forme", segmented(straightToggle, perspectiveToggle), null),
                sliderField("Durée", durationValue, durationSlider,
                        "Le générique se termine avec la vidéo : plus il dure, plus il défile lentement."));

        // --- TEXTE.
        Label fontValue = new Label();
        fontValue.textProperty().bind(fontSlider.valueProperty().asString("%.0f px"));
        fontCombo.getItems().setAll(fontFamilies());
        fontCombo.setValue("SansSerif");
        fontCombo.setVisibleRowCount(15);
        fontCombo.setMaxWidth(Double.MAX_VALUE);
        Node text = section("Texte", false,
                sliderField("Taille", fontValue, fontSlider, null),
                field("Couleur", colorRow(), null),
                field("Police", fontCombo, null));

        // --- VIDÉO ET SON.
        audioSwitch.setSelected(true);
        Node video = section("Vidéo et son", false,
                switchRow("Assombrir la vidéo", darkenSwitch, "Le texte ressort mieux sur une vidéo claire."),
                switchRow("Garder le son", audioSwitch, "La bande son de la vidéo est recopiée dans le résultat."));

        // --- VOIX (repliée au départ : option avancée). Les options n'apparaissent que si elles servent.
        voiceCombo.getItems().setAll(VOICE_SAY, VOICE_XTTS, VOICE_F5, VOICE_PIPER, VOICE_TEST);
        voiceCombo.setValue(SayVoiceEngine.french() != null ? VOICE_SAY : VOICE_TEST);
        voiceCombo.setMaxWidth(Double.MAX_VALUE);
        referenceField.setEditable(false);
        referenceField.setPromptText("Échantillon WAV (10–30 s)");
        HBox.setHgrow(referenceField, Priority.ALWAYS);
        Button chooseReference = new Button("Choisir…");
        chooseReference.setOnAction(e -> chooseReference());
        // Ce rappel-là reste écrit en toutes lettres : c'est une règle, pas une simple aide.
        Label consentHelp = styled(new Label("Uniquement la voix d'une personne qui a donné son accord."
                + " Jamais celle d'une personne connue."), "help");
        consentHelp.setWrapText(true);
        VBox cloneBox = new VBox(8, new HBox(8, referenceField, chooseReference), consentCheck, consentHelp);
        showOnlyWhen(cloneBox, Bindings.createBooleanBinding(() -> isCloning(voiceCombo.getValue()),
                voiceCombo.valueProperty()));
        VBox voiceBox = new VBox(10, field("Voix", voiceCombo, null), cloneBox);
        showOnlyWhen(voiceBox, narrationSwitch.selectedProperty());
        Node voice = section("Voix", true,
                switchRow("Lire le générique à voix haute", narrationSwitch,
                        "Une voix de synthèse lit chaque ligne au moment où elle passe à l'écran."),
                voiceBox);

        VBox content = new VBox(scroll, text, video, voice);
        content.getStyleClass().add("inspector");
        ScrollPane pane = new ScrollPane(content);
        pane.setFitToWidth(true);
        pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        pane.getStyleClass().add("panel-scroll");
        return pane;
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
        colorPicker.setTooltip(new Tooltip("Autre couleur"));
        row.getChildren().addAll(new Spacer(), colorPicker);
        return row;
    }

    // =================================================================================== médias et onglets

    /** Actions des deux cartes du panneau Médias. */
    private void wireCards() {
        videoCard.onChoose = this::chooseInput;
        videoCard.onFile = this::setInput;
        videoCard.onOpen = () -> openVideo(input.get());
        videoCard.onReveal = () -> reveal(input.get());
        videoCard.onRemove = () -> {
            input.set(null);
            videoCard.showEmpty();
            timeline.setFrames(null);
            clearPreview();
        };
        creditsCard.onChoose = this::chooseCredits;
        creditsCard.onFile = this::setCredits;
        creditsCard.onOpen = () -> openText(credits.get());
        creditsCard.onReveal = () -> reveal(credits.get());
        creditsCard.onRemove = () -> {
            credits.set(null);
            creditsCard.showEmpty();
            clearPreview();
        };
    }

    /** Ouvre (ou ressort) un onglet lecteur pour cette vidéo. */
    void openVideo(Path file) {
        if (file == null) {
            return;
        }
        for (Tab t : tabs.getTabs()) {
            if (t instanceof PlayerTab p && p.file.equals(file)) {
                tabs.getSelectionModel().select(t);
                return;
            }
        }
        PlayerTab tab = new PlayerTab(file, () -> hostServices.showDocument(file.toUri().toString()));
        tabs.getTabs().add(tab);
        tabs.getSelectionModel().select(tab);
    }

    /** Ouvre (ou ressort) un onglet éditeur pour ce texte. */
    void openText(Path file) {
        if (file == null) {
            return;
        }
        for (Tab t : tabs.getTabs()) {
            if (t instanceof EditorTab ed && ed.file.equals(file)) {
                tabs.getSelectionModel().select(t);
                return;
            }
        }
        try {
            EditorTab tab = new EditorTab(file, this::textSaved);
            // Onglet modifié : on demande avant de fermer (Enregistrer / Ne pas enregistrer / Annuler).
            tab.setOnCloseRequest(e -> {
                if (!confirmDiscard(tab)) {
                    e.consume();
                }
            });
            tabs.getTabs().add(tab);
            tabs.getSelectionModel().select(tab);
            tab.area.requestFocus();
        } catch (IOException e) {
            Dialogs.error(stage, "Texte illisible", e);
        }
    }

    /** Le texte vient d'être enregistré dans l'éditeur : on le relit (vignette, aperçu). */
    private void textSaved(Path file) {
        if (file.equals(credits.get())) {
            setCredits(file);
            requestPreview(); // même chemin qu'avant : il faut redemander l'aperçu nous-mêmes
        }
    }

    /** Vrai si on peut fermer cet onglet (non modifié, enregistré, ou modifications abandonnées). */
    private boolean confirmDiscard(EditorTab tab) {
        if (!tab.dirtyProperty().get()) {
            return true;
        }
        tabs.getSelectionModel().select(tab);
        return switch (Dialogs.askSave(stage, tab.file.getFileName().toString())) {
            case SAVE -> tab.save(this::textSaved);
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    /** Fermeture de la fenêtre : on vérifie chaque texte modifié. Faux = l'utilisateur a annulé. */
    public boolean confirmClose() {
        for (Tab t : List.copyOf(tabs.getTabs())) {
            if (t instanceof EditorTab ed && !confirmDiscard(ed)) {
                return false;
            }
        }
        for (Tab t : tabs.getTabs()) {
            if (t instanceof PlayerTab p) {
                p.dispose();
            }
        }
        return true;
    }

    /** Menu Fichier › Enregistrer (⌘S) : enregistre le texte de l'onglet actif. */
    void saveCurrent() {
        if (tabs.getSelectionModel().getSelectedItem() instanceof EditorTab ed) {
            ed.save(this::textSaved);
        }
    }

    /** Menu Fichier › Fermer l'onglet (⌘W). L'aperçu ne se ferme pas. */
    void closeCurrentTab() {
        Tab t = tabs.getSelectionModel().getSelectedItem();
        if (t == null || t == previewTab) {
            return;
        }
        if (t instanceof EditorTab ed && !confirmDiscard(ed)) {
            return;
        }
        if (t instanceof PlayerTab p) {
            p.dispose();
        }
        tabs.getTabs().remove(t);
    }

    void showPreviewTab() {
        tabs.getSelectionModel().select(previewTab);
    }

    private void markActiveCard() {
        Tab t = tabs.getSelectionModel().getSelectedItem();
        videoCard.setActive(t instanceof PlayerTab p && p.file.equals(input.get()));
        creditsCard.setActive(t instanceof EditorTab ed && ed.file.equals(credits.get()));
    }

    /** Afficher dans le Finder : on ouvre le dossier qui contient le fichier. */
    private void reveal(Path file) {
        if (file != null && file.getParent() != null) {
            hostServices.showDocument(file.getParent().toUri().toString());
        }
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
        setLoading(true);
        setChip("busy", "Calcul…");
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

    /** Roue de chargement : affichée seulement si le calcul dure plus de 180 ms (voir SPINNER_DELAY). */
    private void setLoading(boolean on) {
        if (on) {
            spinnerDelay.playFromStart();
            updateEmptyState();
        } else {
            spinnerDelay.stop();
            loading.setVisible(false);
            FadeTransition fade = new FadeTransition(Duration.millis(120), previewImage);
            fade.setToValue(1);
            fade.play();
        }
    }

    /** Sur le thread JavaFX : affiche le résultat (ou l'erreur), puis relance si une demande est arrivée entre-temps. */
    private void previewDone(PreviewResult r, Throwable error) {
        previewRunning = false;
        if (previewPending) {
            previewPending = false;
            startPreview(); // le résultat est déjà dépassé : inutile de l'afficher
            return;
        }
        setLoading(false);
        adviceBox.getChildren().clear();
        if (error != null) {
            lastPreview = null;
            previewFailed = true;
            previewImage.setImage(null);
            updateEmptyState();
            setChip("error", "Erreur");
            adviceBox.getChildren().add(advice("danger", "Aperçu impossible", Dialogs.userMessage(error)));
            return;
        }
        previewFailed = false;
        lastPreview = r;
        previewImage.setImage(r.image());
        updateEmptyState();
        if (!isRendering()) { // un aperçu qui finit pendant un rendu ne doit pas effacer « Rendu en cours »
            setChip("ok", "À jour");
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
        timeReadout.setText(MediaCard.clock(r.time()) + " / " + MediaCard.clock(videoDuration));
        Tooltip.install(durationSlider, new Tooltip(String.format(Locale.FRANCE,
                "Défilement : %.0f px/s", r.speed())));
        adviceBox.getChildren().addAll(liveAdvice(r));
        if (onPreviewReady != null) {
            Runnable hook = onPreviewReady;
            onPreviewReady = null;
            hook.run();
        }
    }

    /** Une source a été retirée : plus d'aperçu possible. */
    private void clearPreview() {
        lastPreview = null;
        previewFailed = false;
        previewImage.setImage(null);
        adviceBox.getChildren().clear();
        timeline.durationProperty().set(0);
        timeReadout.setText("");
        updateHeader();
    }

    /**
     * Conseils calculés en direct : on prévient AVANT le rendu de ce qui donnerait un résultat décevant, en disant
     * comment le corriger, en une ligne. (Le générique coupé n'existe plus : la durée est bornée par la vidéo.)
     */
    List<Node> liveAdvice(PreviewResult r) {
        List<Node> list = new ArrayList<>();
        VideoProcessor.Analysis a = r.analysis();
        double videoDuration = a.video().durationSeconds();
        if (r.speed() > FAST_SPEED) {
            list.add(advice("warning", "Texte très rapide", "allongez la durée ou réduisez la taille"));
        }
        if (narrationSwitch.isSelected() && a.minLineGap() > 0) {
            // Une voix lit ≈ 2 s par ligne ; deux lignes espacées de « gap » px passent à gap / v s d'écart.
            double maxSpeed = a.minLineGap() / SECONDS_PER_SPOKEN_LINE;
            if (r.speed() > maxSpeed) {
                double needed = a.durationAtSpeed(maxSpeed);
                list.add(advice("warning", "La voix sera en retard", needed <= videoDuration
                        ? String.format(Locale.FRANCE, "durée conseillée : %.0f s", Math.ceil(needed))
                        : "espacez les lignes ou raccourcissez le texte"));
            }
        }
        if (!r.ffmpeg()) {
            list.add(advice("warning", "ffmpeg manquant", "pas de son à l'export · brew install ffmpeg"));
        } else if (audioSwitch.isSelected() && !r.hasAudio()) {
            list.add(advice("info", "Vidéo sans son", null));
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

    /** Un conseil sur une ligne : icône, titre en gras, correction en gris. kind = warning, info ou danger. */
    private static Node advice(String kind, String title, String fix) {
        Ikon icon = switch (kind) {
            case "info" -> Feather.INFO;
            case "danger" -> Feather.ALERT_CIRCLE;
            default -> Feather.ALERT_TRIANGLE;
        };
        HBox box = new HBox(8, new FontIcon(icon), styled(new Label(title), "advice-title"));
        if (fix != null) {
            Label f = styled(new Label(fix), "advice-text");
            f.setWrapText(true);
            box.getChildren().add(f);
        }
        box.getStyleClass().addAll("advice", kind);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    /** Pastille d'état de la barre d'outils : ok (vert), busy (ambre), error (rouge), ou neutre. */
    private void setChip(String kind, String text) {
        statusChip.getStyleClass().removeAll("ok", "busy", "error");
        if (kind != null) {
            statusChip.getStyleClass().add(kind);
        }
        statusChipText.setText(text);
        statusChip.setVisible(text != null && !text.isEmpty());
    }

    /** Titre de la barre d'outils et de la fenêtre, selon les fichiers choisis. */
    private void updateHeader() {
        Path v = input.get();
        docTitle.setText(v == null ? "Sans titre" : baseName(v));
        stage.setTitle(v == null ? "Générique" : v.getFileName() + " — Générique");
        if (v == null || credits.get() == null) {
            setChip(null, "");
        }
        timeline.videoNameProperty().set(v == null ? "" : v.getFileName().toString());
        updateEmptyState();
        markActiveCard();
    }

    /** Écran vide : il dit CE QUI MANQUE et propose seulement le bouton utile. */
    private void updateEmptyState() {
        boolean ready = input.get() != null && credits.get() != null;
        boolean firstLoad = ready && previewImage.getImage() == null && !previewFailed; // la roue suffit
        boolean empty = previewImage.getImage() == null && !firstLoad;
        emptyState.setVisible(empty);
        previewImage.setVisible(previewImage.getImage() != null);
        pickVideo.setVisible(input.get() == null);
        pickVideo.setManaged(input.get() == null);
        pickText.setVisible(credits.get() == null);
        pickText.setManaged(credits.get() == null);
        if (input.get() == null && credits.get() == null) {
            emptyTitle.setText("Glissez une vidéo et un texte ici");
        } else if (input.get() == null) {
            emptyTitle.setText("Il manque la vidéo");
        } else if (credits.get() == null) {
            emptyTitle.setText("Il manque le texte du générique");
        } else {
            emptyTitle.setText("Aperçu impossible");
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

    /** Fichier › Nouveau texte : crée un .txt d'exemple, le choisit et l'ouvre dans l'éditeur. */
    void newCreditsFile() {
        FileChooser fc = chooser("Nouveau texte de générique", new FileChooser.ExtensionFilter("Texte", "*.txt"));
        fc.setInitialFileName("generique.txt");
        File f = fc.showSaveDialog(stage);
        if (f == null) {
            return;
        }
        try {
            Files.writeString(f.toPath(), """
                    # Titre du film

                    Réalisation
                    Votre nom

                    # Avec
                    Prénom Nom
                    Prénom Nom

                    Merci d'avoir regardé
                    """, StandardCharsets.UTF_8);
            setCredits(f.toPath());
            openText(f.toPath().toAbsolutePath());
        } catch (IOException e) {
            Dialogs.error(stage, "Fichier non créé", e);
        }
    }

    /** Nouvelle vidéo : vignette et images de la frise calculées en arrière-plan ; durée et instant redeviennent auto. */
    void setInput(Path path) {
        VideoInfo info;
        try {
            info = VideoProcessor.probe(path);
        } catch (Exception e) {
            Dialogs.warning(stage, "Vidéo illisible", Dialogs.userMessage(e));
            return;
        }
        Path abs = path.toAbsolutePath();
        String details = String.format(Locale.FRANCE, "%d × %d · %.1f s · %.0f im/s", info.width(), info.height(),
                info.durationSeconds(), info.fps());
        videoCard.showLoading(abs);
        timeline.setFrames(null);
        Task<Thumbnails.Set> thumbs = new Task<>() {
            @Override
            protected Thumbnails.Set call() {
                return Thumbnails.of(abs, 480, 24, 88);
            }
        };
        thumbs.setOnSucceeded(e -> {
            if (abs.equals(input.get())) { // entre-temps, l'utilisateur a peut-être choisi une autre vidéo
                videoCard.showVideo(abs, thumbs.getValue().poster(), info.durationSeconds(), details);
                timeline.setFrames(thumbs.getValue().strip());
            }
        });
        Thread t = new Thread(thumbs, "vignettes");
        t.setDaemon(true);
        t.start();

        durationAuto = true;
        timeAuto = true;
        input.set(abs);
        if (!outputChosen) {
            output.set(withExtension(defaultOutput(input.get()), selectedExtension()));
        }
        updateHeader();
    }

    void setCredits(Path path) {
        try {
            CreditsText text = new CreditsReader().read(path);
            long titles = text.lines().stream().filter(CreditLine::title).count();
            creditsCard.showText(path.toAbsolutePath(), text.lines().stream().map(CreditLine::text).toList(),
                    text.lines().stream().map(CreditLine::title).toList(),
                    text.spokenLines().size() + " lignes · " + titles + " titres");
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

    void resetSettings() {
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

    void saveSettingsAs() {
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

    void loadSettingsFrom() {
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
        // La vidéo produite s'ouvre DANS l'application (onglet lecteur), comme le ferait un logiciel de montage.
        exportSheet.onOpen = () -> {
            modal.hide();
            openVideo(lastOutput);
        };
        exportSheet.onReveal = () -> reveal(lastOutput);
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
            rows.add(new String[]{"Vidéo", String.format(Locale.FRANCE, "%d × %d · %s",
                    v.width(), v.height(), MediaCard.clock(v.durationSeconds()))});
            rows.add(new String[]{"Générique", String.format(Locale.FRANCE, "%.1f s, à la fin",
                    v.durationSeconds() - lastPreview.creditsStart())});
            rows.add(new String[]{"Son", !audioSwitch.isSelected() ? "Retiré"
                    : lastPreview.hasAudio() ? "Conservé" : "Aucun (vidéo muette)"});
        }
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
        Path dir = VoiceSupport.voiceDir().resolve("models");
        try (var files = Files.list(dir)) {
            return files.filter(f -> f.toString().endsWith(".onnx")).sorted().findFirst()
                    .orElse(dir.resolve("absent.onnx"));
        } catch (IOException e) {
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

        // Liaisons : la barre et le texte d'état suivent la tâche ; les panneaux sont grisés pendant le rendu.
        exportSheet.showRunning();
        exportSheet.progress.progressProperty().bind(task.progressProperty());
        exportSheet.status.textProperty().bind(task.messageProperty());
        workspace.media.disableProperty().bind(task.runningProperty());
        workspace.settings.disableProperty().bind(task.runningProperty());
        exportButton.disableProperty().bind(missingFile.or(task.runningProperty()));
        setChip("busy", "Rendu…");

        // Ces trois callbacks s'exécutent sur le thread JavaFX : on peut y toucher aux contrôles.
        task.setOnSucceeded(e -> {
            finish();
            lastOutput = task.getValue();
            long seconds = java.time.Duration.between(startTime, Instant.now()).toSeconds();
            exportSheet.showDone("Vidéo prête en " + seconds + " s", lastOutput.getFileName().toString()
                    + (warnings.isEmpty() ? "" : "\n\n" + String.join("\n", warnings)));
            setChip("ok", "Exportée");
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
            setChip("error", "Échec");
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
        setChip(null, "");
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
        for (DockPanel p : List.of(workspace.media, workspace.settings)) {
            p.disableProperty().unbind();
            p.setDisable(false);
        }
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

    HostServices hostServices() {
        return hostServices;
    }

    Stage stage() {
        return stage;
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

    /**
     * Une section repliable de l'inspecteur : « ▾ TITRE » puis ses réglages. Cliquer sur le titre la replie ;
     * l'état est mémorisé (Preferences). Les options avancées (la voix) commencent repliées.
     */
    private static Node section(String title, boolean foldedByDefault, Node... content) {
        FontIcon chevron = new FontIcon(Feather.CHEVRON_DOWN);
        Label label = styled(new Label(title.toUpperCase(Locale.FRANCE)), "section-label");
        HBox header = new HBox(6, chevron, label);
        header.getStyleClass().add("section-header");
        header.setAlignment(Pos.CENTER_LEFT);
        VBox body = new VBox(14);
        body.getChildren().addAll(content);
        body.getStyleClass().add("section-body");
        VBox box = new VBox(header, body);
        box.getStyleClass().add("section");

        String key = title.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        Runnable apply = () -> {
            boolean folded = PREFS.getBoolean(key, foldedByDefault);
            body.setVisible(!folded);
            body.setManaged(!folded);
            chevron.setRotate(folded ? -90 : 0); // ▸ replié, ▾ ouvert
        };
        header.setOnMouseClicked(e -> {
            PREFS.putBoolean(key, !PREFS.getBoolean(key, foldedByDefault));
            apply.run();
        });
        apply.run();
        return box;
    }

    /** Un réglage : son nom au-dessus, puis le contrôle. L'explication éventuelle est dans l'infobulle. */
    private static VBox field(String label, Node control, String help) {
        Label l = styled(new Label(label), "field-label");
        if (help != null) {
            l.setTooltip(new Tooltip(help));
        }
        return new VBox(6, l, control);
    }

    /** Un curseur : nom à gauche, valeur à droite, curseur dessous. */
    private static VBox sliderField(String label, Label value, Slider slider, String help) {
        value.getStyleClass().add("field-value");
        Label l = styled(new Label(label), "field-label");
        if (help != null) {
            l.setTooltip(new Tooltip(help));
        }
        HBox top = new HBox(l, new Spacer(), value);
        slider.setMaxWidth(Double.MAX_VALUE);
        return new VBox(2, top, slider);
    }

    /** Un interrupteur : nom à gauche, interrupteur à droite (comme dans les Réglages de macOS). */
    private static HBox switchRow(String label, ToggleSwitch toggle, String help) {
        Label l = styled(new Label(label), "field-label");
        l.setWrapText(true);
        if (help != null) {
            l.setTooltip(new Tooltip(help));
        }
        HBox row = new HBox(10, l, new Spacer(), toggle);
        row.setAlignment(Pos.CENTER_LEFT);
        // Cliquer sur le libellé bascule aussi l'interrupteur (zone de clic plus grande).
        l.setOnMouseClicked(e -> toggle.setSelected(!toggle.isSelected()));
        return row;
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
