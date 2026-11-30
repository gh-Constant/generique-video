package fr.constant.generique.video;

import fr.constant.generique.error.CodecIndisponibleException;
import fr.constant.generique.error.FichierIntrouvableException;
import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.error.SortieImpossibleException;
import fr.constant.generique.error.VideoIllisibleException;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
import org.opencv.core.Mat;
import org.opencv.core.Size;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.VideoWriter;
import org.opencv.videoio.Videoio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Chef d'orchestre du traitement : lit la vidéo image par image, incruste le générique, écrit la sortie,
 * puis délègue le remux audio à ffmpeg. Voir docs/architecture.md pour le schéma complet.
 */
public class VideoProcessor {

    /**
     * Codecs essayés dans l'ordre pour un conteneur MP4/MOV (étape 03).
     * avc1 = H.264 (le meilleur, mais souvent absent des builds OpenCV), mp4v = MPEG-4 Part 2 (toujours là).
     */
    static final String[] FOURCC_MP4 = {"avc1", "mp4v"};

    /** Codec pour un conteneur AVI : Motion-JPEG, intégré à OpenCV lui-même (marche partout, fichiers lourds). */
    static final String[] FOURCC_AVI = {"MJPG"};

    /** Un VideoWriter ouvert + le codec qui a fonctionné (pour l'afficher à l'utilisateur). */
    record OpenedWriter(VideoWriter writer, String fourcc) {
    }

    /**
     * Étape 01 — ouvre la vidéo, lit ses propriétés, puis la referme.
     *
     * @throws FichierIntrouvableException si le fichier n'existe pas, est un dossier, ou n'est pas lisible
     * @throws VideoIllisibleException     si OpenCV n'arrive pas à l'ouvrir comme une vidéo
     */
    public static VideoInfo probe(Path video) throws GeneriqueException {
        // On réutilise open() : les vérifications d'ouverture servent aussi à l'étape 03 (copie) et 06 (rendu).
        VideoCapture capture = open(video);
        try {
            return readInfo(capture, video);
        } finally {
            // Exécuté dans TOUS les cas : return normal ou exception.
            // release() ferme le fichier et libère la mémoire native (C++) que le ramasse-miettes Java ne voit pas.
            capture.release();
        }
    }

