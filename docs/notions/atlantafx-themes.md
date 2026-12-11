# Un look de vrai logiciel : AtlantaFX + nos propres couleurs (jetons de design)

| Thème sombre | Thème clair |
|---|---|
| ![Sombre](../images/ihm-pro-sombre.png) | ![Clair](../images/ihm-pro-clair.png) |

## Lancer l'application
```bash
mvn javafx:run
```
Le bouton soleil/lune de la barre d'outils bascule entre clair et sombre. Le menu **Affichage › Apparence**
propose les trois modes : **Système** (comme macOS), **Clair**, **Sombre**. Le choix est mémorisé d'un lancement
à l'autre. En mode « Système », la fenêtre suit macOS même pendant que l'application tourne.

## L'idée en une phrase
JavaFX dessine ses contrôles avec une **feuille de style CSS**. On en empile deux :
1. **AtlantaFX Primer** (clair ou sombre) dessine tous les contrôles : boutons, curseurs, listes, interrupteurs…
   C'est la feuille « user agent », qui remplace le style d'origine de JavaFX (Modena).
2. **`generique.css`** (notre feuille, dans `src/main/resources/fr/constant/generique/ui/`) **remplace les
   couleurs** d'AtlantaFX par les nôtres. Elle dessine aussi nos zones à nous : barre latérale, inspecteur, frise,
   feuille d'export.

Les couleurs reprennent celles de l'application **Prior** : un fond « papier » chaud, une encre presque noire, un
**seul accent corail** utilisé avec parcimonie (bouton principal, tête de lecture, interrupteurs) et une barre
latérale sombre dans les deux thèmes.

## Les jetons de design (« design tokens »)
Au lieu d'écrire `#fafaf9` partout, on **nomme les couleurs par leur rôle**, une seule fois :

```css
.root {
    -g-canvas: #fafaf9;      /* fond de la fenêtre */
    -g-panel: #ffffff;       /* panneaux */
    -g-ink: #1d1c1a;         /* texte principal */
    -g-muted: #6f6d67;       /* texte secondaire */
    -g-accent: #f35f43;      /* corail */
    ...
}
.toolbar .doc-title { -fx-text-fill: -g-ink; }     /* on utilise le RÔLE, pas la valeur */
```
- En JavaFX, ces « variables » s'appellent des **couleurs recherchées** (*looked-up colors*). On les déclare sur
  `.root` avec un nom qui commence par `-`, puis on les utilise ailleurs par ce nom. JavaFX les résout **au moment
  du dessin**, en remontant de nœud parent en nœud parent jusqu'à trouver la définition.
- **Mode sombre** : `.root.dark { -g-canvas: #191715; -g-ink: #efece8; ... }` redéfinit les **mêmes noms**. Il
  suffit d'ajouter ou de retirer la classe `dark` sur la racine (`AppTheme.markDark`) pour que toute la fenêtre
  se redessine avec les autres valeurs. Aucune règle de style n'est écrite en double.
- **Branchement sur AtlantaFX** : AtlantaFX utilise ses propres variables (`-color-bg-default`,
  `-color-accent-emphasis`…). On les fait pointer vers nos jetons :
  ```css
  -color-accent-emphasis: -g-accent-fill;   /* boutons « accent », interrupteurs, curseurs */
  -color-fg-default: -g-ink;
  ```
  Tous les contrôles AtlantaFX prennent alors nos couleurs, sans toucher à leur dessin.

