package j2e_assurance.servlet.sinistre;

import j2e_assurance.model.sinistre.PieceJustificative;
import j2e_assurance.service.sinistre.ControlePieces;
import j2e_assurance.service.sinistre.PieceRecue;
import j2e_assurance.service.sinistre.StockagePieces;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Aide HTTP commune aux servlets de sinistres : lecture des pièces envoyées
 * (champ de fichier {@code pieces}) et téléchargement d'une pièce stockée.
 */
final class PiecesHttp {

    /** Nom du champ de fichier des formulaires. */
    static final String CHAMP = "pieces";

    /** Taille acceptée par le conteneur pour un fichier : au-delà de 5 Mo, le refus vient du contrôle. */
    static final long TAILLE_FICHIER_CONTENEUR = 6L * 1024 * 1024;

    /** Taille maximale de la requête multipart. */
    static final long TAILLE_REQUETE_CONTENEUR = 32L * 1024 * 1024;

    private PiecesHttp() {
    }

    /**
     * Dit si la requête est un envoi {@code multipart/form-data}, seul format que
     * {@link #lire(HttpServletRequest)} sait lire (un autre format ferait échouer {@code getParts()}).
     *
     * @param req requête reçue
     * @return {@code true} si le type de contenu est {@code multipart/form-data}
     */
    static boolean estMultipart(HttpServletRequest req) {
        String type = req.getContentType();
        return type != null && type.toLowerCase(Locale.ROOT).startsWith("multipart/form-data");
    }

    /**
     * Lit les fichiers non vides du champ {@code pieces}.
     *
     * @param req requête multipart
     * @return les pièces reçues (nom d'origine et octets)
     * @throws IOException lecture impossible
     * @throws ServletException requête non multipart
     * @throws IllegalStateException si le conteneur refuse la taille de l'envoi
     */
    static List<PieceRecue> lire(HttpServletRequest req) throws IOException, ServletException {
        List<PieceRecue> pieces = new ArrayList<>();
        for (Part part : req.getParts()) {
            String nom = part.getSubmittedFileName();
            if (!CHAMP.equals(part.getName()) || nom == null || nom.isBlank()) {
                continue;
            }
            try (InputStream entree = part.getInputStream()) {
                pieces.add(new PieceRecue(nom, entree.readNBytes((int) ControlePieces.TAILLE_MAX + 1)));
            }
        }
        return pieces;
    }

    /**
     * Envoie une pièce en téléchargement (type stocké, nom d'origine nettoyé).
     *
     * @param resp réponse
     * @param piece pièce dont la propriété a été contrôlée
     * @param stockage stockage des pièces
     * @throws IOException écriture impossible
     */
    static void envoyer(HttpServletResponse resp, PieceJustificative piece, StockagePieces stockage)
            throws IOException {
        Path chemin;
        try {
            chemin = stockage.chemin(piece.getCheminStockage());
        } catch (IllegalArgumentException exception) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!Files.isRegularFile(chemin)) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String nom = ControlePieces.nettoyerNom(piece.getNomFichier());
        String nomAscii = nom.replaceAll("[^A-Za-z0-9._ -]", "_");
        String nomEncode = URLEncoder.encode(nom, StandardCharsets.UTF_8).replace("+", "%20");
        resp.setContentType(piece.getTypeMime());
        resp.setContentLengthLong(Files.size(chemin));
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Content-Disposition",
                "attachment; filename=\"" + nomAscii + "\"; filename*=UTF-8''" + nomEncode);
        Files.copy(chemin, resp.getOutputStream());
    }

    /**
     * Lit l'identifiant numérique d'un segment d'adresse.
     *
     * @param segment texte du segment
     * @return l'identifiant, ou null s'il n'est pas un entier strictement positif
     */
    static Long identifiant(String segment) {
        if (segment == null || !segment.matches("[0-9]{1,18}")) {
            return null;
        }
        long valeur = Long.parseLong(segment);
        return valeur > 0 ? valeur : null;
    }
}
