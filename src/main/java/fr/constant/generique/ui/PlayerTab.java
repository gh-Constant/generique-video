package fr.constant.generique.ui;

import atlantafx.base.controls.Spacer;
import atlantafx.base.theme.Styles;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.nio.file.Path;

/**
 * Onglet « lecteur » : regarder une vidéo (la source, ou la vidéo exportée) sans quitter l'application.
 *
 * <p>JavaFX sait lire le MP4 H.264 + AAC (module javafx.media) : {@link Media} = le fichier,
 * {@link MediaPlayer} = la lecture (play, pause, position), {@link MediaView} = le nœud qui l'affiche. Les autres
 * formats (AVI Motion-JPEG, WebM, GIF…) ne sont pas lisibles par JavaFX : on le dit et on propose de les ouvrir
 * avec l'application du système.</p>
 *
 * <p>Libération : un MediaPlayer garde le fichier ouvert et un décodeur natif ; à la fermeture de l'onglet on
 * appelle {@code dispose()} (comme {@code release()} pour OpenCV).</p>
 */
final class PlayerTab extends Tab {

    final Path file;
    private MediaPlayer player;

    PlayerTab(Path file, Runnable openWithSystem) {
        super(file.getFileName().toString());
        this.file = file;
        setGraphic(new FontIcon(Feather.FILM));
        getStyleClass().add("doc-tab");

        StackPane screen = new StackPane();
        screen.getStyleClass().add("player-screen");
        VBox.setVgrow(screen, Priority.ALWAYS);
        try {
            player = new MediaPlayer(new Media(file.toUri().toString()));
        } catch (RuntimeException e) { // MediaException : format non pris en charge
            showUnsupported(screen, openWithSystem);
            setContent(screen);
            return;
        }
        MediaView view = new MediaView(player);
        view.setPreserveRatio(true);
        view.fitWidthProperty().bind(screen.widthProperty().subtract(32));
        view.fitHeightProperty().bind(screen.heightProperty().subtract(32));
        screen.getChildren().add(view);
        player.setOnError(() -> showUnsupported(screen, openWithSystem));

        // --- Barre de lecture : ▶︎  ━━━━●━━━━━  0:03 / 0:20
        FontIcon playIcon = new FontIcon(Feather.PLAY);
        Button play = new Button(null, playIcon);
        play.getStyleClass().addAll(Styles.BUTTON_CIRCLE, "play-button");
        play.setOnAction(e -> {
            if (player.getStatus() == MediaPlayer.Status.PLAYING) {
                player.pause();
            } else {
                if (player.getCurrentTime().greaterThanOrEqualTo(player.getTotalDuration())) {
                    player.seek(Duration.ZERO); // fini : on recommence au début
                }
                player.play();
            }
        });
        player.statusProperty().addListener((obs, old, s) ->
                playIcon.setIconCode(s == MediaPlayer.Status.PLAYING ? Feather.PAUSE : Feather.PLAY));
        player.setOnEndOfMedia(() -> player.pause());
        screen.setOnMouseClicked(e -> play.fire()); // clic sur l'image = lecture/pause, comme partout

        Slider position = new Slider(0, 1, 0);
        HBox.setHgrow(position, Priority.ALWAYS);
        Label time = new Label("0:00 / 0:00");
        time.getStyleClass().add("player-time");
        // La position suit la lecture… sauf pendant que l'utilisateur tire le curseur (sinon ils se battent).
        player.currentTimeProperty().addListener((obs, old, t) -> {
            double total = player.getTotalDuration().toSeconds();
            if (!position.isValueChanging() && total > 0) {
                position.setValue(t.toSeconds() / total);
            }
            time.setText(MediaCard.clock(t.toSeconds()) + " / " + MediaCard.clock(total));
        });
        position.valueProperty().addListener((obs, old, v) -> {
            if (position.isValueChanging() || position.isPressed()) {
                player.seek(player.getTotalDuration().multiply(v.doubleValue()));
            }
        });
        // La durée totale n'est connue qu'une fois le fichier analysé (« prêt ») : on l'affiche à ce moment-là.
        player.setOnReady(() -> time.setText("0:00 / " + MediaCard.clock(player.getTotalDuration().toSeconds())));
        HBox controls = new HBox(12, play, position, time, new Spacer(0));
        controls.getStyleClass().add("player-controls");
        controls.setAlignment(Pos.CENTER_LEFT);

        setContent(new VBox(screen, controls));
        setOnClosed(e -> dispose());
    }

    private static void showUnsupported(StackPane screen, Runnable openWithSystem) {
        Label title = new Label("Lecture impossible ici");
        title.getStyleClass().add("empty-title");
        Button open = new Button("Ouvrir avec l'application par défaut", new FontIcon(Feather.EXTERNAL_LINK));
        open.setOnAction(e -> openWithSystem.run());
        VBox box = new VBox(12, new FontIcon(Feather.FILM), title, open);
        box.getStyleClass().add("empty-state");
        box.setAlignment(Pos.CENTER);
        screen.getChildren().setAll(box);
    }

    /** Arrête la lecture et rend le fichier et le décodeur. */
    void dispose() {
        if (player != null) {
            player.dispose();
            player = null;
        }
    }
}
