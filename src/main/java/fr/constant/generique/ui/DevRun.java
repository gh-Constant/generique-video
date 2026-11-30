package fr.constant.generique.ui;

import javafx.application.Platform;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Pilotage de l'interface pour les essais automatisés et les captures d'écran de la documentation.
 * <pre>
 * mvn javafx:run -Djavafx.args="--fill v.mp4 g.txt out.mp4 --run --snapshot-mid mi.png --snapshot fin.png"
 * </pre>
 * Rien de tout ça n'est nécessaire pour utiliser l'application normalement.
 */
public final class DevRun {

    private DevRun() {
    }

    public static void handle(MainView view, Stage stage, List<String> args) {
        Path finalShot = null;
        Path midShot = null;
        boolean run = false;
        boolean cancelMid = false;
        double preview = -1;
        for (int i = 0; i < args.size(); i++) {
            switch (args.get(i)) {
                case "--fill" -> view.prefill(Path.of(args.get(++i)), Path.of(args.get(++i)), Path.of(args.get(++i)));
                case "--run" -> run = true;
                case "--cancel-mid" -> cancelMid = true;
                case "--snapshot" -> finalShot = Path.of(args.get(++i));
                case "--snapshot-mid" -> midShot = Path.of(args.get(++i));
                case "--straight" -> view.straightRadio.setSelected(true);
                case "--no-audio" -> view.audioCheck.setSelected(false);
                case "--darken" -> view.darkenCheck.setSelected(true);
                case "--theme" -> {   // ex. --theme Nord_Light (le « _ » remplace l'espace)
                    String name = args.get(++i).replace('_', ' ');
                    view.themeCombo.setValue(Themes.byName(name).getName());
                    Themes.apply(Themes.byName(name));
                }
                case "--narration" -> {
                    view.narrationCheck.setSelected(true);
                    // un mot-clé sans espace (les arguments de javafx.args sont découpés sur les espaces)
                    view.voiceCombo.setValue(switch (args.get(++i)) {
                        case "say" -> MainView.VOICE_SAY;
                        case "xtts" -> MainView.VOICE_XTTS;
                        default -> MainView.VOICE_TEST;
                    });
                }
                case "--preview" -> preview = Double.parseDouble(args.get(++i));
                default -> System.err.println("Option ignorée : " + args.get(i));
            }
        }
        Path end = finalShot;
        Path mid = midShot;
        boolean cancel = cancelMid;
        if (preview >= 0) {
            double t = preview;
            Platform.runLater(() -> {
                view.previewPane.setAnimated(false); // pas d'animation : la capture doit voir le panneau ouvert
                view.previewPane.setExpanded(true);
                view.previewSlider.setValue(t);
                view.previewImage.imageProperty().addListener((obs, old, img) -> {
                    if (end != null) {
                        Platform.runLater(() -> shootAndExit(stage, end));
                    }
                });
                view.computePreview();
            });
            return;
        }
        if (!run) {
            if (end != null) {
                Platform.runLater(() -> shootAndExit(stage, end));
            }
            return;
        }
        Platform.runLater(() -> {
            view.launch();
            RenderTask task = view.currentTask();
            if (task == null) {
                return;
            }
            if (cancel) {
                task.progressProperty().addListener((obs, old, p) -> {
                    if (p.doubleValue() >= 0.3 && task.isRunning()) {
                        task.cancel(); // comme un clic sur « Annuler »
                    }
                });
            }
            if (mid != null) {
                boolean[] done = {false};
                task.progressProperty().addListener((obs, old, p) -> {
                    if (!done[0] && p.doubleValue() >= 0.5) {
                        done[0] = true;
                        shoot(stage, mid);
                    }
                });
            }
            // Les gestionnaires « onSucceeded/onFailed » de MainView sont déjà posés ; on ajoute les nôtres après.
            task.stateProperty().addListener((obs, old, state) -> {
                if (state.toString().matches("SUCCEEDED|FAILED|CANCELLED")) {
                    System.out.println("État final : " + state + " — " + view.statusLabel.getText());
                    System.out.println("Messages : " + view.messages.getText().replace('\n', ' '));
                    if (end != null) {
                        Platform.runLater(() -> shootAndExit(stage, end));
                    } else {
                        Platform.exit();
                    }
                }
            });
        });
    }

    private static void shoot(Stage stage, Path png) {
        try {
            Snapshot.save(stage.getScene(), png);
            System.out.println("Capture : " + png.toAbsolutePath());
        } catch (IOException e) {
            System.err.println("Capture impossible : " + e.getMessage());
        }
    }

    private static void shootAndExit(Stage stage, Path png) {
        shoot(stage, png);
        Platform.exit();
    }
}
