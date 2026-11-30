# Une interface qu'on ne peut pas « casser » : aperçu automatique, durée au lieu de vitesse

| Thème sombre (Primer Dark), forme perspective | Thème clair (Nord Light), section « Son et voix » ouverte |
|---|---|
| ![Sombre](../images/ihm-apercu-sombre.png) | ![Clair](../images/ihm-apercu-clair.png) |

## Lancer l'application
```bash
mvn javafx:run
```
Glissez une vidéo sur la ligne « Vidéo » et un `.txt` sur la ligne « Texte du générique » (ou cliquez sur
**Choisir…**). L'aperçu apparaît tout seul. Chaque réglage modifié le recalcule ; cliquez sur la frise sous l'image
pour voir un autre instant. Quand le résultat vous plaît : **Lancer le rendu**, en bas à droite.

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

### 3. Peu d'options à la fois
- **Fichiers** en haut, sous forme de deux « tuiles » (`FileTile`, basée sur le `Tile` d'AtlantaFX) qui affichent
  ce qu'on sait du fichier : « 1280 × 720 · 20,0 s · 30 im/s », « 25 lignes, dont 6 titres ». On voit tout de suite
  si on s'est trompé de fichier.
- **Glisser-déposer** : `setOnDragOver` accepte le dépôt seulement si c'est **un** fichier avec une bonne
  extension, `setOnDragDropped` le récupère.
- **Sections repliables** (`Accordion`) : Défilement (ouverte), Apparence, Son et voix.
- **Options qui n'apparaissent que si elles servent** : le choix de la voix seulement si la narration est
  activée, l'échantillon et la case d'accord seulement pour une voix clonée.
  ```java
  node.visibleProperty().bind(condition);
  node.managedProperty().bind(condition);   // caché ET sans place réservée dans la mise en page
  ```
- **Export en bas** : format, nom du fichier (calculé tout seul : `film.mp4` → `film-generique.mp4`), bouton
  principal. Pendant le rendu, les réglages sont grisés (liaison sur `task.runningProperty()`).

## La frise (`ui/Timeline.java`)
Un composant fait main : une `Region` qui place elle-même ses rectangles dans `layoutChildren()`.
- Toute la vidéo en gris, la partie où passe le générique en couleur d'accent, un trait pour l'instant affiché.
- **Règle de trois** : un instant `t` est dessiné à `largeur × t / durée`. À l'inverse, un clic en `x` correspond à
  l'instant `durée × x / largeur`. C'est ce que fait `seek()`, qui redemande l'aperçu à cet instant.
- Les couleurs sont des **variables CSS du thème** (`-color-accent-emphasis`…) : la frise suit le thème clair ou
  sombre.

## Les conseils en direct
Après chaque aperçu, `liveAdvice()` affiche des `Message` AtlantaFX (encadrés colorés) qui disent **comment
corriger** :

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
- **`Accordion.setExpandedPane()` n'ouvre pas la section.** Il mémorise seulement laquelle est ouverte. Il faut
  appeler `titledPane.setExpanded(true)` : l'`Accordion` referme alors les autres tout seul.
- **Capture d'écran prise pendant l'animation.** La section précédente n'avait pas fini de se replier. Pour les
  captures automatiques (`DevRun --section N`), on coupe l'animation (`setAnimated(false)`).
- **Le premier lancement a mis 87 s.** macOS construisait le cache des polices (`fontFamilies()` les énumère
  toutes). Les lancements suivants prennent 3 s.

## Fichiers concernés
`ui/MainView.java` (fenêtre), `ui/FileTile.java` (tuile fichier + glisser-déposer), `ui/Timeline.java` (frise),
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
- **Différence entre `visible` et `managed` ?** `visible=false` cache le nœud mais garde sa place ;
  `managed=false` le retire de la mise en page.

## Questions de vérification
1. La vidéo dure 10 s, elle fait 720 px de haut, et le texte rendu mesure 1 080 px. Quelle vitesse (px/s)
   l'application choisit-elle pour une durée de 6 s ? Et en durée automatique (60 px/s) ?
2. Pourquoi copier les valeurs des contrôles **avant** `new Thread(task)` plutôt que de lire `fontSlider.getValue()`
   dans `call()` ?
3. Si on supprimait la `PauseTransition` et qu'on appelait `startPreview()` directement dans chaque listener, que
   verrait-on en glissant le curseur de taille du texte ?
