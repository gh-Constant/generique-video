package fr.constant.generique.video;

import fr.constant.generique.audio.AudioRemuxer;
import fr.constant.generique.audio.FfmpegRunner;
import fr.constant.generique.audio.NarrationMixer;
import fr.constant.generique.error.CodecIndisponibleException;
import fr.constant.generique.error.FfmpegException;
import fr.constant.generique.error.FichierIntrouvableException;
import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.error.RenduAnnuleException;
import fr.constant.generique.error.SortieImpossibleException;
import fr.constant.generique.error.VideoIllisibleException;
import fr.constant.generique.io.CreditsReader;
import fr.constant.generique.model.CreditsText;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;
import fr.constant.generique.render.CreditsOverlay;
import fr.constant.generique.render.RenderedCredits;
import fr.constant.generique.render.ScrollCalculator;
import fr.constant.generique.render.TextRenderer;
import fr.constant.generique.voice.NarrationClip;
import fr.constant.generique.voice.NarrationPlan;
import fr.constant.generique.voice.NarrationPlanner;
import fr.constant.generique.voice.SpokenLine;
import fr.constant.generique.voice.VoiceEngine;
import org.opencv.core.Mat;
import org.opencv.core.Size;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.VideoWriter;
import org.opencv.videoio.Videoio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Chef d'orchestre du traitement : lit la vidéo image par image, incruste le générique, écrit la sortie,
 * puis délègue le remux audio à ffmpeg. Voir docs/architecture.md pour le schéma complet.
 */
public class VideoProcessor {

    private final FfmpegRunner ffmpeg;
    /** 12 — moteur de voix pour la narration (null = pas de narration possible). */
    private VoiceEngine voiceEngine;

    public VideoProcessor() {
        this(new FfmpegRunner());
    }

    /** Permet d'injecter un FfmpegRunner (tests, chemin personnalisé). */
    public VideoProcessor(FfmpegRunner ffmpeg) {
        this.ffmpeg = ffmpeg;
    }

