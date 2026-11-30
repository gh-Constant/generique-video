# 00 — Setup du projet ✅

## Objectif
Avoir un projet qui compile, des tests qui passent, une fenêtre qui s'ouvre et des vidéos de test.

## Ce qui est déjà en place
- `pom.xml` : code Java 21 (`release 21`), compilé avec un JDK 23+ (exigé par JavaFX 25.0.1), OpenCV 4.9 (`org.openpnp:opencv`, natif inclus pour macOS/Linux/Windows), JUnit 5.
- `OpenCvLoader.load()` : charge la librairie native (à appeler avant toute classe OpenCV).
- Squelette de toutes les classes : chaque méthode à écrire lève `UnsupportedOperationException("TODO étape X.Y")`.
- Tests : `OpenCvSmokeTest` actif ; les autres sont `@Disabled` et seront activés à leur étape.
- CI GitHub Actions : `mvn verify` à chaque push.
- `CliMain` : le découpage des arguments est fait, il appelle les méthodes du moteur.

## Checklist
- [x] `scripts/check-env.sh` tout vert
- [x] `mvn verify` → `BUILD SUCCESS`, 1 test exécuté, les autres ignorés
- [x] `mvn javafx:run` ouvre une fenêtre « Générique vidéo »
- [x] `scripts/make-test-videos.sh` → `samples/videos/test.mp4`, `test-audio.mp4`, `test-long-720p.mp4`
- [ ] Ouvrir le projet dans ton IDE (IntelliJ : *Open* → `pom.xml` → *Open as Project*)
- [ ] Lire [architecture.md](architecture.md) en entier
- [ ] Créer ta première branche : `git switch -c etape-01-lire-video`

## Vérifier
```bash
mvn verify
mvn -q compile exec:java -Dexec.args="info samples/videos/test.mp4"
# → "Pas encore implémenté → TODO étape 01 ..." : normal, c'est la prochaine étape !
```

## Questions possibles à l'oral
- Comment OpenCV (C++) est-il utilisable depuis Java ? *(bindings JNI + librairie native chargée au démarrage)*
- Pourquoi une classe `Launcher` en plus de `App` ?
