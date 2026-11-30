# 10 — Gestion des erreurs et messages

## Objectif
Pour chaque erreur courante, l'utilisateur voit un message **compréhensible** (pas une stack trace) qui dit
**quoi** et **comment corriger**.

## Fichiers
- `error/*`, `ui/MainView.java`, tout le moteur

## Tableau des cas (à remplir et à montrer à l'oral)
| Situation | Exception | Message affiché | Testé ? |
|---|---|---|---|
| Vidéo d'entrée absente | `FichierIntrouvableException` | « La vidéo … est introuvable. » | [ ] |
| Fichier qui n'est pas une vidéo | `VideoIllisibleException` | « Impossible de lire … : format non reconnu ou fichier abîmé. » | [ ] |
| Générique absent / vide / pas en UTF-8 | `FichierIntrouvableException` / `GeneriqueException` | | [ ] |
| Aucun codec utilisable | `CodecIndisponibleException` | | [ ] |
| Sortie impossible (dossier protégé, disque plein) | `SortieImpossibleException` | | [ ] |
| Sortie = entrée | validation IHM | « Le fichier de sortie doit être différent de la vidéo d'entrée. » | [ ] |
| ffmpeg absent alors que « conserver le son » est coché | `FfmpegException` | proposer de continuer sans le son | [ ] |
| Vidéo sans piste audio | aucune (info) | « La vidéo d'origine n'a pas de son. » | [ ] |
| Générique trop long pour la vidéo | aucune (avertissement) | « Le générique sera coupé : augmentez la vitesse à au moins X px/s. » | [ ] |
| Rendu annulé | — | « Rendu annulé » + fichier partiel supprimé | [ ] |

## Checklist
- [ ] Chaque `throw` du moteur a un message en français, avec le nom du fichier concerné
- [ ] Les exceptions techniques (`IOException`, `CvException`) sont **enveloppées** (`new XxxException(msg, cause)`), pas avalées
- [ ] Validation dans l'IHM avant de lancer (bouton Lancer désactivé tant que les 3 fichiers ne sont pas choisis)
- [ ] `Alert` d'erreur avec un bouton « Détails » (`DialogPane.setExpandableContent`) qui montre la cause technique
- [ ] Les erreurs inattendues (`RuntimeException`) sont aussi affichées proprement (« Erreur inattendue : … »)
- [ ] Un fichier de log (`java.util.logging` ou simple `System.err`) garde la stack trace complète

## Questions possibles à l'oral
- Exception vérifiée ou non vérifiée : quel choix as-tu fait pour `GeneriqueException`, pourquoi ?
- Montre un cas d'erreur en direct.
