# Une interface de vrai logiciel : aperçu automatique, panneaux, onglets, durée au lieu de vitesse

| Thème sombre, forme perspective | Thème clair, forme droite |
|---|---|
| ![Sombre](../images/ihm-pro-sombre.png) | ![Clair](../images/ihm-pro-clair.png) |

| Texte ouvert dans l'éditeur | Vidéo ouverte dans le lecteur (panneau Réglages fermé) |
|---|---|
| ![Éditeur](../images/ihm-pro-editeur.png) | ![Lecteur](../images/ihm-pro-lecteur.png) |

| Feuille d'export |
|---|
| ![Export](../images/ihm-pro-export.png) |

## Lancer l'application
```bash
mvn javafx:run
```
Glissez la vidéo et le `.txt` sur l'aperçu, ensemble ou l'un après l'autre (ou sur les cartes du panneau
**Médias**). L'aperçu apparaît tout seul. Chaque réglage du panneau **Réglages** le recalcule ; cliquez sur la
frise pour voir un autre instant. Cliquez sur une carte pour **ouvrir** le fichier : le texte se modifie dans un
onglet, la vidéo se lit. Quand le résultat vous plaît : **Exporter** en haut à droite (⌘E).

Raccourcis : ⌘O ajoute une vidéo, ⇧⌘O un texte, ⌘N crée un texte, ⌘S l'enregistre, ⌘W ferme l'onglet, ⌘E exporte,
⌥⌘1/2/3 affichent ou masquent les panneaux.

Pour avoir une **vraie application** (nom « Générique » dans la barre de menus, icône, double-clic) :
```bash
scripts/package-mac.sh && open "target/dist/Générique.app"
```

## Le problème de l'ancienne interface
- **Trop d'options d'un coup.** Une colonne unique avec 15 contrôles, dont la voix clonée que personne n'utilise
  au premier essai.
- **On choisissait une vitesse en px/s.** Personne ne sait ce que valent « 60 px/s » : trop lent, et le
  générique est **coupé** quand la vidéo se termine ; trop rapide, et il est illisible. On ne le découvrait qu'après
  plusieurs minutes de rendu.
- **L'aperçu était caché** dans un panneau replié, avec un bouton « Calculer l'aperçu » à cliquer à chaque fois.

## Les trois idées de la nouvelle interface

### 1. On voit avant de lancer : l'aperçu se recalcule tout seul
Tous les réglages sont **observés** (`addListener`). Chaque changement redemande un aperçu, mais pas
immédiatement :

```java
private final PauseTransition previewDelay = new PauseTransition(Duration.millis(250));

void requestPreview() {
    previewDelay.playFromStart();   // relance le compte à rebours à CHAQUE changement
}
// previewDelay.setOnFinished(e -> startPreview());  → calcul 0,25 s après le DERNIER changement
```
- **Pourquoi attendre 0,25 s ?** Glisser un curseur produit des dizaines de valeurs par seconde. Sans délai, on
  lancerait des dizaines de calculs pour rien. Ce procédé s'appelle un **anti-rebond** (*debounce*) : on n'agit
  que quand l'utilisateur s'arrête. `PauseTransition` est un minuteur JavaFX qui s'exécute **sur le thread JavaFX**,
  donc on peut y toucher à l'interface sans risque.
- **Un seul calcul à la fois.** Si une demande arrive pendant un calcul, on note `previewPending = true`. À la fin
  du calcul, on jette le résultat (il est déjà dépassé) et on en relance un. Sans ça, plusieurs threads pourraient
  finir dans le désordre, et l'ancienne image écraserait la nouvelle.
- **La Task ne lit pas les contrôles.** On copie leurs valeurs *avant* de lancer le thread (`baseSettings()`,
  `durationSlider.getValue()`…), puis la `Task` travaille sur ces copies. On évite ainsi de toucher à JavaFX depuis
  un autre thread (voir [javafx-task-thread.md](javafx-task-thread.md)).
