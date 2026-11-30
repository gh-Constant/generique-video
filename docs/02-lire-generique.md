# 02 — Lire le fichier de générique ✅

## Objectif
`CreditsReader.read(path)` renvoie un `CreditsText` ; les tests `CreditsReaderTest` passent.

## Notions
- Encodage UTF-8 : un « é » fait 2 octets ; lu avec le mauvais charset il devient « Ã© ».
- `java.nio.file.Files` : `isReadable`, `readAllLines(path, StandardCharsets.UTF_8)`.

## Fichiers
- `io/CreditsReader.java`, `model/CreditLine.java`, `model/CreditsText.java`
- `test/.../io/CreditsReaderTest.java`

## Format du fichier (défini par nous, à expliquer à l'oral)
| Dans le fichier | Résultat |
|---|---|
| `Réalisation` | ligne normale |
| `# Réalisation` | titre (plus gros/gras au rendu) |
| ligne vide | espacement |
| lignes vides au début / à la fin | ignorées |

## Checklist
- [x] **02.1** Fichier absent ou illisible → `FichierIntrouvableException`
- [x] **02.2** Lecture en UTF-8 ; `MalformedInputException` (fichier pas en UTF-8) → `GeneriqueException` lisible
- [x] **02.3** Conversion de chaque ligne en `CreditLine` (titre si commence par `#`, retirer `#` et espaces)
- [x] **02.4** Supprimer les lignes vides en tête/fin ; générique vide → `GeneriqueException`
- [x] Retirer `@Disabled` de `CreditsReaderTest`, `mvn test` vert
- [x] Ajouter un test à toi (ex. ligne `   #   Titre   `)

## Indices
- `String.strip()` gère aussi les espaces Unicode, contrairement à `trim()`.
- Les tabulations / espaces en début de ligne normale : à toi de choisir (garder ou `strip()`), mais documente le choix.

## Vérifier
```bash
mvn test -Dtest=CreditsReaderTest
```

## Questions possibles à l'oral
- Que se passe-t-il avec un fichier enregistré en ISO-8859-1 ? Comment le détectes-tu ?

---

## Solution expliquée (pour l'oral)

Code : [`CreditsReader`](../src/main/java/fr/constant/generique/io/CreditsReader.java).
Tests : [`CreditsReaderTest`](../src/test/java/fr/constant/generique/io/CreditsReaderTest.java) (10 tests).
Voir le résultat : `mvn -q compile exec:java -Dexec.args="credits samples/credits/generique-long.txt"`
(`[T]` = titre, `·` = ligne vide).

### 1. Le découpage en 4 temps
```java
vérifier le fichier        → FichierIntrouvableException
readUtf8(file)             → List<String>      (lignes brutes, BOM retiré)
parseLine(raw) pour chaque → List<CreditLine>  (texte nettoyé + titre ?)
trimBlankEdges(lines)      → sans les vides du début et de la fin, sinon « fichier vide »
```
Chaque petite méthode fait **une seule chose** et se teste facilement. `parseLine` et `trimBlankEdges` sont
`static` et sans effet de bord : même entrée → même sortie, toujours.

### 2. L'encodage : pourquoi préciser UTF-8
Un fichier texte n'est qu'une suite d'**octets** ; l'encodage dit comment les transformer en caractères.
« é » s'écrit `C3 A9` (2 octets) en UTF-8, mais `E9` (1 octet) en ISO-8859-1 (Latin-1, l'ancien standard Windows/Europe).
- `Files.readAllLines(file, StandardCharsets.UTF_8)` : on **impose** UTF-8 au lieu de dépendre de la configuration
  de la machine (qui peut différer entre ton Mac et le PC du jury).
- Si un octet ne forme pas un caractère UTF-8 valide (`E9` seul), Java lève `MalformedInputException`, une sous-classe
  de `CharacterCodingException`. On la transforme en message utile : « réenregistrez-le en UTF-8 ».
