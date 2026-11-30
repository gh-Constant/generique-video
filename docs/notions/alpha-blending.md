# Alpha blending : poser un calque transparent sur une image

Le calque du générique (BGRA) contient du texte opaque et beaucoup de pixels transparents.
Pour l'incruster, on mélange chaque pixel avec la frame vidéo selon son alpha.

## La formule

Pour chaque pixel et chaque canal B, G, R :

```
a        = alpha / 255.0            // 0.0 = transparent, 1.0 = opaque
résultat = a * texte + (1 - a) * frame
```

- `alpha = 0` → on garde la frame ;
- `alpha = 255` → on voit le texte ;
- entre les deux → bords du texte antialiasés, fondu, ombre... C'est ce qui rend le texte lisse.

Le résultat doit être ramené en entier entre 0 et 255 (arrondi + bornage).

## Implémentation 1 : boucle sur des tableaux d'octets (simple à comprendre)

```java
byte[] base = new byte[(int) (zone.total() * 3)];
byte[] over = new byte[(int) (calque.total() * 4)];
zone.get(0, 0, base);
calque.get(0, 0, over);
for (int p = 0; p < nbPixels; p++) {
    int a = over[p * 4 + 3] & 0xFF;     // & 0xFF : les byte Java sont signés (-128..127) !
    if (a == 0) continue;               // optimisation : la plupart des pixels sont transparents
    // ... mélanger les 3 canaux ...
}
zone.put(0, 0, base);
```

Pièges : `byte` signé (toujours `& 0xFF`), index `p * 3` côté frame et `p * 4` côté calque.

## Implémentation 2 : opérations matricielles OpenCV

```java
List<Mat> canaux = new ArrayList<>();
Core.split(calqueBgra, canaux);          // B, G, R, A séparés
Mat alpha = new Mat();
canaux.get(3).convertTo(alpha, CvType.CV_32F, 1.0 / 255);   // 0..1
// convertir aussi texte et frame en CV_32F, puis :
// Core.multiply, Core.subtract (1 - alpha), Core.add, Core.merge, convertTo(CV_8U)
```

Plus court à écrire une fois maîtrisé, et le code C++ d'OpenCV est vectorisé (SIMD). Bien penser à
`release()` les `Mat` intermédiaires si on les crée à chaque frame.

## Performance

- Ne mélanger que la **zone utile** (ROI) : en mode droit, seulement la bande de lignes où le texte
  est présent ; pas l'image entière.
- Sauter les pixels avec `alpha == 0` dans la version boucle.
- Réutiliser les tableaux / `Mat` d'une frame à l'autre plutôt que les réallouer.
- Mesurer : `System.nanoTime()` autour de l'incrustation, afficher le temps moyen par frame.
  Pour une vidéo 720p à 30 fps, viser quelques millisecondes.

## Alpha prémultiplié (pour la culture)

Certaines bibliothèques stockent `couleur * alpha` au lieu de `couleur` (« premultiplied alpha »).
La formule devient `résultat = texte_premult + (1 - a) * frame`. Java2D peut produire ce format
(`TYPE_4BYTE_ABGR_PRE`) ; ici on utilise `TYPE_4BYTE_ABGR`, **non** prémultiplié, donc la formule
classique s'applique. Mélanger les deux conventions donne des bords trop sombres ou trop clairs.

## Pour aller plus loin

- [Javadoc OpenCV 4.9 — `Core` (split, merge, multiply, addWeighted)](https://docs.opencv.org/4.9.0/javadoc/org/opencv/core/Core.html)
- [Tutoriel OpenCV — Adding (blending) two images](https://docs.opencv.org/4.9.0/d5/dc4/tutorial_adding_images.html)
- [Wikipédia — Alpha compositing](https://en.wikipedia.org/wiki/Alpha_compositing)