- **La mémoire native est libérée.** L'image OpenCV (`Mat`) est convertie en `Image` JavaFX puis libérée
  (`frame.release()` dans un `finally`).

### 2. On ne peut pas casser la vidéo : on choisit une **durée**, la vitesse en est déduite
Le générique doit traverser tout l'écran : il parcourt la **hauteur de la vidéo + la hauteur du texte**. Donc :

```
vitesse (px/s) = (H + hTexte) / durée        durée = (H + hTexte) / vitesse
```
```java
public record Analysis(VideoInfo video, int textHeight, int lineCount, int minLineGap) {
    public double speedForDuration(double seconds) { return (video.height() + textHeight) / seconds; }
    public double durationAtSpeed(double speed)    { return (video.height() + textHeight) / speed; }
}
```
- Le curseur « Durée du générique » va de 3 s à **la durée de la vidéo**. Comme le générique se termine avec la
  vidéo, il ne peut donc **plus jamais être coupé**. Le cas d'erreur a disparu de l'interface au lieu d'être
  signalé après coup.
- **Durée automatique au départ.** Tant qu'on n'a pas touché le curseur, la durée est celle d'un défilement à
  60 px/s, bornée par la vidéo (`MainView.creditsDuration`, testée dans `MainViewTest`).
- **Le rendu utilise exactement le même calcul que l'aperçu** (`settingsForRender()` refait `analyze` puis
  `speedForDuration`). La vidéo produite est donc celle qu'on a vue.
- `VideoProcessor.analyze` dessine le texte (`TextRenderer`) pour connaître sa hauteur réelle : elle dépend de la
  police, de la taille et du nombre de lignes. Ce calcul ne s'estime pas « à la main ».

### 3. Une fenêtre organisée comme un logiciel de création (After Effects, Premiere, Photoshop)
```
 Générique  Fichier  Édition  Affichage  Fenêtre  Aide          ← barre de menus de macOS (ou de la fenêtre)
┌──────────────────────────────────────────────────────────────────────────────────────────────┐
│ ▤ test-long-720p                              ☀  ▮▯ ▭ ▯▮   ● À jour   [ Exporter ]            │
├ MÉDIAS ──── + ✕ ┬ [Aperçu] [generique.txt ●] [clip.mp4] ──────────┬ RÉGLAGES ──────── ↺ ✕ ┤
│ ┌────────────┐  │                                                  │ ▾ DÉFILEMENT            │
│ │ vignette   │  │            aperçu  /  éditeur de texte           │   Forme · Durée         │
│ └──── 0:20 ──┘  │                  /  lecteur vidéo                │ ▾ TEXTE                 │
│ clip.mp4    ⋯   │                                                  │ ▾ VIDÉO ET SON          │
│ ┌────────────┐  ├ FRISE ─────────────────────── 0:09 / 0:20  ▾ ✕ ─┤ ▸ VOIX (replié)         │
│ │ ▯ page     │  │ Vidéo     [■■■■■ images de la vidéo ■■■■■]       │                         │
│ └────────────┘  │ Générique           [ Générique          ]       │                         │
└─────────────────┴──────────────────────────────────────────────────┴─────────────────────────┘
```
Ce qu'on **choisit** est à gauche, ce qu'on **regarde** au centre, ce qu'on **règle** à droite. Chaque zone est
un **panneau** que l'utilisateur organise comme il veut.

**Panneaux (`DockPanel`) et espace de travail (`Workspace`).**
- Chaque panneau a un en-tête (titre en petites capitales, actions, chevron pour **replier**, ✕ pour **fermer**).
  On le rouvre avec le menu **Fenêtre** (⌥⌘1, ⌥⌘2, ⌥⌘3) ou les trois boutons de la barre d'outils.
