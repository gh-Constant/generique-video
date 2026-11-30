package fr.constant.generique.video;

import fr.constant.generique.error.FichierIntrouvableException;
import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.error.VideoIllisibleException;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Chef d'orchestre du traitement : lit la vidéo image par image, incruste le générique, écrit la sortie,
 * puis délègue le remux audio à ffmpeg. Voir docs/architecture.md pour le schéma complet.
 */
public class VideoProcessor {

    /** Codecs essayés dans l'ordre pour VideoWriter (étape 03). */
    static final String[] FOURCC_CANDIDATES = {"avc1", "mp4v", "MJPG"};

    /**
     * Étape 01 — ouvre la vidéo, lit ses propriétés, puis la referme.
     *
     * @throws FichierIntrouvableException si le fichier n'existe pas, est un dossier, ou n'est pas lisible
     * @throws VideoIllisibleException     si OpenCV n'arrive pas à l'ouvrir comme une vidéo
     */
    public static VideoInfo probe(Path video) throws GeneriqueException {
        // On réutilise open() : les vérifications d'ouverture serviront aussi à l'étape 03 (copie) et 06 (rendu).
        VideoCapture capture = open(video);
        try {
            // get() renvoie TOUJOURS un double, quelle que soit la propriété demandée.
            // Largeur, hauteur et nombre d'images sont des entiers → cast en int.
            int width = (int) capture.get(Videoio.CAP_PROP_FRAME_WIDTH);
            int height = (int) capture.get(Videoio.CAP_PROP_FRAME_HEIGHT);
            // Le fps reste en double : 29,97 fps (= 30000/1001) arrondi à 29 ou 30 décalerait le générique.
            double fps = capture.get(Videoio.CAP_PROP_FPS);
            // Nombre d'images lu dans l'EN-TÊTE du fichier (pas compté) : estimation, parfois fausse
            // de quelques images. On s'en sert pour la progression, jamais comme condition d'arrêt.
            int frameCount = (int) capture.get(Videoio.CAP_PROP_FRAME_COUNT);

            // Un fichier peut « s'ouvrir » sans contenir d'image exploitable (fichier tronqué, en-tête abîmé).
            if (width <= 0 || height <= 0) {
                throw new VideoIllisibleException("La vidéo « " + video.getFileName()
                        + " » s'ouvre mais sa taille d'image est inconnue : le fichier est probablement abîmé.");
            }
            return new VideoInfo(width, height, fps, frameCount);
        } finally {
            // Exécuté dans TOUS les cas : return normal ou exception.
            // release() ferme le fichier et libère la mémoire native (C++) que le ramasse-miettes Java ne voit pas.
            capture.release();
        }
    }

    /**
     * Ouvre une vidéo en lecture et garantit qu'elle est utilisable.
     * L'appelant DOIT appeler {@code release()} sur le résultat (dans un finally).
     */
    static VideoCapture open(Path video) throws GeneriqueException {
        // 01.1 — VideoCapture ne lève jamais d'exception : sur un fichier absent, il renvoie juste un objet
        // « fermé ». On vérifie donc nous-mêmes AVANT, pour pouvoir dire précisément ce qui ne va pas.
        // isRegularFile : exclut les dossiers (Files.exists serait vrai pour un dossier).
        if (!Files.isRegularFile(video) || !Files.isReadable(video)) {
            throw new FichierIntrouvableException("La vidéo « " + video.toAbsolutePath()
                    + " » est introuvable ou n'est pas lisible.");
        }

        // 01.2 — OpenCV est une librairie C++ : elle attend une chaîne, pas un objet Path Java.
        VideoCapture capture = new VideoCapture(video.toAbsolutePath().toString());

        // isOpened() est le SEUL moyen de savoir si l'ouverture a réussi (décodeur trouvé, format reconnu).
        if (!capture.isOpened()) {
            capture.release(); // on libère même en cas d'échec, l'objet natif a été créé
            throw new VideoIllisibleException("Impossible de lire « " + video.getFileName()
                    + " » : ce n'est pas une vidéo reconnue, ou le fichier est abîmé.");
        }
        return capture;
    }

    /** Étape 03 — recopie la vidéo frame par frame, sans modification (pour valider lecture + écriture). */
    public void copy(Path input, Path output, ProgressListener progress) throws GeneriqueException {
        // TODO étape 03.1 — ouvrir l'entrée, lire VideoInfo
        // TODO étape 03.2 — openWriter(...) : essayer chaque FOURCC jusqu'à ce que isOpened() soit vrai
        // TODO étape 03.3 — boucle while (capture.read(frame)) { writer.write(frame); progress... }
        // TODO étape 03.4 — release() des deux dans un finally
        throw new UnsupportedOperationException("TODO étape 03 — voir docs/03-recopier-video.md");
    }

    /**
     * Étapes 06 → 08 — le rendu complet.
     * @return le chemin de la vidéo finale
     */
    public Path process(RenderSettings settings, ProgressListener progress) throws GeneriqueException {
        // TODO étape 06.5 — lire le générique (CreditsReader) puis le rendre (TextRenderer + ImageConverter) UNE fois
        // TODO étape 06.6 — créer le ScrollCalculator (et le PerspectiveWarper si mode PERSPECTIVE, étape 07)
        // TODO étape 06.7 — boucle sur les frames : t = index / fps ; si visible, incruster ; écrire
        // TODO étape 08   — si keepAudio : écrire dans un fichier temporaire puis AudioRemuxer vers la sortie
        // TODO étape 09   — appeler progress.onProgress(...) et sortir si progress.isCancelled()
        throw new UnsupportedOperationException("TODO étape 06 — voir docs/06-incrustation-droite.md");
    }
}
