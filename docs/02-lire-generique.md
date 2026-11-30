# 02 — Lire le fichier de générique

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
- [ ] **02.1** Fichier absent ou illisible → `FichierIntrouvableException`
- [ ] **02.2** Lecture en UTF-8 ; `MalformedInputException` (fichier pas en UTF-8) → `GeneriqueException` lisible
- [ ] **02.3** Conversion de chaque ligne en `CreditLine` (titre si commence par `#`, retirer `#` et espaces)
- [ ] **02.4** Supprimer les lignes vides en tête/fin ; générique vide → `GeneriqueException`
- [ ] Retirer `@Disabled` de `CreditsReaderTest`, `mvn test` vert
- [ ] Ajouter un test à toi (ex. ligne `   #   Titre   `)

## Indices
- `String.strip()` gère aussi les espaces Unicode, contrairement à `trim()`.
- Les tabulations / espaces en début de ligne normale : à toi de choisir (garder ou `strip()`), mais documente le choix.

## Vérifier
```bash
mvn test -Dtest=CreditsReaderTest
```

## Questions possibles à l'oral
- Que se passe-t-il avec un fichier enregistré en ISO-8859-1 ? Comment le détectes-tu ?