- Les séparations se **tirent** : deux `SplitPane` imbriqués (`[Médias | centre | Réglages]`, et dans le centre
  `[onglets / Frise]`). Fermer un panneau, c'est le retirer de `getItems()` ; le rouvrir, l'y remettre.
- Tout est **mémorisé** (`java.util.prefs.Preferences`) : panneaux ouverts, largeurs, frise repliée, sections
  repliées des réglages. **Fenêtre › Réinitialiser l'espace de travail** remet la disposition d'origine.
- *Piège 1* : un `SplitPane` place ses séparations en **fractions** (0,2 = 20 %), alors qu'on veut des **pixels**
  (le panneau Médias doit garder 250 px quand la fenêtre grandit ; c'est l'aperçu qui doit grandir). On garde donc
  des pixels et on recalcule les fractions à chaque changement de taille : `fraction = largeur / largeurTotale`.
- *Piège 2* : la frise apparaissait **à moitié de la hauteur** au lieu de 190 px. `setDividerPositions` appelé
  *pendant* la mise en page était refait derrière par le `SplitPane` (trace : position 0,76 demandée, 0,006 lue
  juste après). Correction : `Platform.runLater(this::placeDividers)`, c'est-à-dire « juste après la mise en page
  en cours ».
- *Piège 3* : en écoutant les positions des séparations pour les mémoriser, on enregistrait aussi les
  déplacements faits **par le SplitPane lui-même**. On ne mémorise plus qu'au **relâchement de la souris sur une
  séparation** (le vrai geste de l'utilisateur).

**Médias avec vignettes (`MediaCard`, `Thumbnails`).** Comme le panneau Projet d'After Effects :
- la vidéo affiche une **vraie image** du film (prise au tiers, là où il se passe quelque chose) et un badge de
  durée « 0:20 » ;
- le texte est dessiné comme une **page** blanche à coin corné, avec les premières lignes du générique, les
  titres en gras ;
- un clic ouvre le fichier dans un onglet, le menu « ⋯ » propose Ouvrir, Remplacer, Afficher dans le Finder,
  Retirer ; on peut toujours **glisser-déposer** un fichier sur une carte ;
- les images viennent d'OpenCV (`VideoCapture.set(CAP_PROP_POS_FRAMES, n)`, puis `Imgproc.resize` en
  `INTER_AREA`, la bonne méthode pour **réduire**) et sont calculées dans une `Task` ; chaque `Mat` est libérée.
  La **frise** reçoit 24 images du film, comme la piste vidéo d'un logiciel de montage.

**Onglets de documents (`PlayerTab`, `EditorTab`).**
- **Aperçu** est l'onglet fixe. Ouvrir un média ajoute un onglet : la vidéo dans un **lecteur** (`MediaPlayer` +
  `MediaView` de `javafx-media` : lecture/pause, barre de position, temps), le texte dans un **éditeur**.
- L'éditeur marque l'onglet d'un **point** quand le texte est modifié (comme macOS). ⌘S enregistre en UTF-8 et
  l'aperçu se recalcule aussitôt. Fermer l'onglet ou quitter l'application avec des modifications demande
  « Enregistrer / Ne pas enregistrer / Annuler ».
- Fermer un lecteur appelle `player.dispose()` : sans ça, le décodeur vidéo resterait en mémoire.
- La vidéo exportée s'ouvre aussi dans un onglet (bouton « Ouvrir » de la feuille d'export).

**Barre de menus.** `MenuBar.setUseSystemMenuBar(true)` place les menus dans la barre de macOS (et dans la
fenêtre sous Windows/Linux) : **Fichier** (ajouter, nouveau texte ⌘N, enregistrer ⌘S, fermer l'onglet ⌘W,
exporter ⌘E…), **Édition** (annuler, couper, copier, coller), **Affichage** (apparence, aperçu ⌘1), **Fenêtre**
(panneaux), **Aide**. `Shortcut+S` devient ⌘S sur Mac et Ctrl+S ailleurs.

