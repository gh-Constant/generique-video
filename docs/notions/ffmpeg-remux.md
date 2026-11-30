# ffmpeg : remettre le son (remux) depuis Java

OpenCV ne lit et n'écrit **que les images**. La vidéo qu'il produit est muette. On utilise ffmpeg
pour recopier la bande son de la vidéo d'origine dans la vidéo traitée.

## Conteneur, codec, flux

- **Conteneur** (`.mp4`, `.mkv`, `.avi`) : la « boîte » qui range plusieurs flux et leur synchronisation.
- **Flux** (*stream*) : une piste vidéo, une piste audio, des sous-titres...
- **Codec** : la façon dont un flux est compressé (H.264, MPEG-4, AAC, MP3...).

**Remux** = changer de boîte / réassembler des flux **sans les décompresser** (`-c copy`) : très
rapide, aucune perte. **Ré-encoder** = décompresser puis recompresser : lent, légère perte, mais permet
de changer de codec.

## La commande du sujet, flag par flag

```bash
ffmpeg -y \
    -i video-traitee-sans-audio.mp4 \
    -i video-originale.mp4 \
    -map 0:v:0 \
    -map 1:a? \
    -c:v copy \
    -c:a copy \
    -shortest \
    video-finale.mp4
```

| Option | Rôle |
|---|---|
| `-y` | écrase la sortie sans poser de question (sinon ffmpeg attend une réponse au clavier → blocage depuis Java !) |
| `-i A -i B` | deux entrées, numérotées **0** et **1** |
| `-map 0:v:0` | prendre le 1er flux vidéo de l'entrée 0 (la vidéo traitée) |
| `-map 1:a?` | prendre les flux audio de l'entrée 1 ; le `?` = « s'il y en a » → pas d'erreur sans audio |
| `-c:v copy` | ne pas ré-encoder la vidéo |
| `-c:a copy` | ne pas ré-encoder l'audio |
| `-shortest` | s'arrêter à la fin du flux le plus court (évite quelques frames noires en fin) |

## Rendre la vidéo lisible partout

Si OpenCV n'a pu écrire qu'en `mp4v` ou `MJPG`, certains lecteurs la lisent mal. On peut profiter
du passage par ffmpeg pour ré-encoder en H.264 :

```bash
-c:v libx264 -pix_fmt yuv420p -crf 20 -preset medium
```

`-pix_fmt yuv420p` est indispensable pour QuickTime et les navigateurs.

## Vérifier les flux avec ffprobe

```bash
ffprobe -v error -show_entries stream=index,codec_type,codec_name -of compact video.mp4
ffprobe -v error -select_streams a -show_entries stream=index -of csv=p=0 video.mp4   # vide = pas d'audio
```

## Appeler ffmpeg depuis Java

```java
List<String> cmd = List.of("ffmpeg", "-y", "-i", a.toString(), /* ... */ sortie.toString());
Process p = new ProcessBuilder(cmd)
        .redirectErrorStream(true)          // stdout + stderr dans un seul flux
        .start();
String log;
try (InputStream in = p.getInputStream()) {
    log = new String(in.readAllBytes(), StandardCharsets.UTF_8);   // LIRE la sortie
}
int code = p.waitFor();                     // 0 = succès
```

- Passer les arguments en **liste** (pas une chaîne unique) : les chemins avec espaces fonctionnent.
- **Lire la sortie** du processus : ffmpeg écrit beaucoup de logs ; si personne ne les lit, le tampon
  du système se remplit et ffmpeg se bloque pour toujours (interblocage classique).
- `code != 0` → échec : afficher les dernières lignes du log dans le message d'erreur.
- `IOException` au `start()` → ffmpeg n'est pas installé / pas dans le `PATH`. Depuis une appli
  lancée hors terminal sur macOS, le `PATH` peut ne pas contenir `/opt/homebrew/bin` : prévoir un
  chemin configurable.

## Fichier temporaire

```java
Path tmp = Files.createTempFile("generique-", ".mp4");
try {
    // OpenCV écrit dans tmp, puis ffmpeg : tmp + originale → sortie finale
} finally {
    Files.deleteIfExists(tmp);
}
```

## Les vidéos de test du sujet

```bash
ffmpeg -y -f lavfi -i testsrc2=size=640x360:rate=25 -t 5 test.mp4
ffmpeg -y -f lavfi -i testsrc2=size=640x360:rate=25 \
       -f lavfi -i sine=frequency=440:sample_rate=44100 \
       -t 5 -c:v libx264 -pix_fmt yuv420p -c:a aac -shortest test-audio.mp4
```

`scripts/make-test-videos.sh` les génère dans `samples/videos/`.

## Pour aller plus loin

- [Documentation ffmpeg (options `-map`, `-c`, `-shortest`)](https://ffmpeg.org/ffmpeg.html)
- [Documentation ffprobe](https://ffmpeg.org/ffprobe.html)
- [Javadoc Java — `ProcessBuilder`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/ProcessBuilder.html)
