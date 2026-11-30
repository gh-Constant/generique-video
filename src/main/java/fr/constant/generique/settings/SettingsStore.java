package fr.constant.generique.settings;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.model.CreditsMode;
import fr.constant.generique.model.RenderSettings;

import java.awt.Color;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Sauvegarde / rechargement des réglages (option du sujet, étape 11.5) dans un fichier .properties :
 * un simple fichier texte « clé=valeur », lisible et modifiable à la main.
 */
public class SettingsStore {

    /** Fichier par défaut : ~/.generique-video/reglages.properties (rechargé au démarrage). */
    public static Path defaultFile() {
        return Path.of(System.getProperty("user.home"), ".generique-video", "reglages.properties");
    }

    public void save(RenderSettings s, Path file) throws GeneriqueException {
        Properties p = new Properties();
        p.setProperty("video", s.inputVideo().toString());
        p.setProperty("generique", s.creditsFile().toString());
        p.setProperty("sortie", s.outputVideo().toString());
        p.setProperty("vitesse", Double.toString(s.speedPxPerSec()));
        p.setProperty("police.taille", Integer.toString(s.fontSize()));
        p.setProperty("police.famille", s.fontFamily());
        p.setProperty("couleur", String.format("#%06X", s.textColor().getRGB() & 0xFFFFFF));
        p.setProperty("forme", s.mode().name());
        p.setProperty("son", Boolean.toString(s.keepAudio()));
        p.setProperty("perspective.largeurHaut", Double.toString(s.topWidthRatio()));
        p.setProperty("perspective.fondu", Double.toString(s.fadeRatio()));
        p.setProperty("assombrir", Boolean.toString(s.darkenVideo()));
        p.setProperty("narration", Boolean.toString(s.narration()));
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            // Writer UTF-8 : sinon Properties.store échappe les accents en é (illisible à la main).
            try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                p.store(w, "Réglages de Générique vidéo");
            }
        } catch (IOException e) {
            throw new GeneriqueException("Impossible d'enregistrer les réglages dans « " + file + " ».", e);
        }
    }

    /**
     * Relit un fichier de réglages. Toute clé absente ou invalide garde sa valeur par défaut : un fichier ancien
     * ou modifié à la main ne doit jamais empêcher l'application de démarrer.
     */
    public RenderSettings load(Path file) throws GeneriqueException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException e) {
            throw new GeneriqueException("Impossible de lire les réglages « " + file + " ».", e);
        }
        RenderSettings d = RenderSettings.defaults(Path.of(p.getProperty("video", "")),
                Path.of(p.getProperty("generique", "")), Path.of(p.getProperty("sortie", "")));
        return d.withSpeed(number(p, "vitesse", d.speedPxPerSec()))
                .withFontSize((int) number(p, "police.taille", d.fontSize()))
                .withFontFamily(p.getProperty("police.famille", d.fontFamily()))
                .withTextColor(color(p.getProperty("couleur"), d.textColor()))
                .withMode(mode(p.getProperty("forme"), d.mode()))
                .withKeepAudio(Boolean.parseBoolean(p.getProperty("son", Boolean.toString(d.keepAudio()))))
                .withTopWidthRatio(number(p, "perspective.largeurHaut", d.topWidthRatio()))
                .withFadeRatio(number(p, "perspective.fondu", d.fadeRatio()))
                .withDarkenVideo(Boolean.parseBoolean(p.getProperty("assombrir", "false")))
                .withNarration(Boolean.parseBoolean(p.getProperty("narration", "false")));
    }

    private static double number(Properties p, String key, double fallback) {
        try {
            return Double.parseDouble(p.getProperty(key, "").trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static Color color(String value, Color fallback) {
        try {
            return value == null ? fallback : Color.decode(value.trim()); // « #FFD43B »
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static CreditsMode mode(String value, CreditsMode fallback) {
        try {
            return value == null ? fallback : CreditsMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
