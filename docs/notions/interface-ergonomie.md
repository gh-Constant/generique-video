# Une interface qu'on ne peut pas « casser » : aperçu automatique, durée au lieu de vitesse

| Thème sombre, forme perspective | Thème clair, narration activée (piste « Voix ») |
|---|---|
| ![Sombre](../images/ihm-pro-sombre.png) | ![Clair](../images/ihm-pro-clair.png) |

| Feuille d'export | Rendu en cours |
|---|---|
| ![Export](../images/ihm-pro-export.png) | ![Rendu](../images/ihm-pro-rendu.png) |

## Lancer l'application
```bash
mvn javafx:run
```
Glissez la vidéo et le `.txt` sur la grande zone centrale, ensemble ou l'un après l'autre (ou cliquez sur les
lignes « Sources » à gauche). L'aperçu apparaît tout seul. Chaque réglage de l'inspecteur, à droite, le recalcule ;
cliquez sur la frise pour voir un autre instant. Quand le résultat vous plaît : **Exporter** en haut à droite (⌘E).

Raccourcis : ⌘O choisit la vidéo, ⇧⌘O le texte, ⌘E ouvre l'export.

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

### 3. Une fenêtre organisée comme un logiciel de montage
```
┌ barre latérale ┬──────── barre d'outils : titre · état · [Exporter] ────────┬ inspecteur ┐
│ SOURCES        │                                                            │ DÉFILEMENT  │
│  vidéo         │                  scène d'aperçu + conseils                 │ APPARENCE   │
│  texte         ├──────────────── frise multipiste ─────────────────────────┤ SON ET VOIX │
│ ⚙ · ▣ ☀ ☾      │ barre d'état : px/s, OpenCV, ffmpeg                        │             │
└────────────────┴────────────────────────────────────────────────────────────┴─────────────┘
```
C'est la disposition des logiciels de montage (Final Cut, DaVinci) et de beaucoup d'applications récentes. Ce
qu'on **choisit** est à gauche, ce qu'on **regarde** au centre, ce qu'on **règle** à droite.
- **Barre latérale** (toujours sombre, comme dans Prior) : les deux **sources** (`SourceRow`) affichent ce qu'on
  sait du fichier : « 1280 × 720 · 20,0 s · 30 im/s », « 25 lignes · 6 titres ». Vides, elles ont une bordure en
  pointillés qui invite à déposer un fichier. En bas : le menu Réglages (enregistrer, charger, revenir aux
  valeurs par défaut) et le choix du thème.
- **Glisser-déposer** : `setOnDragOver` accepte le dépôt seulement si le fichier a une bonne extension ; la zone
  devient corail (classe CSS `drag-over`) pour dire « vous pouvez lâcher ici ». Sur l'aperçu, on peut déposer
  les deux fichiers d'un coup : chacun va à sa place selon son extension.
- **Barre d'outils** : le nom du « document » (la vidéo), ce qu'on en sait, une **pastille d'état** (vert « Aperçu
  à jour », ambre « Calcul… » ou « Rendu en cours », rouge « Échec ») et le **seul bouton coloré** de la fenêtre :
  Exporter. Un seul bouton d'accent = on sait toujours quelle est l'action principale.
- **Écran vide** : tant qu'il manque un fichier, la scène affiche une grande invitation (« Glissez une vidéo et
  un texte ici ») qui dit **ce qui manque** au lieu d'une zone grise muette.
- **Inspecteur** : tous les réglages, en trois sections courtes. Le nom est à gauche et la valeur à droite
  (« Durée … 12,0 s »), les interrupteurs sont alignés à droite comme dans les Réglages de macOS. La couleur se
  choisit en un clic parmi 5 pastilles, la pipette sert pour les autres.
