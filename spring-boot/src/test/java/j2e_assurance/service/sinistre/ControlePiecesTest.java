package j2e_assurance.service.sinistre;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Contrôle des pièces justificatives, sans base ni disque : octets construits dans le test.
 */
class ControlePiecesTest {

    private static final byte[] DEBUT_PDF = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] DEBUT_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16};
    private static final byte[] DEBUT_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

    private static byte[] avecTaille(byte[] debut, int taille) {
        byte[] contenu = new byte[taille];
        System.arraycopy(debut, 0, contenu, 0, Math.min(debut.length, taille));
        return contenu;
    }

    private static PieceRecue pdf(String nom) {
        return new PieceRecue(nom, DEBUT_PDF);
    }

    private static List<PieceRecue> lotDePdf(int nombre) {
        List<PieceRecue> lot = new ArrayList<>();
        for (int i = 0; i < nombre; i++) {
            lot.add(pdf("piece" + i + ".pdf"));
        }
        return lot;
    }

    @Test
    void accepteUnVraiPdf() {
        assertNull(ControlePieces.verifier(pdf("constat.pdf")));
    }

    @Test
    void accepteUnVraiJpegSousLesDeuxExtensions() {
        assertNull(ControlePieces.verifier(new PieceRecue("photo.jpg", DEBUT_JPEG)));
        assertNull(ControlePieces.verifier(new PieceRecue("photo.JPEG", DEBUT_JPEG)));
    }

    @Test
    void accepteUnVraiPng() {
        assertNull(ControlePieces.verifier(new PieceRecue("capture.png", DEBUT_PNG)));
    }

    @Test
    void refuseUnExecutable() {
        String erreur = ControlePieces.verifier(new PieceRecue("virus.exe", new byte[]{'M', 'Z', 1, 2, 3}));
        assertNotNull(erreur);
        assertTrue(erreur.contains("n'est pas permis"), erreur);
    }

    @Test
    void refuseUnFauxPdfQuiCommenceParMZ() {
        String erreur = ControlePieces.verifier(new PieceRecue("facture.pdf", new byte[]{'M', 'Z', (byte) 0x90, 0}));
        assertNotNull(erreur);
        assertTrue(erreur.contains("ne correspond pas"), erreur);
    }

    @Test
    void refuseUnFauxPngEtUnFauxJpeg() {
        assertNotNull(ControlePieces.verifier(new PieceRecue("a.png", DEBUT_JPEG)));
        assertNotNull(ControlePieces.verifier(new PieceRecue("a.jpg", DEBUT_PNG)));
    }

    @Test
    void refuseUnFichierSansExtension() {
        assertNotNull(ControlePieces.verifier(new PieceRecue("facture", DEBUT_PDF)));
    }

    @Test
    void refuseUnFichierVide() {
        String erreur = ControlePieces.verifier(new PieceRecue("vide.pdf", new byte[0]));
        assertNotNull(erreur);
        assertTrue(erreur.contains("vide"), erreur);
    }

    @Test
    void refuseUnContenuNul() {
        assertNotNull(ControlePieces.verifier(new PieceRecue("nul.pdf", null)));
    }

    @Test
    void refuseUnFichierDePlusDeCinqMo() {
        byte[] tropGros = avecTaille(DEBUT_PDF, (int) ControlePieces.TAILLE_MAX + 1);
        String erreur = ControlePieces.verifier(new PieceRecue("gros.pdf", tropGros));
        assertNotNull(erreur);
        assertTrue(erreur.contains("5 Mo"), erreur);
    }

    @Test
    void accepteUnFichierDeExactementCinqMo() {
        byte[] limite = avecTaille(DEBUT_PDF, (int) ControlePieces.TAILLE_MAX);
        assertNull(ControlePieces.verifier(new PieceRecue("limite.pdf", limite)));
    }

    @Test
    void accepteUnLotDeCinqPieces() {
        assertNull(ControlePieces.verifierLot(lotDePdf(5), 0));
    }

    @Test
    void refuseUnLotDeSixPieces() {
        String erreur = ControlePieces.verifierLot(lotDePdf(6), 0);
        assertNotNull(erreur);
        assertTrue(erreur.contains("5 pièces"), erreur);
    }

    @Test
    void refuseUnLotQuiDepasseAvecLesPiecesDejaPresentes() {
        assertNull(ControlePieces.verifierLot(lotDePdf(2), 3));
        assertNotNull(ControlePieces.verifierLot(lotDePdf(3), 3));
        assertNotNull(ControlePieces.verifierLot(lotDePdf(1), 5));
    }

    @Test
    void unLotRemonteLErreurDeLaPieceInvalide() {
        List<PieceRecue> lot = lotDePdf(2);
        lot.add(new PieceRecue("virus.exe", new byte[]{'M', 'Z'}));
        String erreur = ControlePieces.verifierLot(lot, 0);
        assertNotNull(erreur);
        assertTrue(erreur.contains("virus.exe"), erreur);
    }

    @Test
    void typeEtExtensionDeStockageSontCoherents() {
        assertEquals(ControlePieces.PDF, ControlePieces.typeDepuisExtension("a.PDF"));
        assertEquals(ControlePieces.JPEG, ControlePieces.typeDepuisExtension("a.jpeg"));
        assertEquals(ControlePieces.PNG, ControlePieces.typeDepuisExtension("a.png"));
        assertNull(ControlePieces.typeDepuisExtension("a.exe"));
        assertNull(ControlePieces.typeDepuisExtension(null));
        assertEquals("pdf", ControlePieces.extensionDeStockage(ControlePieces.PDF));
        assertEquals("jpg", ControlePieces.extensionDeStockage(ControlePieces.JPEG));
        assertEquals("png", ControlePieces.extensionDeStockage(ControlePieces.PNG));
        assertThrows(IllegalArgumentException.class, () -> ControlePieces.extensionDeStockage("text/html"));
    }

    @Test
    void nettoyerNomSupprimeLeCheminRemontant() {
        assertEquals("x.pdf", ControlePieces.nettoyerNom("..\\..\\x.pdf"));
        assertEquals("x.pdf", ControlePieces.nettoyerNom("../../x.pdf"));
    }

    @Test
    void nettoyerNomSupprimeLeCheminAbsolu() {
        assertEquals("passwd", ControlePieces.nettoyerNom("/etc/passwd"));
        assertEquals("secret.pdf", ControlePieces.nettoyerNom("C:\\Windows\\secret.pdf"));
    }

    @Test
    void nettoyerNomRemplaceLesCaracteresSpeciaux() {
        String nom = ControlePieces.nettoyerNom("re<ç>|?*\"; 2026.pdf");
        assertFalse(nom.matches(".*[<>|?*\";].*"), nom);
        assertTrue(nom.endsWith(" 2026.pdf"), nom);
        assertTrue(nom.startsWith("re_ç"), nom);
    }

    @Test
    void nettoyerNomNeGardeAucunPointInitial() {
        assertEquals("htaccess", ControlePieces.nettoyerNom(".htaccess"));
        assertFalse(ControlePieces.nettoyerNom("....pdf").startsWith("."));
    }

    @Test
    void nettoyerNomDonneUnNomParDefautQuandIlEstVide() {
        assertEquals("piece", ControlePieces.nettoyerNom(""));
        assertEquals("piece", ControlePieces.nettoyerNom(null));
        assertEquals("piece", ControlePieces.nettoyerNom("   "));
        assertEquals("piece", ControlePieces.nettoyerNom("dossier/"));
    }

    @Test
    void nettoyerNomBorneLaLongueurEnGardantLExtension() {
        String nom = ControlePieces.nettoyerNom("a".repeat(300) + ".pdf");
        assertEquals(ControlePieces.LONGUEUR_NOM_MAX, nom.length());
        assertTrue(nom.endsWith(".pdf"), nom);
    }
}
