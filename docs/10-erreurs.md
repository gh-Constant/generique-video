# 10 — Gestion des erreurs et messages ✅

## Objectif
Pour chaque erreur courante, l'utilisateur voit un message **compréhensible** (pas une stack trace) qui dit
**quoi** et **comment corriger**.

## Fichiers
- `error/*`, `ui/MainView.java`, tout le moteur

## Tableau des cas (à remplir et à montrer à l'oral)
| Situation | Exception | Message affiché | Testé ? |
|---|---|---|---|
| Vidéo d'entrée absente | `FichierIntrouvableException` | « La vidéo … est introuvable. » | ✅ |
| Fichier qui n'est pas une vidéo | `VideoIllisibleException` | « Impossible de lire … : format non reconnu ou fichier abîmé. » | ✅ |
| Générique absent / vide / pas en UTF-8 | `FichierIntrouvableException` / `GeneriqueException` | | ✅ |
| Aucun codec utilisable | `CodecIndisponibleException` | | ✅ |
| Sortie impossible (dossier protégé, disque plein) | `SortieImpossibleException` | | ✅ |
| Sortie = entrée | validation IHM | « Le fichier de sortie doit être différent de la vidéo d'entrée. » | ✅ |
| ffmpeg absent alors que « conserver le son » est coché | `FfmpegException` | proposer de continuer sans le son | ✅ |
| Vidéo sans piste audio | aucune (info) | « La vidéo d'origine n'a pas de son. » | ✅ |
| Générique trop long pour la vidéo | aucune (avertissement) | « Le générique sera coupé : augmentez la vitesse à au moins X px/s. » | ✅ |
| Rendu annulé | — | « Rendu annulé » + fichier partiel supprimé | ✅ |

## Checklist
- [x] Chaque `throw` du moteur a un message en français, avec le nom du fichier concerné
- [x] Les exceptions techniques (`IOException`, `CvException`) sont **enveloppées** (`new XxxException(msg, cause)`), pas avalées
- [x] Validation dans l'IHM avant de lancer (bouton Lancer désactivé tant que les 3 fichiers ne sont pas choisis)
- [x] `Alert` d'erreur avec un bouton « Détails » (`DialogPane.setExpandableContent`) qui montre la cause technique
- [x] Les erreurs inattendues (`RuntimeException`) sont aussi affichées proprement (« Erreur inattendue : … »)
- [x] Un fichier de log (`java.util.logging` ou simple `System.err`) garde la stack trace complète

## Questions possibles à l'oral
- Exception vérifiée ou non vérifiée : quel choix as-tu fait pour `GeneriqueException`, pourquoi ?
- Montre un cas d'erreur en direct.

---

## Solution expliquée (pour l'oral)

Code : [`error/`](../src/main/java/fr/constant/generique/error/), [`Dialogs`](../src/main/java/fr/constant/generique/ui/Dialogs.java),
[`MainView.validate` et `setOnFailed`](../src/main/java/fr/constant/generique/ui/MainView.java),
[`VideoProcessor`](../src/main/java/fr/constant/generique/video/VideoProcessor.java).
Tests : `MainViewTest` (validation, messages) + les tests d'erreur des étapes 01, 02, 03, 08.

### 1. Trois niveaux de défense
1. **Empêcher** : « Lancer » grisé tant qu'un fichier manque ; chemins choisis par sélecteur (pas tapés).
2. **Valider avant de lancer** (`MainView.validate`) : fichiers existants, sortie ≠ entrée, extension `.mp4/.mov/.avi`.
   Message `Dialogs.warning` qui dit quoi corriger.
3. **Le moteur vérifie tout de suite ce qu'il peut** (générique lu, vidéo sondée, dossier de sortie, ffmpeg) **avant**
   les minutes de rendu, et lève une exception métier avec un message pour l'utilisateur.

