package fr.constant.generique.voice;

import java.nio.file.Path;

/**
 * Une ligne du générique transformée en audio.
 *
 * @param text            texte prononcé
 * @param wav             fichier WAV généré
 * @param durationSeconds durée du WAV
 */
public record SpokenLine(String text, Path wav, double durationSeconds) {
}
