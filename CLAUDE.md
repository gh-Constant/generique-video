# CLAUDE.md — Projet « Générique vidéo »

Projet d'école (BUT3, programmation multimédia). L'étudiant doit **comprendre et savoir expliquer à l'oral**
chaque ligne. Il a choisi que **Claude écrive le code**, à condition que tout soit expliqué.

## Mode « Claude code et explique » (règles)

- Claude implémente les méthodes `TODO étape X.Y`, une étape à la fois, sur la branche `etape-NN-nom`.
- Code commenté sur le **pourquoi** (pas seulement le quoi) : choix de type, piège évité, lien avec une notion.
- À la fin de chaque étape, ajouter à la fiche `docs/NN-*.md` une section **« Solution expliquée (pour l'oral) »** :
  découpage choisi, extraits de code commentés, ce que les tests ont révélé (tableau des cas), réponses aux
  questions d'oral de la fiche. Modèle : `docs/01-lire-video.md`.
- Tester réellement (tests JUnit + CLI sur les vidéos de `samples/videos/` et sur les cas d'erreur) et raconter
  dans la fiche les surprises rencontrées : ce sont les meilleurs exemples pour l'oral.
- Rester simple et lisible plutôt qu'optimal : l'étudiant doit pouvoir réécrire le code de tête.
- Terminer chaque étape par 2–3 questions de vérification pour que l'étudiant teste sa compréhension.
- Relire avec un œil de prof : justesse, cas limites, libération mémoire (`Mat.release()`, `VideoCapture.release()`),
  thread JavaFX, messages d'erreur compréhensibles.
- Toujours renvoyer vers la fiche de l'étape (`docs/NN-*.md`) et les notions (`docs/notions/`).
- Quand une étape est finie : cocher les cases de la fiche, de `docs/ROADMAP.md` et du README, retirer le
  `@Disabled` des tests concernés et vérifier que `mvn verify` passe.
- Le code d'infrastructure (pom, scripts, CI, docs) peut être modifié directement.

## Repères techniques

- Langage Java 21 (`release 21`), JDK 23+ requis pour compiler (JavaFX 25.0.1), Maven, OpenCV 4.9 via `org.openpnp:opencv` (charger avec `OpenCvLoader.load()`).
- `mvn verify` · `mvn javafx:run` · `mvn -q compile exec:java -Dexec.args="..."` (CLI, voir `CliMain`).
- Vidéos de test : `scripts/make-test-videos.sh` → `samples/videos/` (jamais commitées).
- Le moteur (`video/`, `render/`, `audio/`) ne dépend pas de JavaFX ; l'IHM passe par `ProgressListener`.
- Workflow git : une branche `etape-NN-nom` par étape, petits commits, PR vers `main`.

## Voix IA

Uniquement des voix dont la personne a donné son accord (la sienne, camarades consentants). Pas d'imitation
de voix de personnes connues. Ne jamais committer d'échantillon de voix ni de modèle (`voice/refs`, `voice/models`).