    /** Lit les propriétés d'une capture déjà ouverte (étape 01, réutilisé par copy et process). */
    static VideoInfo readInfo(VideoCapture capture, Path video) throws VideoIllisibleException {
        // get() renvoie TOUJOURS un double, quelle que soit la propriété demandée.
        // Largeur, hauteur et nombre d'images sont des entiers → cast en int.
        int width = (int) capture.get(Videoio.CAP_PROP_FRAME_WIDTH);
        int height = (int) capture.get(Videoio.CAP_PROP_FRAME_HEIGHT);
        // Le fps reste en double : 29,97 fps (= 30000/1001) arrondi à 29 ou 30 décalerait le générique.
        double fps = capture.get(Videoio.CAP_PROP_FPS);
        // Nombre d'images lu dans l'EN-TÊTE du fichier (pas compté) : estimation, parfois fausse
        // de quelques images. On s'en sert pour la progression, jamais comme condition d'arrêt.
        int frameCount = (int) capture.get(Videoio.CAP_PROP_FRAME_COUNT);

        // Un fichier peut « s'ouvrir » sans contenir d'image exploitable (fichier tronqué, en-tête abîmé,
        // ou image renommée en .mp4 que OpenCV prend pour une séquence d'images).
        if (width <= 0 || height <= 0) {
            throw new VideoIllisibleException("La vidéo « " + video.getFileName()
                    + " » s'ouvre mais sa taille d'image est inconnue : le fichier est probablement abîmé.");
        }
        return new VideoInfo(width, height, fps, frameCount);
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

    /**
     * Étape 03 — recopie la vidéo image par image, sans modification.
     * C'est le squelette de la boucle de rendu : lire → (plus tard : incruster) → écrire.
     * Le son n'est PAS recopié (OpenCV ne gère que l'image) : ce sera le rôle de ffmpeg à l'étape 08.
     *
     * @return le nombre d'images réellement écrites
     */
    public long copy(Path input, Path output, ProgressListener progress) throws GeneriqueException {
        // 03.1 — ouvrir l'entrée et lire ses propriétés (code de l'étape 01 réutilisé).
        VideoCapture capture = open(input);
        OpenedWriter out = null;
        // UN SEUL Mat pour toute la boucle : read() réécrit dedans à chaque image.
        // Créer un new Mat() par image allouerait (et fuirait) des Mo de mémoire native à chaque tour.
        Mat frame = new Mat();
        boolean success = false;
        VideoInfo info;
        long written = 0;
        try {
            info = readInfo(capture, input);

            // 03.2 — ouvrir la sortie avec le premier codec disponible.
            out = openWriter(input, output, info);

            // 03.3 — la boucle. On s'arrête quand read() renvoie false (fin du fichier),
            // et SURTOUT PAS après info.frameCount() images : ce nombre n'est qu'une estimation.
            while (capture.read(frame)) {
                out.writer().write(frame);
                written++;
                progress.onProgress(written, info.frameCount(), "Copie (" + out.fourcc() + ")");
            }
            if (written == 0) {
                throw new VideoIllisibleException("La vidéo « " + input.getFileName()
                        + " » s'ouvre mais aucune image n'a pu être décodée.");
            }
            success = true;
        } finally {
            // 03.4 — libérer TOUT, dans tous les cas. Pour le writer, release() est aussi ce qui
            // FINALISE le fichier (écrit l'index du MP4) : sans lui, la vidéo serait illisible.
            frame.release();
            capture.release();
            if (out != null) {
                out.writer().release();
            }
            // En cas d'erreur au milieu, on ne laisse pas traîner une vidéo à moitié écrite.
            if (!success && out != null) {
                deleteQuietly(output);
            }
        }

        // 03.5 — on relit la sortie pour vérifier que le fps a été respecté. Sur Mac, OpenCV écrit les MP4
        // avec AVFoundation qui TRONQUE le fps (29,97 → 29) : la vidéo dure alors plus longtemps que l'originale
        // et le son serait décalé. On ne peut pas le corriger avec OpenCV ; ffmpeg le fera à l'étape 08.
        checkWrittenFps(output, info, progress);
        return written;
    }

    /** Prévient si la vidéo écrite n'a pas le même fps que l'originale (voir docs/03-recopier-video.md). */
    static void checkWrittenFps(Path output, VideoInfo expected, ProgressListener progress)
            throws GeneriqueException {
        double writtenFps = probe(output).fps();
        if (Math.abs(writtenFps - expected.fps()) > 0.01) {
            progress.onWarning(String.format(
                    "La vidéo a été écrite à %.2f images/s au lieu de %.3f (limite d'OpenCV) : elle durera %.2f s"
                            + " au lieu de %.2f s. Ce décalage sera corrigé par ffmpeg (étape 08).",
                    writtenFps, expected.fps(),
                    expected.frameCount() / writtenFps, expected.durationSeconds()));
        }
    }

    /**
     * Prépare le dossier de sortie puis essaie les codecs adaptés à l'extension jusqu'à ce que l'un marche.
     * L'appelant DOIT appeler {@code release()} sur le writer renvoyé.
     */
    static OpenedWriter openWriter(Path input, Path output, VideoInfo info) throws GeneriqueException {
        Path target = output.toAbsolutePath().normalize();

        // Écrire par-dessus la vidéo qu'on est en train de lire la détruirait : on refuse.
        if (target.equals(input.toAbsolutePath().normalize())) {
            throw new SortieImpossibleException("Le fichier de sortie doit être différent de la vidéo d'entrée.");
        }

        // Le dossier de sortie (ex. out/) est créé s'il n'existe pas.
        Path parent = target.getParent();
        try {
            Files.createDirectories(parent);
        } catch (IOException e) {
            throw new SortieImpossibleException("Impossible de créer le dossier de sortie « " + parent + " ».", e);
        }
        if (!Files.isWritable(parent)) {
            throw new SortieImpossibleException("Pas le droit d'écrire dans le dossier « " + parent + " ».");
        }

        // Le conteneur (extension) détermine les codecs possibles : MJPG ne va pas dans un .mp4.
        String name = target.getFileName().toString().toLowerCase();
        String[] candidates = name.endsWith(".avi") ? FOURCC_AVI : FOURCC_MP4;

        // La taille DOIT être exactement celle des images écrites, sinon write() les ignore… sans erreur.
        Size size = new Size(info.width(), info.height());
        for (String codec : candidates) {
            // fourcc = « four character code » : 4 lettres qui désignent le codec, codées dans un int.
            int fourcc = VideoWriter.fourcc(codec.charAt(0), codec.charAt(1), codec.charAt(2), codec.charAt(3));
            VideoWriter writer = new VideoWriter(target.toString(), fourcc, info.fps(), size, true);
            // Comme VideoCapture, VideoWriter ne lève pas d'exception : isOpened() dit si le codec est disponible.
            if (writer.isOpened()) {
                return new OpenedWriter(writer, codec);
            }
            writer.release();
        }
        throw new CodecIndisponibleException("Aucun codec vidéo disponible pour écrire « " + target.getFileName()
                + " » (essayés : " + String.join(", ", candidates) + ")."
                + (candidates == FOURCC_MP4 ? " Essayez une sortie en .avi." : ""));
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // On est déjà en train de gérer une erreur plus importante : on ne la masque pas avec celle-ci.
        }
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
