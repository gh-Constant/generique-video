# 04 — Calcul du défilement ✅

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
- [x] Retirer `@Disabled` de `ScrollCalculatorTest` → tout est rouge (normal : TDD)
- [x] **04.1** Validation : vitesse ≤ 0, hauteurs ≤ 0 → `IllegalArgumentException`
- [x] **04.2** `percentToPxPerSec` : 10 %/s d'une image de 720 px = 72 px/s
- [x] **04.3** `scrollDuration()`
- [x] **04.4** `startTime()` (jamais négatif) et `isTruncated()`
- [x] **04.5** `offsetY(t)` (avant le début : le texte reste sous l'image)
- [x] **04.6** `isVisible(t)` : au moins 1 pixel dans `[0, H[`
- [x] Tous les tests verts, y compris `fonctionInverse` (faite dès maintenant)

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

---

## Solution expliquée (pour l'oral)

Code : [`ScrollCalculator`](../src/main/java/fr/constant/generique/render/ScrollCalculator.java).
Tests : [`ScrollCalculatorTest`](../src/test/java/fr/constant/generique/render/ScrollCalculatorTest.java) (11 tests).
Voir la trajectoire : `mvn -q compile exec:java -Dexec.args="scroll samples/videos/test-long-720p.mp4 1000 150"`
(arguments : vidéo, hauteur du texte en px, vitesse en px/s ; la vraie hauteur du texte viendra de l'étape 05).

### 1. Le modèle : un mouvement rectiligne uniforme
Tout repose sur une seule formule de physique de collège, `position = départ − vitesse × temps écoulé` :

| Grandeur | Formule | Exemple (H = 720, texte = 1000 px, 150 px/s, vidéo 20 s) |
|---|---|---|
| distance à parcourir | `H + hTexte` | 1720 px |
| durée du défilement | `(H + hTexte) / v` | 11,47 s |
| instant de départ | `max(0, durée vidéo − durée défilement)` | 8,53 s |
| position du haut du texte | `H − v × (t − tDépart)` | à t = 10 s : 720 − 150 × 1,47 = 500 px |
| vitesse minimale | `(H + hTexte) / durée vidéo` | 86 px/s |

Pourquoi `H + hTexte` ? Le **haut** du texte doit traverser toute l'image (H pixels), puis il faut encore que le
**bas** du texte sorte : hTexte pixels de plus.

Trajectoire réelle affichée par la commande `scroll` (extrait) :
```
   t (s)   offsetY   visible
     8.0     720.0   -        ← pas encore commencé : le texte attend sous l'image
     9.0     650.0   oui      ← il est entré à 8,53 s
    13.0      50.0   oui      ← le haut du texte arrive en haut de l'écran
    19.0    -850.0   oui      ← il ne reste que le bas du texte à l'écran
    20.0   -1000.0   -        ← fin de la vidéo : le texte vient de sortir (−hTexte)
```

### 2. Le repère image (piège classique)
En maths, y monte ; **en image, y = 0 est en haut et y augmente vers le bas**. Le texte qui monte voit donc son
`offsetY` **diminuer**, jusqu'à devenir négatif : un `offsetY` de −280 veut dire « les 280 premiers pixels du texte
sont déjà sortis par le haut ».

### 3. `isVisible` : le chevauchement de deux intervalles
Le texte occupe les lignes `[top, top + hTexte[`, l'image les lignes `[0, H[`. Deux intervalles se chevauchent
si chacun commence avant la fin de l'autre :
```java
return top < frameHeight && top + textHeight > 0;
```
Aux deux instants limites (départ : `top = H` ; fin : `top = −hTexte`), **zéro** pixel est visible → `false`.
À l'étape 06, ça évitera de faire de l'incrustation inutile sur toutes les images avant le générique.

### 4. Valider les paramètres dans le constructeur
`IllegalArgumentException` si une hauteur ≤ 0, une vitesse ≤ 0 ou une durée < 0. Une vitesse nulle donnerait
une durée **infinie** (en `double`, `x / 0.0` = `Infinity`, sans exception !) et une vidéo fausse sans aucun message.
Astuce : `!(v > 0)` plutôt que `v <= 0`, car `NaN <= 0` est **faux** (toute comparaison avec NaN est fausse) :
seule la première forme rejette NaN. C'est une exception *non vérifiée* : ces valeurs sont une erreur de
programmation (l'IHM ne doit pas les permettre), pas une erreur de l'utilisateur.

### 5. Ajouts par rapport à la fiche
- **`minimumSpeed()`** : la vitesse qui fait tenir exactement le générique dans la vidéo. Servira au message
  « Le générique sera coupé : augmentez la vitesse à au moins 111 px/s » (étape 10). La commande `scroll` l'affiche déjà.
- **`timeWhenAt(yDansTexte, yÉcran)`** (pour la voix IA, étape 12), faite tout de suite car c'est la même formule
  retournée : on résout `H − v(t − tDépart) + yDansTexte = yÉcran` ⇒ `t = tDépart + (H − yÉcran + yDansTexte) / v`.
  Le test `lInverseRetrouveLaPosition` vérifie l'aller-retour : `offsetY(timeWhenAt(y, Y)) + y == Y`.

### 6. Pourquoi des tests ici plus qu'ailleurs
C'est du Java pur, sans fichier ni vidéo : 11 tests qui s'exécutent en quelques millisecondes et couvrent
avant/pendant/après, la troncature, la vitesse minimale exacte (50 px/s → pas coupé, 49 → coupé), les valeurs
absurdes et la fonction inverse. Si une formule est fausse, on le voit **avant** de générer une vidéo.

### Réponses aux questions d'oral
- **Pourquoi `t = numéro d'image / fps` plutôt qu'une horloge ?** Le rendu ne se fait pas en temps réel : il peut
  aller plus vite ou plus lentement que la vidéo selon la machine. Avec l'horloge, le texte serait à une position
  différente sur chaque ordinateur. Avec l'index d'image, le résultat est **déterministe** : l'image n° 300 à
  30 fps est toujours à t = 10 s.
- **Générique plus long que la vidéo ?** `startTime()` vaut 0 (il démarre dès le début), `isTruncated()` est vrai,
  et on peut proposer `minimumSpeed()` à l'utilisateur.
- **px/s ou %/s ?** Les px/s sont simples et précis, mais une même valeur va deux fois plus vite (visuellement)
  en 360p qu'en 720p. Les %/s (`percentToPxPerSec`) donnent le même temps de traversée quelle que soit la
  résolution. L'IHM peut proposer l'un ou l'autre ; le moteur travaille toujours en px/s.
