package fr.constant.generique.settings;

import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.RenderSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Étape 11.5 : sauvegarde et rechargement des réglages. */
class SettingsStoreTest {

    @TempDir
    Path dir;

    @Test
    void allerRetour() throws Exception {
        RenderSettings s = RenderSettings.defaults(Path.of("/v/film é.mp4"), Path.of("/g.txt"), Path.of("/o.webm"))
                .withSpeed(123).withFontSize(48).withFontFamily("Futura").withTextColor(new Color(0x12, 0x34, 0x56))
                .withMode(CreditsMode.PERSPECTIVE).withKeepAudio(false).withDarkenVideo(true);
        Path f = dir.resolve("r.properties");
        new SettingsStore().save(s, f);
        assertTrue(Files.readString(f).contains("film é.mp4"), "accents lisibles dans le fichier (UTF-8)");
        assertEquals(s, new SettingsStore().load(f), "un record se compare champ par champ avec equals");
    }

    @Test
    void valeursAbsentesOuInvalidesGardentLeDefaut() throws Exception {
        Path f = Files.writeString(dir.resolve("r.properties"), "vitesse=abc\ncouleur=pas-une-couleur\nforme=OBLIQUE\n");
        RenderSettings r = new SettingsStore().load(f);
        RenderSettings d = RenderSettings.defaults(Path.of(""), Path.of(""), Path.of(""));
        assertEquals(d.speedPxPerSec(), r.speedPxPerSec());
        assertEquals(d.textColor(), r.textColor());
        assertEquals(d.mode(), r.mode());
    }
}
