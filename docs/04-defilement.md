# 04 — Calcul du défilement

## Objectif
`ScrollCalculator` calcule la position du générique pour n'importe quel instant ; `ScrollCalculatorTest` est vert.

## Notions
Mouvement rectiligne uniforme : `position = position_initiale − vitesse × temps_écoulé`.
Repère image : **y = 0 en haut**, y augmente vers le bas. Le texte **monte** donc y **diminue**.

```
  t = tStart              t = milieu              t = fin
  ┌────────┐              ┌────────┐              ┌────────┐
  │ image  │              │ texte  │              │ image  │
  │        │              │ texte  │              │        │
  └────────┘ ← y = H      └────────┘              └────────┘
   texte                                     texte ← y = −hTexte (sorti en haut)
   texte
```

- distance à parcourir = `H + hTexte` (entrer complètement + sortir complètement)
- durée du défilement = `(H + hTexte) / vitesse`
- début = `durée vidéo − durée du défilement` (le générique finit pile avec la vidéo)
- `offsetY(t) = H − vitesse × (t − tStart)` pour `t ≥ tStart`

## Fichiers
- `render/ScrollCalculator.java`, `test/.../render/ScrollCalculatorTest.java`

## Checklist
- [ ] Retirer `@Disabled` de `ScrollCalculatorTest` → tout est rouge (normal : TDD)
- [ ] **04.1** Validation : vitesse ≤ 0, hauteurs ≤ 0 → `IllegalArgumentException`
- [ ] **04.2** `percentToPxPerSec` : 10 %/s d'une image de 720 px = 72 px/s
- [ ] **04.3** `scrollDuration()`
- [ ] **04.4** `startTime()` (jamais négatif) et `isTruncated()`
- [ ] **04.5** `offsetY(t)` (avant le début : le texte reste sous l'image)
- [ ] **04.6** `isVisible(t)` : au moins 1 pixel dans `[0, H[`
- [ ] Tous les tests verts (sauf `fonctionInverse`, pour l'étape 12 — tu peux la faire maintenant si tu veux)

## Indices
- Utilise des `double` partout ; on arrondit en `int` seulement au moment de dessiner.
- `isVisible` : le texte occupe `[offsetY, offsetY + hTexte[` ; il est visible si cet intervalle croise `[0, H[`.

## Vérifier
```bash
mvn test -Dtest=ScrollCalculatorTest
```

## Questions possibles à l'oral
- Pourquoi calculer `t` à partir du numéro de frame plutôt qu'avec `System.currentTimeMillis()` ?
- Que fait ton programme si le générique est plus long que la vidéo ?
- Vitesse en px/s ou en %/s : avantage de chacune quand on change de résolution ?
