package j2e_assurance.service.sinistre;

import j2e_assurance.config.ProprietesAssurance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Stockage des pièces justificatives sur le disque, hors de l'application web.
 *
 * Dossier : propriété {@code assurance.pieces.dossier} (variable d'environnement
 * {@code ASSURANCE_DOSSIER_PIECES}, sinon le sous-dossier {@code assurance-pieces} du répertoire temporaire,
 * voir {@code application.properties}). Le nom de stockage est généré (identifiant aléatoire et extension du
 * type contrôlé) ; le nom d'origine n'entre jamais dans un chemin.
 */
@Component
public class StockagePieces {

    private static final Pattern NOM_STOCKAGE = Pattern.compile("[0-9a-f-]{36}\\.(pdf|jpg|png)");

    private final Path dossier;

    /**
     * Stockage dans le dossier configuré par les propriétés de l'application.
     *
     * @param proprietes propriétés {@code assurance.*}
     */
    @Autowired
    public StockagePieces(ProprietesAssurance proprietes) {
        this(Path.of(proprietes.pieces().dossier().trim()));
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
     * @return le dossier racine des pièces (absolu, normalisé)
     */
    public Path getDossier() {
        return dossier;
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
            Logger.getLogger(StockagePieces.class.getName()).warning("Pièce non supprimée : " + nomStockage);
        }
    }
}
