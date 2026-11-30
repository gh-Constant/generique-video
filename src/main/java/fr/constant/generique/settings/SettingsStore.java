package fr.constant.generique.settings;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.model.RenderSettings;

import java.nio.file.Path;

/**
 * Sauvegarde / rechargement des réglages (option du sujet, étape 11) dans un fichier .properties.
 */
public class SettingsStore {

    /** Fichier par défaut : ~/.generique-video.properties */
    public static Path defaultFile() {
        return Path.of(System.getProperty("user.home"), ".generique-video.properties");
    }

    public void save(RenderSettings settings, Path file) throws GeneriqueException {
        // TODO étape 11.5 — java.util.Properties : setProperty("speed", ...), store(writer, commentaire)
        throw new UnsupportedOperationException("TODO étape 11.5 — voir docs/11-options.md");
    }

    public RenderSettings load(Path file) throws GeneriqueException {
        // TODO étape 11.5 — load puis reconstruire un RenderSettings (valeurs par défaut si clé absente)
        throw new UnsupportedOperationException("TODO étape 11.5 — voir docs/11-options.md");
    }
}
