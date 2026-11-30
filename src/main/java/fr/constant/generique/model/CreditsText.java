package fr.constant.generique.model;

import java.util.List;

/** Contenu complet du générique, ligne par ligne, tel que lu par CreditsReader. */
public record CreditsText(List<CreditLine> lines) {

    public CreditsText {
        lines = List.copyOf(lines);
    }

    /** Les lignes non vides, dans l'ordre (utile pour la narration IA). */
    public List<String> spokenLines() {
        return lines.stream().filter(l -> !l.isBlank()).map(CreditLine::text).toList();
    }
}