**Indicateur de chargement.** Pendant le calcul de l'aperçu, l'image s'estompe et une roue tourne au centre. La
roue n'apparaît qu'après **180 ms** : un calcul rapide ne fait donc pas clignoter l'écran.

**Moins de texte.** Avant, chaque zone portait des sous-titres (« 25 im/s · generique-court.txt », « Défilement
220 px traverse l'écran en… »). On les a retirés : l'utilisateur ne les lit pas et ils noient ce qui compte. Les
principes appliqués :
- **Design minimaliste** (heuristique n° 8 de Nielsen) : chaque information en trop fait concurrence à celles
  qui servent ;
- **Divulgation progressive** (*progressive disclosure*, Apple HIG) : l'essentiel d'abord, le détail sur demande.
  Les explications sont dans des **infobulles** (survol de « Durée », du « ? » de l'éditeur…), la section Voix
  est repliée par défaut, un conseil tient sur **une ligne** ;
- **Une seule action principale** colorée (Exporter) et une **pastille d'état** courte : « Calcul… », « À jour »,
  « Rendu… », « Exportée ».

**Écran vide.** Tant qu'il manque un fichier, l'aperçu affiche le logo, une phrase et seulement les boutons qui
manquent (« Ajouter une vidéo », « Ajouter le texte »).

**Export dans une feuille à part** (`ExportSheet`, affichée par un `ModalPane` d'AtlantaFX) : le format et le
fichier de sortie ne servent qu'au moment d'exporter, donc ils ne restent pas à l'écran. La feuille passe par
quatre états : **prête** (résumé), **en cours** (pourcentage, annulation), **terminée** (Ouvrir / Afficher dans
le Finder), **échec** (message clair + une action pour s'en sortir).

**Options qui n'apparaissent que si elles servent** : le choix de la voix seulement si la narration est activée,
l'échantillon et la case d'accord seulement pour une voix clonée.
```java
node.visibleProperty().bind(condition);
node.managedProperty().bind(condition);   // caché ET sans place réservée dans la mise en page
```

## La frise multipiste (`ui/Timeline.java`)
Un composant fait main : une `Region` qui place elle-même ses rectangles dans `layoutChildren()`.
- Une **règle graduée** et une piste par élément : **Vidéo** (toute la durée), **Générique** (la partie où le
  texte défile, en corail) et **Voix** (seulement si la narration est activée). Une tête de lecture corail
  traverse toutes les pistes à l'instant affiché.
- **Pas de la règle** : on prend le premier pas (0,5 s, 1 s, 2 s, 5 s, 10 s…) qui laisse au moins 56 px entre
  deux étiquettes. La règle reste lisible pour une vidéo de 5 s comme de 5 min.
- **Règle de trois** : un instant `t` est dessiné à `largeur × t / durée`. À l'inverse, un clic en `x` correspond à
  l'instant `durée × x / largeur`. C'est ce que fait `seek()`, qui redemande l'aperçu à cet instant.
- Les couleurs viennent des classes CSS `tl-…` de `generique.css`, donc des jetons du thème : la frise suit le
  thème clair ou sombre.

## Les conseils en direct
Après chaque aperçu, `liveAdvice()` affiche sous l'image de petites bandes colorées (icône + titre + phrase,
classe CSS `advice`) qui disent **comment corriger** :

| Situation | Message |
|---|---|
| vitesse > 250 px/s | « Texte très rapide… Allongez la durée ou réduisez la taille du texte. » |
| narration activée et lignes trop rapprochées | « La voix aura du retard… mettez la durée à N s au moins. » |
| « Garder le son » coché mais vidéo muette | « Cette vidéo n'a pas de son… » |
| ffmpeg absent | « ffmpeg n'est pas installé… brew install ffmpeg » |
| aperçu impossible (fichier illisible…) | message d'erreur en rouge, à la place de l'image |

Le conseil sur la narration vient d'un calcul simple. Une voix lit environ une ligne toutes les 2,15 s, et deux
lignes séparées de `écart` pixels passent à `écart / vitesse` secondes d'intervalle. Il faut donc
`vitesse ≤ écart / 2,15`. On en déduit la durée minimale avec `durationAtSpeed`.

## Le logo, l'icône et le nom de l'application
- **Logo** : quatre barres (violet, magenta, corail, ambre), fourni en `packaging/logo-source.webp`. Le script
  `scripts/make-icons.py` (Pillow) le recadre sur ses pixels visibles (canal alpha) et produit `logo.png`
  (barre d'outils, écran vide), les icônes `icon-16.png` … `icon-1024.png` (logo posé sur un carré blanc aux
  coins arrondis, à la manière des icônes macOS) et `packaging/Generique.icns` (avec `iconutil`).
- *Piège* : la première version rendait le fond **noir et bruité**. L'image était convertie en RGB avant de
  rendre le blanc transparent, alors qu'elle avait **déjà** un canal alpha : la conversion le jetait. On utilise
  maintenant l'alpha d'origine.
- **Le nom « java » dans la barre de menus.** Lancée par `mvn javafx:run`, l'application *est* le programme
  `java`. `-Xdock:name` ne change que le Dock, et un lien symbolique renommé ne suffit pas : macOS lit le nom
  dans le paquet `.app` (fichier `Info.plist`). `scripts/package-mac.sh` fabrique ce paquet avec **jpackage**
  (fourni avec le JDK), qui y met nos jars et une copie de Java. Vérifié avec System Events : la barre affiche
  « Générique · Fichier · Édition · Affichage · Fenêtre · Aide ».
- **Où trouver `voice/` depuis le paquet ?** Le Finder lance l'application depuis « / ». Le script passe donc
  `-Dgenerique.home=<dossier du projet>`, lu par `VoiceSupport.voiceDir()`.
- **Fenêtre** : `stage.getIcons().add(...)` (Windows/Linux). **Dock** en développement : `-Xdock:icon=…png` dans
  un profil Maven activé seulement sur Mac, car l'option ferait planter la JVM ailleurs.
- *Piège* : avec `-Xdock:name=Générique vidéo`, l'application ne démarrait plus (« Could not find or load main
  class vidéo ») : le plugin javafx découpe ses options sur les **espaces**. Nom sans espace : `Générique`.

## Autres surprises rencontrées
- **Un aperçu se glissait dans le rendu.** Juste après « Exporter », la pastille repassait à « Calcul de
  l'aperçu… ». Une `Task` ne passe à l'état `RUNNING` qu'un instant **après** `thread.start()` : le changement
  d'état est transmis au thread JavaFX par `Platform.runLater`. Pendant ce petit trou, `isRunning()` valait
  encore `false` et l'aperçu programmé partait. Correction : on teste `!task.isDone()` (« lancé et pas fini »).
- **La feuille d'export bloquait les clics une fois fermée ?** Non : le `ModalPane` est placé **en premier** dans
  le `StackPane`, donc derrière la fenêtre. AtlantaFX ne le fait passer devant (`viewOrder`) que pendant qu'il
  s'affiche.
- **Le changement de thème ne marchait pas au clic** : voir [atlantafx-themes.md](atlantafx-themes.md), le class
  loader du thread AppKit.
- **`whenPreviewReady` ne garde qu'un seul rappel.** Dans `DevRun`, un second appel écrasait le premier, et la
  capture n'était jamais prise. On regroupe les actions dans un seul rappel.
- **Capture d'écran prise pendant l'animation.** La section précédente n'avait pas fini de se replier. Pour les
  captures automatiques (`DevRun --section N`), on coupe l'animation (`setAnimated(false)`).
- **Le premier lancement a mis 87 s.** macOS construisait le cache des polices (`fontFamilies()` les énumère
  toutes). Les lancements suivants prennent 3 s.

## Fichiers concernés
`ui/MainView.java` (fenêtre), `ui/Workspace.java` + `ui/DockPanel.java` (panneaux), `ui/AppMenus.java` (barre de
menus), `ui/MediaCard.java` + `ui/Thumbnails.java` (médias et vignettes), `ui/PlayerTab.java` (lecteur),
`ui/EditorTab.java` (éditeur), `ui/Timeline.java` (frise), `ui/ExportSheet.java` (feuille d'export),
`ui/AppTheme.java` + `generique.css` (thème, voir [atlantafx-themes.md](atlantafx-themes.md)),
`video/VideoProcessor.java` (`analyze`, record `Analysis`), `App.java` (icônes, confirmation à la fermeture),
`pom.xml` (`javafx-media`, profil `mac`), `scripts/make-icons.py`, `scripts/package-mac.sh`,
`ui/DevRun.java` (captures automatiques : `--open-text`, `--open-video`, `--hide`, `--reset-layout`).

## Questions possibles à l'oral
- **Pourquoi plus de bouton « Calculer l'aperçu » ?** Il est recalculé 0,25 s après chaque réglage (anti-rebond
  avec `PauseTransition`), dans une `Task` pour ne pas figer la fenêtre.
- **Comment l'interface empêche-t-elle un générique coupé ?** L'utilisateur choisit une durée bornée par celle de
  la vidéo. La vitesse est calculée : `(H + hTexte) / durée`.
- **Que se passe-t-il si on bouge un curseur pendant un calcul d'aperçu ?** La demande est notée
  (`previewPending`). À la fin du calcul, le résultat dépassé est ignoré et un nouveau calcul part. Il n'y a jamais
  deux calculs en parallèle.
- **Pourquoi l'export est-il dans une feuille à part ?** Le format et le fichier ne servent qu'à ce moment-là ;
  la feuille montre aussi la progression et le résultat au même endroit, et elle empêche de modifier les réglages
  pendant le rendu.
- **Comment fermer et rouvrir un panneau ?** On le retire de la liste des éléments du `SplitPane` et on l'y
  remet. Sa visibilité est une `BooleanProperty` liée au bouton de la barre d'outils **et** au menu Fenêtre :
  les trois restent d'accord sans code de synchronisation.
- **Pourquoi l'application s'appelait-elle « java » ?** Le nom affiché par macOS vient du paquet `.app`. Lancée
  par Maven, c'est le programme `java`. jpackage fabrique un vrai paquet nommé « Générique ».
- **Différence entre `visible` et `managed` ?** `visible=false` cache le nœud mais garde sa place ;
  `managed=false` le retire de la mise en page.

## Questions de vérification
1. La vidéo dure 10 s, elle fait 720 px de haut, et le texte rendu mesure 1 080 px. Quelle vitesse (px/s)
   l'application choisit-elle pour une durée de 6 s ? Et en durée automatique (60 px/s) ?
2. Pourquoi copier les valeurs des contrôles **avant** `new Thread(task)` plutôt que de lire `fontSlider.getValue()`
   dans `call()` ?
3. Si on supprimait la `PauseTransition` et qu'on appelait `startPreview()` directement dans chaque listener, que
   verrait-on en glissant le curseur de taille du texte ?
4. Pourquoi `isRendering()` teste-t-il `!currentTask.isDone()` et non `currentTask.isRunning()` ? Que se
   passait-il avant la correction quand on cliquait sur « Exporter » juste après avoir bougé un curseur ?
5. La fenêtre fait 1 440 px de large et le panneau Médias doit garder 250 px. Quelle fraction donne-t-on à
   `setDividerPositions` ? Et si la fenêtre passe à 1 920 px ?
6. Que se passerait-il en mémoire si `PlayerTab` n'appelait pas `player.dispose()` à la fermeture de l'onglet,
   et qu'on ouvrait puis fermait 20 vidéos ?