- **Export dans une feuille à part** (`ExportSheet`, affichée par un `ModalPane` d'AtlantaFX) : le format et le
  fichier de sortie ne servent qu'au moment d'exporter, donc ils ne restent pas à l'écran. La feuille passe par
  quatre états : **prête** (résumé de ce qui va être produit), **en cours** (pourcentage, annulation),
  **terminée** (Ouvrir / Afficher dans le dossier), **échec** (message clair + une action pour s'en sortir,
  par exemple « Exporter sans le son » si ffmpeg manque).
- **Options qui n'apparaissent que si elles servent** : le choix de la voix seulement si la narration est
  activée, l'échantillon et la case d'accord seulement pour une voix clonée.
  ```java
  node.visibleProperty().bind(condition);
  node.managedProperty().bind(condition);   // caché ET sans place réservée dans la mise en page
  ```
- **Pendant le rendu**, la barre latérale et l'inspecteur sont grisés (liaison sur `task.runningProperty()`),
  et le nom de sortie est calculé tout seul (`film.mp4` → `film-generique.mp4`) tant qu'on ne l'a pas changé.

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

## L'icône de l'application
- Dessinée par un script (`scripts/make-icon.py`, Pillow) : un carré aux coins très arrondis (style macOS), un
  fond blanc légèrement dégradé et quatre « lignes de générique » qui rétrécissent vers le haut, comme la
  perspective. La première ligne est jaune. Le script produit `icon-16.png` … `icon-1024.png` dans
  `src/main/resources/fr/constant/generique/`.
- **Fenêtre** : `stage.getIcons().add(...)` (Windows/Linux). L'en-tête de la fenêtre affiche aussi l'icône.
- **Dock macOS** : l'application tourne avec `java.awt.headless=true` (voir `App.main`), donc l'API AWT
  `Taskbar` est indisponible. On passe plutôt l'option JVM `-Xdock:icon=…png` dans un **profil Maven** activé
  seulement sur Mac (`<activation><os><family>mac</family></os>`), car l'option ferait planter la JVM ailleurs.
- **Piège rencontré** : avec `-Xdock:name=Générique vidéo`, l'application ne démarrait plus (« Could not find
  or load main class vidéo »). Le plugin javafx découpe ses options sur les **espaces**, donc « vidéo » devenait
  un argument à part, pris pour le nom de la classe. Corrigé avec un nom sans espace : `-Xdock:name=Générique`.

## Autres surprises rencontrées
- **Un aperçu se glissait dans le rendu.** Juste après « Exporter », la pastille repassait à « Calcul de
  l'aperçu… ». Une `Task` ne passe à l'état `RUNNING` qu'un instant **après** `thread.start()` : le changement
  d'état est transmis au thread JavaFX par `Platform.runLater`. Pendant ce petit trou, `isRunning()` valait
  encore `false` et l'aperçu programmé partait. Correction : on teste `!task.isDone()` (« lancé et pas fini »).
- **La feuille d'export bloquait les clics une fois fermée ?** Non : le `ModalPane` est placé **en premier** dans
  le `StackPane`, donc derrière la fenêtre. AtlantaFX ne le fait passer devant (`viewOrder`) que pendant qu'il
  s'affiche.
- **Capture d'écran prise pendant l'animation.** La section précédente n'avait pas fini de se replier. Pour les
  captures automatiques (`DevRun --section N`), on coupe l'animation (`setAnimated(false)`).
- **Le premier lancement a mis 87 s.** macOS construisait le cache des polices (`fontFamilies()` les énumère
  toutes). Les lancements suivants prennent 3 s.

## Fichiers concernés
`ui/MainView.java` (fenêtre), `ui/SourceRow.java` (source + glisser-déposer), `ui/Timeline.java` (frise),
`ui/ExportSheet.java` (feuille d'export), `ui/AppTheme.java` + `generique.css` (thème, voir
[atlantafx-themes.md](atlantafx-themes.md)),
`video/VideoProcessor.java` (`analyze`, record `Analysis`), `App.java` (icônes, taille), `pom.xml` (profil `mac`),
`scripts/make-icon.py`, `ui/DevRun.java` (captures automatiques).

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