### 2. La hiérarchie d'exceptions
```
Exception
 └─ GeneriqueException            (vérifiée : le compilateur oblige à la traiter)
     ├─ FichierIntrouvableException   vidéo / générique absent, dossier au lieu d'un fichier
     ├─ VideoIllisibleException       pas une vidéo, fichier abîmé, aucune image, fps inconnu
     ├─ CodecIndisponibleException    aucun codec pour écrire la sortie
     ├─ SortieImpossibleException     dossier interdit, sortie = entrée, fichier verrouillé
     ├─ FfmpegException               ffmpeg absent ou en échec (avec la fin de son journal)
     └─ RenduAnnuleException          clic sur Annuler (pas une vraie erreur : pas de boîte de dialogue)
```
- **Vérifiée** (`extends Exception`) : ces échecs sont *normaux* (un utilisateur choisit un mauvais fichier) ;
  le compilateur force chaque appelant à les prévoir.
- Les erreurs de **programmation** (vitesse ≤ 0 passée au `ScrollCalculator`…) restent des
  `IllegalArgumentException` non vérifiées : elles ne doivent jamais arriver depuis l'IHM.
- Les exceptions techniques sont **enveloppées**, jamais avalées : `new SortieImpossibleException(message, cause)`.
  La cause garde la trace technique pour le journal.

### 3. L'affichage
- `Dialogs.error` : message lisible en clair ; la **trace technique** dans « Afficher les détails » (repliée).
- Exception inattendue (bug, `RuntimeException`) : « Erreur inattendue : … » — on ne cache pas le problème.
- Journal complet dans `~/.generique-video/generique.log` (`java.util.logging`, `FileHandler`).
- **ffmpeg absent + son demandé** : boîte de confirmation « Continuer sans la bande son ? » → relance sans le son.
- Avertissements non bloquants (générique coupé, pas de piste audio, cadence) : zone de messages, via
  `ProgressListener.onWarning`.

### 4. Résultats des essais (CLI et IHM)
| Cas | Message obtenu |
|---|---|
| vidéo absente | « La vidéo « …/absente.mp4 » est introuvable ou n'est pas lisible. » |
| texte renommé en `.mp4` | « Impossible de lire « faux.mp4 » : ce n'est pas une vidéo reconnue, ou le fichier est abîmé. » |
| générique vide (`#` et lignes blanches) | « Le fichier de générique « vide.txt » est vide : ajoutez au moins une ligne de texte. » |
| sortie dans `/System/interdit` | « Impossible de créer le dossier de sortie « /System/interdit ». » (en 2 s, **avant** le rendu) |
| sortie = entrée | « Le fichier de sortie doit être différent de la vidéo d'entrée. » |
| ffmpeg absent + son | « Conserver la bande son nécessite ffmpeg… décochez « Conserver la bande son ». » + proposition de continuer |
| vidéo sans son | ⚠ « La vidéo d'origine n'a pas de piste audio : la vidéo finale sera muette. » |
| générique trop long | ⚠ « Le générique est trop long pour la vidéo à 100 px/s : sa fin sera coupée. Augmentez la vitesse à au moins 404 px/s. » |
| annulation | « Rendu annulé. », aucun fichier partiel |

**Défaut trouvé et corrigé** : depuis l'étape 08, OpenCV écrit dans un dossier temporaire ; un dossier de sortie
interdit n'était donc découvert qu'**après tout le rendu**, au moment où ffmpeg écrivait (« ffmpeg a échoué (code 254) »,
message incompréhensible). `process` appelle maintenant `prepareOutputDirectory(sortie)` dès le début.

### Réponses aux questions d'oral
- **Exception vérifiée ou non ?** Vérifiée pour les erreurs d'utilisation (prévisibles, à traiter) ; non vérifiée pour
  les erreurs de programmation.
- **Démo en direct** : choisir un `.txt` renommé en `.mp4` → message clair ; ou décocher/désinstaller ffmpeg.
