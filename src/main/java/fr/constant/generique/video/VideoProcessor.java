package fr.constant.generique.video;

import fr.constant.generique.error.GeneriqueException;
import fr.constant.generique.model.RenderSettings;
import fr.constant.generique.model.VideoInfo;

import java.nio.file.Path;

/**
 * Chef d'orchestre du traitement : lit la vidéo image par image, incruste le générique, écrit la sortie,
 * puis délègue le remux audio à ffmpeg. Voir docs/architecture.md pour le schéma complet.
 */
public class VideoProcessor {

    /** Codecs essayés dans l'ordre pour VideoWriter (étape 03). */
    static final String[] FOURCC_CANDIDATES = {"avc1", "mp4v", "MJPG"};

    /** Étape 01 — ouvre la vidéo et lit ses propriétés. */
    public static VideoInfo probe(Path video) throws GeneriqueException {
        // TODO étape 01.1 — fichier absent → FichierIntrouvableException
        // TODO étape 01.2 — new VideoCapture(path) ; !isOpened() → VideoIllisibleException
        // TODO étape 01.3 — capture.get(Videoio.CAP_PROP_...) pour largeur, hauteur, fps, nb frames
        // TODO étape 01.5 — capture.release() dans un finally
        throw new UnsupportedOperationException("TODO étape 01 — voir docs/01-lire-video.md");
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