- On attrape `CharacterCodingException` **avant** `IOException` (c'en est une sous-classe) : Java impose l'ordre
  du plus précis au plus général, sinon le premier `catch` attraperait tout.

### 3. Le piège du BOM
Le Bloc-notes de Windows ajoute parfois au début des fichiers UTF-8 un caractère invisible, le **BOM** (`U+FEFF`).
Java ne l'enlève pas tout seul, et **`strip()` non plus** (ce n'est pas un « espace » pour Java). Résultat sans
correction : la 1re ligne `# Titre` devient `﻿# Titre`, qui ne commence plus par `#` → le titre n'est pas reconnu,
et un carré bizarre pourrait apparaître dans la vidéo. On le retire donc à la main sur la première ligne (test `bomUtf8Ignore`).

### 4. `parseLine` : les règles du format
| Ligne du fichier | Résultat | Pourquoi |
|---|---|---|
| `   Nom   ` | `Nom` | `strip()` : le texte sera centré au rendu, les espaces de bord n'ont pas de sens |
| `# Réalisation` | titre `Réalisation` | on retire le `#` puis les espaces qui suivent |
| `## Sous-titre` | titre `Sous-titre` | on retire **tous** les `#` du début (prépare un futur « sous-titre », voir idees.md) |
| `#` seul | ligne vide | un titre sans texte n'a pas de sens |
| (vide) | ligne vide | gardée : c'est de l'espacement voulu |

`strip()` plutôt que `trim()` : `trim()` ne retire que les caractères ≤ espace ASCII, `strip()` retire aussi les
espaces Unicode (cadratin, espace idéographique…). **Correction trouvée en relecture (étape 13)** : `strip()` ne
retire **pas** l'espace insécable U+00A0, que `Character.isWhitespace` exclut volontairement. Or un texte copié depuis
un traitement de texte en contient souvent : `parseLine` le remplace d'abord par un espace normal
(test `espacesInsecablesRetires`).
Les fins de ligne Windows (`\r\n`) sont déjà gérées par `readAllLines` (test `finsDeLigneWindows`).

### 5. `trimBlankEdges` : deux indices qui se rapprochent
```java
first avance tant que la ligne est vide   (depuis le début)
last  recule tant que la ligne est vide   (depuis la fin, sans dépasser first)
return lines.subList(first, last + 1);   // fin EXCLUE dans subList, d'où le + 1
```
Si tout est vide, `first` arrive à la taille de la liste et `subList(n, n)` est vide → « fichier vide ».
On ne touche pas aux lignes vides **du milieu** : trois lignes vides = trois fois plus d'espace dans le générique.

### 6. Ce que les essais ont montré
| Cas | Résultat |
|---|---|
| `generique-long.txt` | 36 lignes, 6 titres, 25 lignes de texte ; les 3 lignes vides consécutives sont conservées |
| `generique-accents.txt` | accents, `Æ Ð Ç œ`, guillemets « » et apostrophe typographique `’` lus correctement ; l'emoji 🎬 aussi (son **rendu** sera un problème à l'étape 05, pas sa lecture) |
| fichier enregistré en Latin-1 | « n'est pas encodé en UTF-8… réenregistrez-le » |
| fichier absent / dossier | « introuvable ou n'est pas lisible » |
| fichier avec seulement des vides et `#` | « est vide : ajoutez au moins une ligne » |

### Réponses aux questions d'oral
- **Fichier en ISO-8859-1 ?** Les lettres accentuées y sont codées sur un seul octet, invalide en UTF-8 : la lecture
  échoue avec `MalformedInputException`, qu'on transforme en message clair. On ne « devine » pas l'encodage
  (c'est peu fiable) : on impose UTF-8 et on le documente.
- **Pourquoi des tests ici ?** C'est du Java pur, sans vidéo : les tests sont instantanés et couvrent tous les cas
  du format. Le test `fichiersExemples` garantit en plus que les fichiers fournis restent valides.