    /** 12 — choisit le moteur de voix utilisé quand {@code settings.narration()} est vrai. */
    public void setVoiceEngine(VoiceEngine voiceEngine) {
        this.voiceEngine = voiceEngine;
    }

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
     * Ce qu'on fait subir à chaque image avant de l'écrire. {@code t} = instant de l'image en secondes.
     * Copie : rien. Rendu : incruster le générique ({@link CreditsOverlay#apply}).
     */
    @FunctionalInterface
    interface FrameFilter {
        void apply(Mat frameBgr, double t);
    }

    /** Résultat d'un encodage : nombre d'images écrites, codec utilisé, propriétés de l'entrée. */
    record EncodeResult(long frames, String fourcc, VideoInfo info) {
    }

    /**
     * Étape 03 — recopie la vidéo image par image, sans modification.
     * Le son n'est PAS recopié (OpenCV ne gère que l'image) : ce sera le rôle de ffmpeg à l'étape 08.
     *
     * @return le nombre d'images réellement écrites
     */
    public long copy(Path input, Path output, ProgressListener progress) throws GeneriqueException {
        // Filtre « ne rien faire » : la copie est le cas particulier du rendu où l'on n'incruste rien.
        EncodeResult result = encode(input, output, progress, "Copie", (frame, t) -> { });
        // 03.5 — vérifier que le fps a été respecté (voir checkWrittenFps).
        checkWrittenFps(output, result.info(), progress);
        return result.frames();
    }

    /**
     * La boucle commune à la copie (étape 03) et au rendu (étape 06) : lire → filtrer → écrire.
     * Écrire cette boucle UNE fois évite de dupliquer la gestion des erreurs et des release().
     */
    EncodeResult encode(Path input, Path output, ProgressListener progress, String label, FrameFilter filter)
            throws GeneriqueException {
        // 03.1 — ouvrir l'entrée et lire ses propriétés (code de l'étape 01 réutilisé).
        VideoCapture capture = open(input);
        OpenedWriter out = null;
        // UN SEUL Mat pour toute la boucle : read() réécrit dedans à chaque image.
        // Créer un new Mat() par image allouerait (et fuirait) des Mo de mémoire native à chaque tour.
        Mat frame = new Mat();
        boolean success = false;
        try {
            VideoInfo info = readInfo(capture, input);
            if (info.fps() <= 0) {
                throw new VideoIllisibleException("La vidéo « " + input.getFileName()
                        + " » n'indique pas sa cadence (images par seconde) : impossible de la traiter.");
            }

            // 03.2 — ouvrir la sortie avec le premier codec disponible.
            out = openWriter(input, output, info);

            // 03.3 — la boucle. On s'arrête quand read() renvoie false (fin du fichier),
            // et SURTOUT PAS après info.frameCount() images : ce nombre n'est qu'une estimation.
            long index = 0;
            while (capture.read(frame)) {
                // 09 — annulation : on vérifie à chaque image. Lever une exception fait passer par le finally,
                // qui libère tout et supprime le fichier partiel.
                if (progress.isCancelled()) {
                    throw new RenduAnnuleException();
                }
                // 06.7 — l'instant de l'image vient de son NUMÉRO, pas d'une horloge : rendu déterministe.
                double t = index / info.fps();
                filter.apply(frame, t);
                out.writer().write(frame);
                index++;
                progress.onProgress(index, info.frameCount(), label + " (" + out.fourcc() + ")");
            }
            if (index == 0) {
                throw new VideoIllisibleException("La vidéo « " + input.getFileName()
                        + " » s'ouvre mais aucune image n'a pu être décodée.");
            }
            success = true;
            return new EncodeResult(index, out.fourcc(), info);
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
    }

    /** Prévient si la vidéo écrite n'a pas le même fps que l'originale (voir docs/03-recopier-video.md). */
    static void checkWrittenFps(Path output, VideoInfo expected, ProgressListener progress)
            throws GeneriqueException {
        double writtenFps = probe(output).fps();
        if (Math.abs(writtenFps - expected.fps()) > 0.01) {
            progress.onWarning(String.format(
                    "La vidéo a été écrite à %.2f images/s au lieu de %.3f (limite d'OpenCV) : elle durera %.2f s"
                            + " au lieu de %.2f s. Le rendu complet corrige ce décalage avec ffmpeg (s'il est installé).",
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

        prepareOutputDirectory(target);
        // Sur Mac, AVFoundation REFUSE d'écrire dans un fichier qui existe déjà (isOpened() faux, comme si aucun
        // codec n'était disponible !). On supprime donc l'ancienne sortie : « écraser » devient explicite.
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new SortieImpossibleException("Impossible de remplacer « " + target.getFileName()
                    + " » (fichier ouvert dans un autre programme ?).", e);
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

    /** Le dossier de sortie (ex. out/) est créé s'il n'existe pas ; on vérifie qu'on peut y écrire. */
    static void prepareOutputDirectory(Path output) throws SortieImpossibleException {
        Path parent = output.toAbsolutePath().normalize().getParent();
        try {
            Files.createDirectories(parent);
        } catch (IOException e) {
            throw new SortieImpossibleException("Impossible de créer le dossier de sortie « " + parent + " ».", e);
        }
        if (!Files.isWritable(parent)) {
            throw new SortieImpossibleException("Pas le droit d'écrire dans le dossier « " + parent + " ».");
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // On est déjà en train de gérer une erreur plus importante : on ne la masque pas avec celle-ci.
        }
    }

    /**
     * Étapes 06 → 08 — le rendu complet : incrustation par OpenCV, puis finalisation par ffmpeg
     * (son d'origine, correction de la cadence).
     * @return le chemin de la vidéo finale
     */
    public Path process(RenderSettings settings, ProgressListener progress) throws GeneriqueException {
        Path input = settings.inputVideo();
        Path output = settings.outputVideo();
        if (output.toAbsolutePath().normalize().equals(input.toAbsolutePath().normalize())) {
            throw new SortieImpossibleException("Le fichier de sortie doit être différent de la vidéo d'entrée.");
        }

        // 06.5 — lire le générique AVANT d'ouvrir la vidéo : si le texte est absent ou vide,
        // on échoue immédiatement, sans avoir rien écrit.
        CreditsText credits = new CreditsReader().read(settings.creditsFile());
        VideoInfo info = probe(input);
        // 10 — la vraie sortie est vérifiée tout de suite : avec ffmpeg, OpenCV écrit dans un dossier temporaire,
        // et un dossier de sortie interdit ne serait sinon découvert qu'à la toute fin, après tout le rendu.
        prepareOutputDirectory(output);

        // 08 — ffmpeg est indispensable pour le son. On vérifie AVANT les minutes de rendu, pas après.
        boolean ffmpegOk = ffmpeg.isAvailable();
        // 11.4 — WebM et GIF ne sont produits que par ffmpeg (OpenCV écrit d'abord un MP4 temporaire).
        if (needsFfmpeg(output) && !ffmpegOk) {
            throw new CodecIndisponibleException("L'export en ." + AudioRemuxer.extension(output)
                    + " nécessite ffmpeg, introuvable sur cette machine. Choisissez .mp4 ou .avi, ou installez ffmpeg.");
        }
        if (settings.keepAudio() && !ffmpegOk) {
            throw new FfmpegException("Conserver la bande son nécessite ffmpeg, introuvable sur cette machine."
                    + " Installez-le (brew install ffmpeg) ou décochez « Conserver la bande son ».");
        }

        // 12 — narration : tout ce qui pourrait l'empêcher est vérifié AVANT le rendu.
        boolean narrate = checkNarration(settings, ffmpegOk, progress);

        // 08 — avec ffmpeg, OpenCV écrit d'abord une vidéo TEMPORAIRE muette ; ffmpeg produira la vraie sortie.
        Path encoded = ffmpegOk ? createTempVideo(output) : output;
        try {
            EncodeResult result;
            NarrationPlan plan = null;
            // 06.6 — tout ce qui ne change pas d'une image à l'autre est préparé UNE fois dans CreditsOverlay.
            try (CreditsOverlay overlay = new CreditsOverlay(settings, info, credits)) {
                warnIfTruncated(overlay.scroll(), progress);
                if (narrate) {
                    // 12 — la synthèse vocale est faite AVANT l'incrustation : si le moteur échoue, on le sait
                    // tout de suite, sans avoir attendu tout le rendu vidéo.
                    Path voiceDir = Files.createDirectories(encoded.getParent().resolve("voix"));
                    List<SpokenLine> spoken = voiceEngine.synthesize(credits.spokenLines(), voiceDir, progress);
                    plan = new NarrationPlanner(NarrationPlanner.DEFAULT_READING_LINE)
                            .plan(spoken, overlay.rendered(), overlay.scroll());
                    warnAboutPlan(plan, overlay.scroll(), progress);
                }
                // 06.7 — la boucle commune, avec comme filtre « incruster le générique à l'instant t ».
                try {
                    result = encode(input, encoded, progress, "Incrustation", overlay::apply);
                } catch (CodecIndisponibleException e) {
                    if (!ffmpegOk || encoded.toString().endsWith(".avi")) {
                        throw e;
                    }
                    // 13 — OpenCV sans encodeur MP4 (build Linux d'openpnp, sans ffmpeg intégré) : le temporaire est
                    // écrit en Motion-JPEG/AVI, qu'OpenCV sait toujours écrire ; ffmpeg le convertira en H.264.
                    // Rien n'a été écrit : l'échec a lieu à l'ouverture du VideoWriter, avant la première image.
                    encoded = encoded.resolveSibling("video-muette.avi");
                    result = encode(input, encoded, progress, "Incrustation", overlay::apply);
                }
            }
            if (plan != null && !plan.clips().isEmpty()) {
                // 12 — étape 08 vers un fichier intermédiaire, puis mixage de la voix vers la vraie sortie.
                Path withoutVoice = encoded.resolveSibling("sans-voix." + AudioRemuxer.extension(output));
                finishWithFfmpeg(settings, result, encoded, withoutVoice, progress);
                progress.onProgress(-1, -1, "Mixage de la voix…");
                new NarrationMixer(ffmpeg).mix(withoutVoice, plan.clips(), output, result.frames() / info.fps());
            } else if (ffmpegOk) {
                finishWithFfmpeg(settings, result, encoded, output, progress);
            } else {
                checkWrittenFps(output, info, progress);
            }
        } catch (IOException e) {
            throw new SortieImpossibleException("Impossible de créer le dossier temporaire de la voix.", e);
        } finally {
            // 08 — le dossier temporaire (vidéo muette, WAV de la voix...) est supprimé dans tous les cas
            // (succès, erreur, annulation).
            if (ffmpegOk) {
                deleteRecursively(encoded.getParent());
            }
        }
        return output;
    }

    /**
     * 12 — Vérifie, avant toute la durée du rendu, que la narration est possible.
     *
     * @return vrai s'il faut lire le générique à voix haute
     */
    private boolean checkNarration(RenderSettings settings, boolean ffmpegOk, ProgressListener progress)
            throws GeneriqueException {
        if (!settings.narration()) {
            return false;
        }
        if (AudioRemuxer.extension(settings.outputVideo()).equals("gif")) {
            progress.onWarning("Un GIF n'a pas de son : la narration est ignorée.");
            return false;
        }
        if (!ffmpegOk) {
            throw new FfmpegException("La narration nécessite ffmpeg (pour mixer la voix), introuvable sur cette"
                    + " machine. Installez-le (brew install ffmpeg) ou décochez « Narration ».");
        }
        if (voiceEngine == null) {
            throw new GeneriqueException("Narration demandée, mais aucun moteur de voix n'a été choisi.");
        }
        if (!voiceEngine.isAvailable()) {
            throw new GeneriqueException("Le moteur de voix « " + voiceEngine.name() + " » n'est pas disponible"
                    + " sur cette machine. Choisissez-en un autre (voir voice/README.md pour l'installation).");
        }
        return true;
    }

    /** 12.5 — Explique à l'utilisateur ce que la planification a dû adapter, et comment l'éviter. */
    static void warnAboutPlan(NarrationPlan plan, ScrollCalculator scroll, ProgressListener progress) {
        if (plan.shifted() > 0 && plan.maxSpeed() < scroll.speedPxPerSec()) {
            progress.onWarning(String.format(
                    "%d phrase(s) retardée(s) pour ne pas se chevaucher : la voix prend du retard sur le texte."
                            + " Pour une lecture synchronisée, ralentissez à %.0f px/s au plus.",
                    plan.shifted(), Math.floor(plan.maxSpeed())));
        }
        if (plan.dropped() > 0) {
            progress.onWarning(plan.dropped() + " ligne(s) ne seront pas lues : elles arriveraient après la fin"
                    + " de la vidéo.");
        }
        List<NarrationClip> clips = plan.clips();
        if (!clips.isEmpty() && clips.get(clips.size() - 1).endSeconds() > scroll.videoDuration()) {
            progress.onWarning("La dernière phrase lue sera coupée par la fin de la vidéo.");
        }
    }

    /** Supprime un dossier et tout son contenu, sans jamais lever d'erreur (nettoyage de fin). */
    private static void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        // On trie en ordre inverse pour supprimer le contenu AVANT le dossier qui le contient.
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(VideoProcessor::deleteQuietly);
        } catch (IOException e) {
            // tant pis : le système videra le dossier temporaire tôt ou tard
        }
    }

    /**
     * IHM — Ce que l'interface doit savoir pour guider l'utilisateur AVANT le rendu : la vidéo, la hauteur du texte
     * rendu avec ces réglages (police, taille, largeur de la vidéo) et l'écart le plus petit entre deux lignes.
     * Avec ça, l'IHM convertit une DURÉE de défilement choisie par l'utilisateur en vitesse (px/s).
     *
     * @param minLineGap plus petit écart vertical (px) entre deux lignes lues, ou 0 s'il n'y a qu'une ligne
     */
    public record Analysis(VideoInfo video, int textHeight, int lineCount, int minLineGap) {

        /** Vitesse pour que le texte traverse l'écran en {@code seconds} : (H + hTexte) / durée. */
        public double speedForDuration(double seconds) {
            return (video.height() + textHeight) / seconds;
        }

        /** L'inverse : durée du défilement à une vitesse donnée. */
        public double durationAtSpeed(double speedPxPerSec) {
            return (video.height() + textHeight) / speedPxPerSec;
        }
    }

    /** IHM — Mesure la vidéo et le texte (rendu une fois, comme au vrai rendu) : quelques dizaines de ms. */
    public static Analysis analyze(RenderSettings settings) throws GeneriqueException {
        CreditsText credits = new CreditsReader().read(settings.creditsFile());
        VideoInfo info = probe(settings.inputVideo());
        RenderedCredits rendered = new TextRenderer(settings.fontFamily(), settings.fontSize(), settings.textColor(),
                info.width()).render(credits);
        List<Integer> centers = rendered.lineCenterY();
        int minGap = 0;
        for (int i = 1; i < centers.size(); i++) {
            int gap = centers.get(i) - centers.get(i - 1);
            minGap = minGap == 0 ? gap : Math.min(minGap, gap);
        }
        return new Analysis(info, rendered.image().getHeight(), centers.size(), minGap);
    }

    /** Formats que seul ffmpeg sait écrire. */
    static boolean needsFfmpeg(Path output) {
        String ext = AudioRemuxer.extension(output);
        return ext.equals("webm") || ext.equals("gif");
    }

    /**
     * 11.7 — Aperçu : UNE image de la vidéo à l'instant t, avec le générique incrusté exactement comme dans le
     * rendu final (même CreditsOverlay). L'appelant doit faire release() sur le Mat renvoyé.
     */
    public Mat preview(RenderSettings settings, double t) throws GeneriqueException {
        CreditsText credits = new CreditsReader().read(settings.creditsFile());
        VideoCapture capture = open(settings.inputVideo());
        try {
            VideoInfo info = readInfo(capture, settings.inputVideo());
            try (CreditsOverlay overlay = new CreditsOverlay(settings, info, credits)) {
                // Se placer directement sur la bonne image au lieu de lire toutes les précédentes.
                long index = Math.max(0, Math.min(info.frameCount() - 1, Math.round(t * info.fps())));
                capture.set(Videoio.CAP_PROP_POS_FRAMES, index);
                Mat frame = new Mat();
                if (!capture.read(frame)) {
                    frame.release();
                    throw new VideoIllisibleException("Impossible de lire l'image à " + t + " s.");
                }
                overlay.apply(frame, index / info.fps());
                return frame;
            }
        } finally {
            capture.release();
        }
    }

    /** 08 — Finalisation : son d'origine (si demandé et présent), cadence corrigée, H.264 garanti. */
    private void finishWithFfmpeg(RenderSettings settings, EncodeResult result, Path encoded, Path target,
                                  ProgressListener progress) throws GeneriqueException {
        // Durée inconnue pour ffmpeg : par convention, -1 = progression « indéterminée » (barre animée).
        progress.onProgress(-1, -1, "Finalisation avec ffmpeg…");

        // 08.8 — cadence réellement écrite par OpenCV (29 au lieu de 29,97 sur Mac, voir étape 03).
        double writtenFps = probe(encoded).fps();
        double timeScale = Math.abs(writtenFps - result.info().fps()) > 0.01
                ? writtenFps / result.info().fps()
                : 1.0;

        Path audioSource = null;
        if (settings.keepAudio()) {
            if (ffmpeg.hasAudio(settings.inputVideo())) {
                audioSource = settings.inputVideo();
            } else {
                progress.onWarning("La vidéo d'origine n'a pas de piste audio : la vidéo finale sera muette.");
            }
        }
        // H.264 (avc1) se recopie tel quel ; mp4v (Linux/Windows sans H.264 dans OpenCV) est ré-encodé en H.264.
        String ext = AudioRemuxer.extension(settings.outputVideo());
        boolean reencode = !"avc1".equals(result.fourcc()) && (ext.equals("mp4") || ext.equals("mov"));
        new AudioRemuxer(ffmpeg).remux(encoded, audioSource, target, reencode, timeScale);
    }

    /**
     * Fichier temporaire avec la bonne extension (le conteneur détermine les codecs possibles).
     * Il est placé dans un DOSSIER temporaire et n'existe pas encore : AVFoundation refuse d'écrire
     * dans un fichier existant (même vide), ce que ferait Files.createTempFile.
     */
    private static Path createTempVideo(Path output) throws SortieImpossibleException {
        String ext = output.getFileName().toString().toLowerCase().endsWith(".avi") ? ".avi" : ".mp4";
        try {
            return Files.createTempDirectory("generique-").resolve("video-muette" + ext);
        } catch (IOException e) {
            throw new SortieImpossibleException("Impossible de créer un fichier temporaire.", e);
        }
    }

    /** Prévient si le générique ne tiendra pas en entier dans la vidéo à cette vitesse. */
    static void warnIfTruncated(ScrollCalculator scroll, ProgressListener progress) {
        if (scroll.isTruncated()) {
            progress.onWarning(String.format(
                    "Le générique est trop long pour la vidéo à %.0f px/s : sa fin sera coupée."
                            + " Augmentez la vitesse à au moins %.0f px/s.",
                    scroll.speedPxPerSec(), Math.ceil(scroll.minimumSpeed())));
        }
    }
}
