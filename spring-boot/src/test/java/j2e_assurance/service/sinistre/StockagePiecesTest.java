package j2e_assurance.service.sinistre;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Stockage des pièces sur disque, dans un dossier temporaire propre à chaque test.
 */
class StockagePiecesTest {

    private static final Pattern FORME_UUID = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(pdf|jpg|png)");

    @TempDir
    Path dossier;

    @Test
    void leNomGenereALaFormeUuidEtLExtensionDuType() throws IOException {
        StockagePieces stockage = new StockagePieces(dossier);
        String pdf = stockage.enregistrer(new byte[]{'%', 'P', 'D', 'F', '-'}, ControlePieces.PDF);
        String jpg = stockage.enregistrer(new byte[]{1}, ControlePieces.JPEG);
        String png = stockage.enregistrer(new byte[]{1}, ControlePieces.PNG);
        assertTrue(FORME_UUID.matcher(pdf).matches(), pdf);
        assertTrue(FORME_UUID.matcher(jpg).matches(), jpg);
        assertTrue(FORME_UUID.matcher(png).matches(), png);
        assertTrue(pdf.endsWith(".pdf"));
        assertTrue(jpg.endsWith(".jpg"), jpg);
        assertTrue(png.endsWith(".png"), png);
        assertNotEquals(pdf, jpg);
    }

    @Test
    void leFichierEstEcritAvecSonContenu() throws IOException {
        StockagePieces stockage = new StockagePieces(dossier);
        byte[] contenu = {'%', 'P', 'D', 'F', '-', 1, 2, 3};
        String nom = stockage.enregistrer(contenu, ControlePieces.PDF);
        Path chemin = stockage.chemin(nom);
        assertTrue(Files.exists(chemin));
        assertEquals(dossier.toAbsolutePath().normalize(), chemin.getParent());
        assertArrayEquals(contenu, Files.readAllBytes(chemin));
    }

    @Test
    void deuxEnregistrementsDuMemeContenuDonnentDeuxFichiers() throws IOException {
        StockagePieces stockage = new StockagePieces(dossier);
        stockage.enregistrer(new byte[]{1}, ControlePieces.PNG);
        stockage.enregistrer(new byte[]{1}, ControlePieces.PNG);
        try (var fichiers = Files.list(dossier)) {
            assertEquals(2, fichiers.count());
        }
    }

    @Test
    void creeLeDossierAbsent() throws IOException {
        Path sousDossier = dossier.resolve("a").resolve("b");
        String nom = new StockagePieces(sousDossier).enregistrer(new byte[]{1}, ControlePieces.PNG);
        assertTrue(Files.exists(sousDossier.resolve(nom)));
    }

    @Test
    void cheminRefuseLesNomsQuiSortentDuDossier() {
        StockagePieces stockage = new StockagePieces(dossier);
        assertThrows(IllegalArgumentException.class, () -> stockage.chemin("../x.pdf"));
        assertThrows(IllegalArgumentException.class, () -> stockage.chemin("..\\x.pdf"));
        assertThrows(IllegalArgumentException.class, () -> stockage.chemin("/etc/passwd"));
        assertThrows(IllegalArgumentException.class, () -> stockage.chemin("x.pdf"));
        assertThrows(IllegalArgumentException.class, () -> stockage.chemin(""));
        assertThrows(IllegalArgumentException.class, () -> stockage.chemin(null));
    }

    @Test
    void cheminRefuseUneExtensionNonPermise() {
        StockagePieces stockage = new StockagePieces(dossier);
        assertThrows(IllegalArgumentException.class,
                () -> stockage.chemin("12345678-1234-1234-1234-123456789abc.exe"));
    }

    @Test
    void supprimerEffaceLeFichier() throws IOException {
        StockagePieces stockage = new StockagePieces(dossier);
        String nom = stockage.enregistrer(new byte[]{1}, ControlePieces.PNG);
        stockage.supprimer(nom);
        assertFalse(Files.exists(stockage.chemin(nom)));
    }

    @Test
    void supprimerNeLeveAucuneErreurSiLeFichierEstAbsentOuLeNomInvalide() {
        StockagePieces stockage = new StockagePieces(dossier);
        assertDoesNotThrow(() -> stockage.supprimer("12345678-1234-1234-1234-123456789abc.pdf"));
        assertDoesNotThrow(() -> stockage.supprimer("../x.pdf"));
        assertDoesNotThrow(() -> stockage.supprimer(null));
    }
}