### Pourquoi deux corails (`-g-accent` et `-g-accent-fill`) ?
Du texte blanc sur le corail vif `#f35f43` ne contraste pas assez (moins de 4,5:1, le minimum des règles
d'accessibilité WCAG). Le fond des boutons utilise donc un corail plus foncé (`#c9442a`). Le corail vif reste
réservé aux traits et aux icônes. C'est la règle suivie par Prior.

## Le code (`ui/AppTheme.java`)
```java
AppTheme.applyUserAgent();          // App.start, AVANT la scène : Primer clair ou sombre
Scene scene = new Scene(view.build(), 1360, 860);
AppTheme.install(scene);            // ajoute generique.css + classe « dark » si besoin
```
- `isDark()` : vrai en mode Sombre, ou en mode Système quand macOS est en sombre
  (`Platform.getPreferences().getColorScheme()`, disponible depuis JavaFX 22).
- `install` écoute `colorSchemeProperty()` : passer macOS en sombre change la fenêtre immédiatement.
- Le choix est rangé avec `java.util.prefs.Preferences` (un petit registre par utilisateur géré par Java), pas
  dans un fichier du projet.
- Les boîtes de dialogue (`Alert`) ont **leur propre scène** : `AppTheme.style(dialogPane)` leur pose la même
  feuille et le même mode, sinon elles resteraient dans les couleurs par défaut.

## Les icônes : Ikonli + Feather
```java
new FontIcon(Feather.FILM)          // une icône vectorielle, nette à toutes les tailles
```
**Ikonli** est une bibliothèque Maven (`ikonli-javafx` + `ikonli-feather-pack`) qui transforme une **police
d'icônes** en nœuds JavaFX. **Feather** est un jeu d'icônes à traits fins, sous licence MIT. Leur couleur et leur
taille se règlent en CSS (`-fx-icon-color`, `-fx-icon-size`), donc elles suivent le thème comme le reste. Les
émojis de la version précédente (🎬 📄) changeaient d'aspect selon le système et ne prenaient pas la couleur du
thème.

## Pièges rencontrés
- **Le sélecteur de thème ne changeait rien** (signalé par l'utilisateur). Au démarrage le thème était bon, mais
  un clic sur « Clair » ou « Sombre » ne faisait rien. En reproduisant le clic avec `DevRun --switch-theme sombre`,
  la console affichait `NullPointerException … ClassLoader.getResource` sur le thread « AppKit Thread ».
  L'explication tient en trois points :
  1. `getUserAgentStylesheet()` d'AtlantaFX renvoie un chemin **sans schéma** (`/atlantafx/base/theme/…css`) ;
  2. JavaFX le résout avec le *class loader de contexte* du thread courant ;
  3. sur Mac, le thread JavaFX **est** le thread AppKit de macOS, et pendant un clic son class loader de
     contexte vaut `null`. Au démarrage (`start`), il était encore défini : voilà pourquoi seul le premier thème
     marchait.

  Correction : on donne à JavaFX une **URL complète**, trouvée par la classe du thème elle-même :
  ```java
  String url = theme.getClass().getResource(theme.getUserAgentStylesheet()).toExternalForm();
  Application.setUserAgentStylesheet(url);   // « jar:file:…!/atlantafx/…/primer-dark.css »
  ```
  Leçon pour l'oral : un bug qui n'existe « qu'après le démarrage » vient souvent du **contexte d'exécution**
  (thread, class loader), pas de la logique.
- **Le fond restait blanc en thème sombre** (première version) : un panneau sans fond laisse voir celui de la
  fenêtre. Ici, `.root` reçoit `-fx-background-color: -g-canvas`.
- **Le code hexadécimal de la pipette était coupé** (« #ffd4… ») : `-fx-color-label-visible: false` n'affiche que
  le carré de couleur. L'utilisateur choisit une couleur, pas un code.
- **« Réglages » coupé en « Régl… »** au bas de la barre latérale : `setMinWidth(Region.USE_PREF_SIZE)` interdit
  au bouton de rétrécir sous sa taille naturelle. Un libellé de bouton ne doit jamais être coupé (règle de Prior).
- **Les captures automatiques changeaient le thème de l'utilisateur** : `DevRun --theme` utilise
  `AppTheme.use(mode)`, qui applique le mode sans l'enregistrer (contrairement à `set`).

## Questions possibles à l'oral
- **Pourquoi le thème ne changeait-il pas au clic ?** Le chemin de la feuille AtlantaFX était relatif. JavaFX le
  cherchait avec le class loader du thread, `null` sur le thread AppKit pendant un clic. Une URL complète
  (`getResource(...).toExternalForm()`) ne dépend plus du thread.
- **Pourquoi des jetons plutôt que des couleurs écrites partout ?** Pour changer une couleur à un seul endroit.
  C'est aussi ce qui permet le mode sombre : on redéfinit les jetons, pas les règles.
- **Que fait exactement AtlantaFX ?** Il dessine les contrôles (formes, états survol/focus, animations). Nous ne
  changeons que ses couleurs et ajoutons le style de nos propres zones.
- **Comment la fenêtre suit-elle le mode sombre de macOS ?** `Platform.getPreferences().colorSchemeProperty()`
  est observable : un écouteur réapplique le thème quand elle change.

## Questions de vérification
1. On veut un accent bleu au lieu du corail. Combien de lignes de `generique.css` faut-il changer, et lesquelles ?
2. Pourquoi `AppTheme.applyUserAgent()` est-il appelé AVANT `new Scene(...)` dans `App.start` ?
3. Une `Alert` ouverte en mode sombre apparaît claire. Quelle ligne de `Dialogs` a été oubliée ?
4. Pourquoi le premier thème s'appliquait-il bien au démarrage, alors que le changement au clic échouait ?
