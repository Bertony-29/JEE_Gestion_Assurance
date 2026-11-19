package j2e_assurance.service.sinistre;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Stockage des pièces justificatives sur le disque, hors de l'application web.
 *
 * Dossier : variable d'environnement {@code ASSURANCE_DOSSIER_PIECES}, sinon le sous-dossier
 * {@code assurance-pieces} du répertoire temporaire. Le nom de stockage est généré
 * (identifiant aléatoire et extension du type contrôlé) ; le nom d'origine n'entre jamais dans un chemin.
 */
public class StockagePieces {

    /** Variable d'environnement du dossier des pièces. */
    public static final String VARIABLE_DOSSIER = "ASSURANCE_DOSSIER_PIECES";

    private static final Pattern NOM_STOCKAGE = Pattern.compile("[0-9a-f-]{36}\\.(pdf|jpg|png)");

    private final Path dossier;

    /**
     * Stockage dans le dossier configuré par l'environnement.
     */
    public StockagePieces() {
        this(dossierConfigure());
    }

    /**
     * Stockage dans un dossier donné (utile aux tests).
     *
     * @param dossier dossier racine des pièces
     */
    public StockagePieces(Path dossier) {
        this.dossier = dossier.toAbsolutePath().normalize();
    }

    /**
     * @return le dossier donné par {@code ASSURANCE_DOSSIER_PIECES}, ou le repli temporaire
     */
    public static Path dossierConfigure() {
        String valeur = System.getenv(VARIABLE_DOSSIER);
        if (valeur != null && !valeur.isBlank()) {
            return Paths.get(valeur.trim());
        }
        return Paths.get(System.getProperty("java.io.tmpdir"), "assurance-pieces");
    }

    /**
     * Écrit le contenu sous un nom généré.
     *
     * @param contenu octets contrôlés
     * @param typeMime type permis (donne l'extension)
     * @return le nom de stockage (gardé en base dans {@code chemin_stockage})
     * @throws IOException si l'écriture échoue
     */
    public String enregistrer(byte[] contenu, String typeMime) throws IOException {
        Files.createDirectories(dossier);
        String nom = UUID.randomUUID() + "." + ControlePieces.extensionDeStockage(typeMime);
        Files.write(chemin(nom), contenu);
        return nom;
    }

    /**
     * Résout un nom de stockage en chemin, en refusant tout nom qui n'a pas la forme générée.
     *
     * @param nomStockage nom gardé en base
     * @return le chemin du fichier dans le dossier des pièces
     * @throws IllegalArgumentException si le nom n'a pas la forme attendue
     */
    public Path chemin(String nomStockage) {
        if (nomStockage == null || !NOM_STOCKAGE.matcher(nomStockage).matches()) {
            throw new IllegalArgumentException("Nom de stockage invalide.");
        }
        Path chemin = dossier.resolve(nomStockage).normalize();
        if (!chemin.getParent().equals(dossier)) {
            throw new IllegalArgumentException("Nom de stockage invalide.");
        }
        return chemin;
    }

    /**
     * Supprime un fichier stocké, sans erreur s'il n'existe pas (nettoyage après un échec).
     *
     * @param nomStockage nom gardé en base
     */
    public void supprimer(String nomStockage) {
        try {
            Files.deleteIfExists(chemin(nomStockage));
        } catch (IOException | IllegalArgumentException exception) {
            java.util.logging.Logger.getLogger(StockagePieces.class.getName())
                    .warning("Pièce non supprimée : " + nomStockage);
        }
    }
}
