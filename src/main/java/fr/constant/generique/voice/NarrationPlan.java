package fr.constant.generique.voice;

import java.util.List;

/**
 * Résultat de la planification (étape 12.4–12.5).
 *
 * @param clips         clips placés sur la timeline, dans l'ordre, sans chevauchement
 * @param shifted       nombre de clips retardés parce que le précédent n'était pas fini
 * @param dropped       lignes non lues car elles n'apparaîtraient qu'après la fin de la vidéo (générique coupé)
 * @param maxSpeed      vitesse de défilement (px/s) en dessous de laquelle AUCUN clip n'aurait besoin d'être
 *                      retardé (+∞ s'il n'y a qu'une ligne)
 */
public record NarrationPlan(List<NarrationClip> clips, int shifted, int dropped, double maxSpeed) {
}
