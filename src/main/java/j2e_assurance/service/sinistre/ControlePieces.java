package j2e_assurance.service.sinistre;

import java.util.List;
import java.util.Locale;

/**
 * Contrôle des pièces justificatives, sans base ni disque : nombre, taille,
 * type permis (extension et premiers octets) et nettoyage du nom d'origine.
 */
public final class ControlePieces {

    /** Nombre maximal de pièces par sinistre. */
    public static final int MAX_PIECES = 5;

    /** Taille maximale d'une pièce : 5 Mo. */
    public static final long TAILLE_MAX = 5L * 1024 * 1024;

    /** Longueur maximale du nom d'origine gardé en base. */
    public static final int LONGUEUR_NOM_MAX = 100;

    /** Types MIME permis. */
    public static final String PDF = "application/pdf";
    public static final String JPEG = "image/jpeg";
    public static final String PNG = "image/png";

    private static final byte[] SIGNATURE_PDF = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] SIGNATURE_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] SIGNATURE_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private ControlePieces() {
    }

    /**
     * Donne le type MIME correspondant à l'extension du nom.
     *
     * @param nom nom du fichier
     * @return le type MIME, ou null si l'extension n'est pas permise
     */
    public static String typeDepuisExtension(String nom) {
        String extension = extension(nom);
        return switch (extension) {
            case "pdf" -> PDF;
            case "jpg", "jpeg" -> JPEG;
            case "png" -> PNG;
            default -> null;
        };
    }

    /**
     * Donne l'extension de stockage d'un type MIME permis.
     *
     * @param typeMime type MIME permis
     * @return l'extension sans point
     */
    public static String extensionDeStockage(String typeMime) {
        return switch (typeMime) {
            case PDF -> "pdf";
            case JPEG -> "jpg";
            case PNG -> "png";
            default -> throw new IllegalArgumentException("Type non permis : " + typeMime);
        };
    }

    /**
     * Vérifie que les premiers octets du contenu correspondent au type annoncé.
     *
     * @param typeMime type déduit de l'extension
     * @param contenu octets du fichier
     * @return true si la signature correspond
     */
    public static boolean octetsConformes(String typeMime, byte[] contenu) {
        if (typeMime == null || contenu == null) {
            return false;
        }
        return switch (typeMime) {
            case PDF -> commencePar(contenu, SIGNATURE_PDF);
            case JPEG -> commencePar(contenu, SIGNATURE_JPEG);
            case PNG -> commencePar(contenu, SIGNATURE_PNG);
            default -> false;
        };
    }

    /**
     * Contrôle une pièce.
     *
     * @param piece pièce reçue
     * @return le message d'erreur, ou null si la pièce est acceptée
     */
    public static String verifier(PieceRecue piece) {
        String nom = nettoyerNom(piece.getNomOrigine());
        byte[] contenu = piece.getContenu();
        if (contenu.length == 0) {
            return "Le fichier « " + nom + " » est vide.";
        }
        if (contenu.length > TAILLE_MAX) {
            return "Le fichier « " + nom + " » dépasse 5 Mo.";
        }
        String type = typeDepuisExtension(piece.getNomOrigine());
        if (type == null) {
            return "Le fichier « " + nom + " » n'est pas permis : seuls les PDF, JPEG et PNG sont acceptés.";
        }
        if (!octetsConformes(type, contenu)) {
            return "Le contenu du fichier « " + nom + " » ne correspond pas à son extension.";
        }
        return null;
    }

    /**
     * Contrôle un lot de pièces à ajouter à un sinistre qui en a déjà un certain nombre.
     *
     * @param pieces pièces reçues
     * @param dejaPresentes nombre de pièces déjà enregistrées
     * @return le premier message d'erreur, ou null si tout le lot est accepté
     */
    public static String verifierLot(List<PieceRecue> pieces, long dejaPresentes) {
        if (dejaPresentes + pieces.size() > MAX_PIECES) {
            return "Un sinistre compte au plus " + MAX_PIECES + " pièces justificatives.";
        }
        for (PieceRecue piece : pieces) {
            String erreur = verifier(piece);
            if (erreur != null) {
                return erreur;
            }
        }
        return null;
    }

    /**
     * Nettoie le nom d'origine : sans chemin, caractères limités aux lettres, chiffres,
     * point, tiret, souligné et espace, longueur bornée.
     *
     * @param nomOrigine nom envoyé par le navigateur
     * @return un nom sûr, jamais vide
     */
    public static String nettoyerNom(String nomOrigine) {
        String nom = nomOrigine == null ? "" : nomOrigine;
        int separateur = Math.max(nom.lastIndexOf('/'), nom.lastIndexOf('\\'));
        nom = nom.substring(separateur + 1);
        nom = nom.replaceAll("[^\\p{L}\\p{N}._ -]", "_").replaceAll("\\.{2,}", ".").trim();
        while (nom.startsWith(".")) {
            nom = nom.substring(1);
        }
        if (nom.length() > LONGUEUR_NOM_MAX) {
            nom = nom.substring(nom.length() - LONGUEUR_NOM_MAX);
        }
        return nom.isBlank() ? "piece" : nom;
    }

    private static String extension(String nom) {
        if (nom == null) {
            return "";
        }
        int point = nom.lastIndexOf('.');
        return point < 0 ? "" : nom.substring(point + 1).trim().toLowerCase(Locale.ROOT);
    }

    private static boolean commencePar(byte[] contenu, byte[] signature) {
        if (contenu.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (contenu[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }
}
