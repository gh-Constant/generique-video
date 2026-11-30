package fr.constant.generique.io;

import fr.constant.generique.error.FichierIntrouvableException;
import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.model.CreditLine;
import fr.constant.generique.model.CreditsText;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Lit le fichier texte du générique (étape 02).
 *
 * <p>Règles du format :</p>
 * <ul>
 *   <li>encodage UTF-8 (accents !) ; un éventuel BOM (ajouté par certains éditeurs Windows) est ignoré ;</li>
 *   <li>une ligne du fichier = une ligne du générique ; les espaces autour du texte sont retirés ;</li>
 *   <li>une ligne vide = un espacement (on la garde, plusieurs lignes vides = plus d'espace) ;</li>
 *   <li>une ligne qui commence par « # » = un titre (on enlève les « # » et les espaces) ;</li>
 *   <li>les lignes vides au début et à la fin du fichier sont ignorées.</li>
 * </ul>
 */
public class CreditsReader {

    /** Caractère invisible « BOM » que le Bloc-notes Windows met parfois au début des fichiers UTF-8. */
    private static final char BOM = '﻿';
    /** Espace insécable (U+00A0), fréquent dans un texte copié depuis Word ou une page web. */
    private static final char NBSP = '\u00A0';

    /**
     * @throws FichierIntrouvableException si le fichier n'existe pas / n'est pas lisible
     * @throws GeneriqueException          si le fichier est vide ou n'est pas en UTF-8
     */
    public CreditsText read(Path file) throws GeneriqueException {
        // 02.1 — même principe qu'à l'étape 01 : on vérifie nous-mêmes pour donner un message précis.
        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new FichierIntrouvableException("Le fichier de générique « " + file.toAbsolutePath()
                    + " » est introuvable ou n'est pas lisible.");
        }

        // 02.2 — lecture de tout le fichier, en précisant l'encodage (ne jamais compter sur celui par défaut).
        List<String> rawLines = readUtf8(file);

        // 02.3 — chaque ligne brute devient une CreditLine (texte nettoyé + « est-ce un titre ? »).
        List<CreditLine> lines = new ArrayList<>();
        for (String raw : rawLines) {
            lines.add(parseLine(raw));
        }

        // 02.4 — on enlève les lignes vides du début et de la fin (les vides du milieu sont de l'espacement voulu).
        List<CreditLine> trimmed = trimBlankEdges(lines);
        if (trimmed.isEmpty()) {
            throw new GeneriqueException("Le fichier de générique « " + file.getFileName()
                    + " » est vide : ajoutez au moins une ligne de texte.");
        }
        return new CreditsText(trimmed);
    }

    /** Lit toutes les lignes en UTF-8 et transforme les erreurs techniques en messages compréhensibles. */
    private static List<String> readUtf8(Path file) throws GeneriqueException {
        List<String> rawLines;
        try {
            // readAllLines découpe sur \n, \r\n (Windows) et \r : les fins de ligne n'apparaissent pas dans le texte.
            rawLines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
        } catch (CharacterCodingException e) {
            // Levée quand un octet ne forme pas un caractère UTF-8 valide : typiquement un « é » enregistré
            // en ISO-8859-1 / Windows-1252 (1 octet 0xE9 au lieu des 2 octets 0xC3 0xA9 de l'UTF-8).
            throw new GeneriqueException("Le fichier de générique « " + file.getFileName()
                    + " » n'est pas encodé en UTF-8. Ouvrez-le dans un éditeur de texte et réenregistrez-le"
                    + " en « UTF-8 ».", e);
        } catch (IOException e) {
            throw new GeneriqueException("Impossible de lire le fichier de générique « " + file.getFileName()
                    + " » : " + e.getMessage(), e);
        }

        // Le BOM n'est pas un espace pour Java (strip() ne l'enlève pas) : sans ce retrait, un « # Titre »
        // en première ligne ne serait pas reconnu comme titre, car la ligne commencerait par ﻿.
        if (!rawLines.isEmpty() && !rawLines.get(0).isEmpty() && rawLines.get(0).charAt(0) == BOM) {
            rawLines.set(0, rawLines.get(0).substring(1));
        }
        return rawLines;
    }

    /**
     * Transforme une ligne brute du fichier en CreditLine.
     * <pre>
     * "  Réalisation  " → CreditLine("Réalisation", false)
     * "#  Réalisation"  → CreditLine("Réalisation", true)
     * "## Sous-titre"   → CreditLine("Sous-titre",  true)
     * "#" ou "   "      → CreditLine("",            false)   (= ligne vide)
     * </pre>
     */
    static CreditLine parseLine(String raw) {
        // strip() (Java 11+) retire les espaces Unicode (cadratin, espace idéographique...), contrairement à trim().
        // MAIS pas l'espace insécable U+00A0 : Character.isWhitespace l'exclut exprès (« ne pas couper ici »).
        // Or un texte collé depuis un traitement de texte en contient souvent : on le change d'abord en espace normal.
        String text = raw.replace(NBSP, ' ').strip();
        if (text.startsWith("#")) {
            // On retire TOUS les « # » du début, puis les espaces qui suivent.
            int i = 0;
            while (i < text.length() && text.charAt(i) == '#') {
                i++;
            }
            String title = text.substring(i).strip();
            // Un « # » tout seul ne contient aucun texte : on le traite comme une ligne vide.
            return new CreditLine(title, !title.isEmpty());
        }
        return new CreditLine(text, false);
    }

    /** Renvoie la sous-liste sans les lignes vides du début et de la fin (liste vide si tout est vide). */
    static List<CreditLine> trimBlankEdges(List<CreditLine> lines) {
        int first = 0;
        while (first < lines.size() && lines.get(first).isBlank()) {
            first++;
        }
        int last = lines.size() - 1;
        while (last >= first && lines.get(last).isBlank()) {
            last--;
        }
        // subList(début inclus, fin EXCLUE) d'où le +1. Si tout est vide, first > last → liste vide.
        return lines.subList(first, last + 1);
    }
}
