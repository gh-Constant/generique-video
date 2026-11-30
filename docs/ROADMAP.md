# Roadmap

Ordre conseillé. Chaque étape a sa fiche avec : **objectif → notions → fichiers → checklist → indices → vérifier → questions d'oral**.
Une étape = une branche `etape-NN-nom`, un commit par case cochée, une PR vers `main` (que Claude peut relire).

> Principe : on construit d'abord un **moteur testable en ligne de commande** (étapes 01→08), puis l'**interface** (09→11),
> puis le **bonus IA** (12). Comme ça, à chaque étape il y a quelque chose qui marche et qu'on peut montrer.

| # | Étape | Résultat visible | Fiche |
|---|---|---|---|
| 00 | Setup | `mvn verify` vert, fenêtre vide | [00-setup.md](00-setup.md) |
| 01 | Lire une vidéo | `info video.mp4` affiche 640×360, 25 fps, 125 frames | [01-lire-video.md](01-lire-video.md) |
| 02 | Lire le générique | tests `CreditsReaderTest` verts | [02-lire-generique.md](02-lire-generique.md) |
| 03 | Recopier une vidéo | `copy` produit une vidéo identique | [03-recopier-video.md](03-recopier-video.md) |
| 04 | Calcul du défilement | tests `ScrollCalculatorTest` verts | [04-defilement.md](04-defilement.md) |
| 05 | Rendu du texte | PNG du générique écrit sur disque | [05-rendu-texte.md](05-rendu-texte.md) |
| 06 | Incrustation droite | **1er rendu complet** (sans son) | [06-incrustation-droite.md](06-incrustation-droite.md) |
| 07 | Perspective | générique en trapèze qui s'efface en haut | [07-perspective.md](07-perspective.md) |
| 08 | Bande son | vidéo finale avec le son d'origine | [08-bande-son.md](08-bande-son.md) |
| 09 | Interface JavaFX | tout réglable à la souris, fenêtre réactive | [09-interface-javafx.md](09-interface-javafx.md) |
| 10 | Erreurs | messages clairs pour chaque cas d'échec | [10-erreurs.md](10-erreurs.md) |
| 11 | Options | couleur, police, fondu, formats, sauvegarde | [11-options.md](11-options.md) |
| 12 | Voix IA locale | le générique est lu par ta voix clonée | [12-voix-ia.md](12-voix-ia.md) |
| 13 | Tests & oral | jeux d'essai remplis, présentation prête | [13-oral.md](13-oral.md), [tests.md](tests.md) |

## Checklist maître

- [x] **00** Setup (fait)
- [x] **01** Lire une vidéo
- [x] **02** Lire le fichier de générique
- [x] **03** Recopier une vidéo frame par frame
- [x] **04** Calcul du défilement
- [x] **05** Rendu du texte en image
- [x] **06** Incrustation droite → premier rendu complet
- [x] **07** Effet de perspective
- [x] **08** Bande son avec ffmpeg
- [x] **09** Interface JavaFX non bloquante
- [x] **10** Gestion des erreurs et messages
- [x] **11** Options du sujet
- [x] **12** Voix IA locale (bonus)
- [x] **13** Jeux d'essai + support d'oral

Pistes en plus : [idees.md](idees.md). Schéma d'ensemble : [architecture.md](architecture.md).

## Dépendances entre étapes

```mermaid
flowchart LR
  E01[01 Lire vidéo] --> E03[03 Recopier]
  E02[02 Lire texte] --> E05[05 Rendu texte]
  E04[04 Défilement] --> E06
  E03 --> E06[06 Incrustation]
  E05 --> E06
  E06 --> E07[07 Perspective]
  E06 --> E08[08 Son]
  E06 --> E09[09 IHM]
  E09 --> E10[10 Erreurs]
  E09 --> E11[11 Options]
  E08 --> E12[12 Voix IA]
  E04 --> E12
  E07 & E08 & E10 & E11 & E12 --> E13[13 Oral]
```

02 et 04 sont du Java pur : tu peux les faire n'importe quand (même sans OpenCV sous la main).
