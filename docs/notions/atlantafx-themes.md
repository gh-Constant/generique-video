# AtlantaFX : un look moderne pour JavaFX

| Primer Dark (par défaut) | Nord Light |
|---|---|
| ![Primer Dark](../images/atlantafx-primer-dark.png) | ![Nord Light](../images/atlantafx-nord-light.png) |

## Lancer l'application
```bash
mvn javafx:run
```
Maven télécharge AtlantaFX tout seul la première fois (dépendance du `pom.xml`). Le thème se change en haut à
droite de la fenêtre (menu « Thème »), sans redémarrer.

## L'idée en une phrase
JavaFX dessine tous ses contrôles avec une **feuille de style CSS** par défaut, appelée **Modena** (le look « gris
années 2010 »). AtlantaFX fournit **d'autres feuilles CSS complètes** (Primer, Nord, Cupertino, Dracula, en clair et
en sombre) : on remplace Modena par l'une d'elles, et **toute** l'application change d'apparence. Les contrôles
restent les mêmes (`Button`, `Slider`, `ComboBox`…), le code métier ne change pas.

## Les 3 morceaux de code

### 1. La dépendance (`pom.xml`)
```xml
<dependency>
  <groupId>io.github.mkpaz</groupId>
  <artifactId>atlantafx-base</artifactId>
  <version>2.0.1</version>
</dependency>
```

### 2. Appliquer un thème (`ui/Themes.java`, appelé dans `App.start`)
```java
Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());
```
- **User agent stylesheet** = la feuille de style de base de l'application, celle qui définit l'apparence de
  chaque contrôle. Il n'y en a qu'**une** à la fois : la poser remplace Modena (ou le thème précédent).
- C'est **statique et global** : un seul appel suffit pour toutes les fenêtres et boîtes de dialogue.
- On l'appelle **avant** de créer la scène, pour que tout soit dessiné directement avec le bon thème.
- Changer de thème plus tard (menu « Thème ») = rappeler la même méthode : JavaFX redessine tout immédiatement.
- `Themes.ALL` liste les 7 thèmes proposés ; chacun est un objet qui connaît le chemin de sa feuille CSS.

### 3. Des classes CSS au lieu de styles écrits en dur (`MainView`)
```java
title.getStyleClass().add(Styles.TITLE_2);          // avant : setStyle("-fx-font-size: 20px; …")
subtitle.getStyleClass().add(Styles.TEXT_MUTED);    // avant : setStyle("-fx-text-fill: #666;")
launchButton.getStyleClass().add(Styles.ACCENT);    // bouton principal, couleur d'accent du thème
cancelButton.getStyleClass().add(Styles.DANGER);    // bouton rouge « danger »
scroll.getStyleClass().add(Tweaks.EDGE_TO_EDGE);    // pas de bordure autour de la fenêtre
root.setStyle("-fx-background-color: -color-bg-default;");
```
- `Styles.TITLE_2`, `Styles.ACCENT`… sont de simples **chaînes** (`"title-2"`, `"accent"`) : des noms de classes
  CSS que chaque thème définit à sa façon. C'est le même principe que `class="..."` en HTML.
- Pourquoi c'est mieux que `setStyle("-fx-text-fill: #666;")` : un gris `#666` écrit en dur est lisible sur fond
  blanc mais **invisible sur fond sombre**. Une classe (ou une variable) laisse le thème choisir la bonne couleur.
- `-color-bg-default` est une **variable CSS** d'AtlantaFX (« couleur de fond par défaut du thème »). Elle vaut
  presque noir en Primer Dark et blanc en Nord Light.

## Le piège rencontré
Au premier essai en thème sombre, les contrôles étaient sombres mais **le fond restait blanc** : le panneau principal
(placé dans un `ScrollPane`) n'avait pas de fond à lui, donc le blanc de la fenêtre transparaissait. Correction :
lui donner le fond du thème avec `-color-bg-default` (et surtout pas `#000`, qui serait faux en thème clair).

## Ce qu'AtlantaFX ne change PAS
- Le moteur (`video/`, `render/`, `audio/`, `voice/`) : il ne connaît toujours pas JavaFX.
- Le fonctionnement de l'IHM (`Task`, liaisons, annulation) : seule l'apparence change.
- Les vidéos produites : le thème ne concerne que la fenêtre.

## Questions possibles à l'oral
- **Qu'est-ce qu'AtlantaFX ?** Une bibliothèque de thèmes CSS pour JavaFX (plus quelques contrôles en option, non
  utilisés ici) qui remplace le style Modena par défaut.
- **Comment change-t-on de thème à chaud ?** `Application.setUserAgentStylesheet(...)` avec la feuille d'un autre
  thème ; JavaFX réapplique le CSS à tous les nœuds.
- **Pourquoi des classes CSS plutôt que `setStyle` ?** Pour que les couleurs viennent du thème : un style écrit en
  dur ne s'adapte pas au mode sombre.

## Questions de vérification
1. Que se passerait-il si on appelait `setUserAgentStylesheet` dans `MainView` après `stage.show()` ?
2. Pourquoi `Styles.DANGER` sur « Annuler » est-il préférable à `setStyle("-fx-background-color: red;")` ?
3. Où est définie la valeur de `-color-bg-default`, et pourquoi n'est-elle pas la même dans tous les thèmes ?
