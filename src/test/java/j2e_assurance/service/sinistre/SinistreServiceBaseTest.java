package j2e_assurance.service.sinistre;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.sinistre.CommentaireSinistre;
import j2e_assurance.model.sinistre.PieceJustificative;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.dto.sinistre.FormulaireSinistre;
import j2e_assurance.persistence.BaseDeTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Règles métier du service des sinistres sur la base de test (données de démonstration jouées).
 * Les sinistres créés par les tests sont supprimés en fin de classe ; les pièces vont dans un
 * dossier temporaire. Ignoré sans base de test (voir {@link BaseDeTest}).
 */
class SinistreServiceBaseTest extends BaseDeTest {

    private static final byte[] DEBUT_PDF = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
    private static final String DESCRIPTION = "Description suffisamment longue du sinistre";
    private static final List<Long> SINISTRES_CREES = new ArrayList<>();

    private static Long clientId;
    private static Long autreClientId;
    private static Long agentId;
    private static Contrat contratActif;
    private static Contrat contratNonActif;
    private static Long clientDuContratNonActifId;

    @TempDir
    Path dossierPieces;

    private SinistreService service;

    @BeforeAll
    static void chargerLesDonneesDeDemonstration() {
        try (EntityManager em = nouvelEntityManager()) {
            LocalDate aujourdhui = LocalDate.now();
            contratActif = em.createQuery("SELECT c FROM Contrat c JOIN FETCH c.client WHERE c.statut = :statut "
                            + "AND c.dateDebut <= :jour AND c.dateFin >= :jour ORDER BY c.id", Contrat.class)
                    .setParameter("statut", StatutContrat.ACTIF)
                    .setParameter("jour", aujourdhui)
                    .setMaxResults(1).getResultList().stream().findFirst().orElseThrow();
            clientId = contratActif.getClient().getId();

            autreClientId = em.createQuery("SELECT u.id FROM Utilisateur u WHERE u.role.libelle = 'CLIENT' "
                            + "AND u.id <> :id ORDER BY u.id", Long.class)
                    .setParameter("id", clientId)
                    .setMaxResults(1).getSingleResult();

            contratNonActif = em.createQuery("SELECT c FROM Contrat c JOIN FETCH c.client "
                            + "WHERE c.statut <> :statut ORDER BY c.id", Contrat.class)
                    .setParameter("statut", StatutContrat.ACTIF)
                    .setMaxResults(1).getResultList().stream().findFirst().orElseThrow();
            clientDuContratNonActifId = contratNonActif.getClient().getId();

            agentId = em.createQuery("SELECT u.id FROM Utilisateur u WHERE u.email = :email", Long.class)
                    .setParameter("email", "agent@assurance-local.test")
                    .getSingleResult();
        }
    }

    @AfterAll
    static void supprimerLesSinistresDeTest() {
        if (SINISTRES_CREES.isEmpty()) {
            return;
        }
        try (EntityManager em = nouvelEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            em.createQuery("DELETE FROM Sinistre s WHERE s.id IN :ids")
                    .setParameter("ids", SINISTRES_CREES)
                    .executeUpdate();
            tx.commit();
        }
    }

    @BeforeEach
    void creerLeService() {
        service = new SinistreService(new StockagePieces(dossierPieces));
    }

    // ------------------------------------------------------------------ aides

    private static FormulaireSinistre formulaire(Long contratId, LocalDate date) {
        return new FormulaireSinistre(String.valueOf(contratId), date.toString(), "VOL", DESCRIPTION, "800,00");
    }

    private static PieceRecue pdf(String nom) {
        return new PieceRecue(nom, DEBUT_PDF);
    }

    private static List<PieceRecue> pdfs(int nombre) {
        List<PieceRecue> lot = new ArrayList<>();
        for (int i = 0; i < nombre; i++) {
            lot.add(pdf("piece" + i + ".pdf"));
        }
        return lot;
    }

    /** Déclare un sinistre valide pour le client propriétaire du contrat actif et le note pour le nettoyage. */
    private Sinistre declarerValide(int nombreDePieces) {
        Sinistre sinistre = service.declarer(clientId, formulaire(contratActif.getId(), LocalDate.now()),
                pdfs(nombreDePieces));
        SINISTRES_CREES.add(sinistre.getId());
        return sinistre;
    }

    private Sinistre declarerEtAnalyser() {
        Sinistre sinistre = declarerValide(1);
        service.changerStatut(agentId, sinistre.getId(), StatutSinistre.EN_ANALYSE, null);
        return sinistre;
    }

    private Sinistre declarerAnalyserEtAccepter() {
        Sinistre sinistre = declarerEtAnalyser();
        service.changerStatut(agentId, sinistre.getId(), StatutSinistre.ACCEPTE, null);
        return sinistre;
    }

    /** Nombre de lignes : sinistres, pièces, commentaires. */
    private static long[] compter() {
        try (EntityManager em = nouvelEntityManager()) {
            return new long[]{
                    em.createQuery("SELECT COUNT(s) FROM Sinistre s", Long.class).getSingleResult(),
                    em.createQuery("SELECT COUNT(p) FROM PieceJustificative p", Long.class).getSingleResult(),
                    em.createQuery("SELECT COUNT(c) FROM CommentaireSinistre c", Long.class).getSingleResult()};
        }
    }

    private long fichiersPresents() throws IOException {
        try (var fichiers = Files.list(dossierPieces)) {
            return fichiers.count();
        }
    }

    /** Vérifie qu'une action refusée ne laisse ni ligne ni fichier. */
    private void assertRefusSansTrace(String champ, Runnable action) throws IOException {
        long[] avant = compter();
        long fichiersAvant = fichiersPresents();
        RefusSinistreException refus = assertThrows(RefusSinistreException.class, action::run);
        assertEquals(champ, refus.getChamp(), refus.getMessage());
        assertFalse(refus.estIntrouvable());
        assertArrayEquals(avant, compter(), "lignes créées malgré le refus");
        assertEquals(fichiersAvant, fichiersPresents(), "fichiers créés malgré le refus");
    }

    private int nombreDeCommentaires(Long sinistreId) {
        return service.commentaires(sinistreId).size();
    }

    // ------------------------------------------------------------------ déclaration

    @Test
    void declarationValideAvecUnPdf() throws IOException {
        long[] avant = compter();
        Sinistre sinistre = declarerValide(1);

        assertEquals(StatutSinistre.DECLARE, sinistre.getStatut());
        assertTrue(sinistre.getNumero().matches("SIN-\\d{4}-[0-9A-F]{8}"), sinistre.getNumero());
        assertNull(sinistre.getMontantIndemnisation());

        long[] apres = compter();
        assertEquals(avant[0] + 1, apres[0], "un sinistre");
        assertEquals(avant[1] + 1, apres[1], "une pièce");
        assertEquals(avant[2] + 1, apres[2], "un commentaire de trace");

        List<PieceJustificative> pieces = service.pieces(sinistre.getId());
        assertEquals(1, pieces.size());
        assertEquals("piece0.pdf", pieces.get(0).getNomFichier());
        assertEquals(ControlePieces.PDF, pieces.get(0).getTypeMime());
        assertTrue(Files.exists(service.getStockage().chemin(pieces.get(0).getCheminStockage())));
        assertEquals(1, fichiersPresents());

        List<CommentaireSinistre> commentaires = service.commentaires(sinistre.getId());
        assertEquals(1, commentaires.size());
        assertEquals(clientId, commentaires.get(0).getAuteur().getId());
        assertEquals("Sinistre déclaré.", commentaires.get(0).getContenu());
    }

    @Test
    void deuxDeclarationsDonnentDeuxNumerosDistincts() {
        Sinistre premier = declarerValide(1);
        Sinistre second = declarerValide(1);
        assertNotEquals(premier.getNumero(), second.getNumero());
    }

    @Test
    void laDeclarationPersisteLesChampsDuFormulaire() {
        Sinistre sinistre = declarerValide(1);
        Sinistre relu = service.trouverPourClient(clientId, sinistre.getId());
        assertEquals("VOL", relu.getTypeSinistre());
        assertEquals(DESCRIPTION, relu.getDescription());
        assertEquals(0, new BigDecimal("800.00").compareTo(relu.getMontantEstime()));
        assertEquals(LocalDate.now(), relu.getDateSinistre());
        assertEquals(contratActif.getId(), relu.getContrat().getId());
    }

    @Test
    void leContratDUnAutreClientEstRefuse() throws IOException {
        assertRefusSansTrace("contratId", () -> service.declarer(autreClientId,
                formulaire(contratActif.getId(), LocalDate.now()), pdfs(1)));
    }

    @Test
    void unContratInexistantEstRefuse() throws IOException {
        assertRefusSansTrace("contratId", () -> service.declarer(clientId,
                formulaire(Long.MAX_VALUE, LocalDate.now()), pdfs(1)));
    }

    @Test
    void unContratNonActifEstRefuse() throws IOException {
        assertNotEquals(StatutContrat.ACTIF, contratNonActif.getStatut());
        assertRefusSansTrace("contratId", () -> service.declarer(clientDuContratNonActifId,
                formulaire(contratNonActif.getId(), LocalDate.now()), pdfs(1)));
    }

    @Test
    void uneDateAvantLeDebutDuContratEstRefusee() throws IOException {
        assertRefusSansTrace("dateSinistre", () -> service.declarer(clientId,
                formulaire(contratActif.getId(), contratActif.getDateDebut().minusDays(1)), pdfs(1)));
    }

    @Test
    void uneDateFutureEstRefusee() throws IOException {
        assertRefusSansTrace("dateSinistre", () -> service.declarer(clientId,
                formulaire(contratActif.getId(), LocalDate.now().plusDays(1)), pdfs(1)));
    }

    @Test
    void unLotDeSixPiecesEstRefuseALaDeclaration() throws IOException {
        assertRefusSansTrace("pieces", () -> service.declarer(clientId,
                formulaire(contratActif.getId(), LocalDate.now()), pdfs(6)));
    }

    @Test
    void unePieceInvalideDansLeLotAnnuleToutLaDeclaration() throws IOException {
        List<PieceRecue> lot = pdfs(2);
        lot.add(new PieceRecue("virus.exe", new byte[]{'M', 'Z'}));
        assertRefusSansTrace("pieces", () -> service.declarer(clientId,
                formulaire(contratActif.getId(), LocalDate.now()), lot));
    }

    // ------------------------------------------------------------------ propriété

    @Test
    void unAutreClientNeTrouvePasLeSinistre() {
        Sinistre sinistre = declarerValide(1);
        RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                () -> service.trouverPourClient(autreClientId, sinistre.getId()));
        assertTrue(refus.estIntrouvable());
        assertEquals(sinistre.getId(), service.trouverPourClient(clientId, sinistre.getId()).getId());
        assertEquals(sinistre.getId(), service.trouver(sinistre.getId()).getId(), "vue agent");
    }

    @Test
    void unAutreClientNeTrouvePasLaPiece() {
        Sinistre sinistre = declarerValide(1);
        Long pieceId = service.pieces(sinistre.getId()).get(0).getId();
        RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                () -> service.trouverPiece(autreClientId, pieceId));
        assertTrue(refus.estIntrouvable());
        assertEquals(pieceId, service.trouverPiece(clientId, pieceId).getId());
        assertEquals(pieceId, service.trouverPiece(null, pieceId).getId(), "vue agent");
    }

    @Test
    void unAutreClientNePeutPasAjouterDePieceNiLesVoirDansSaListe() throws IOException {
        Sinistre sinistre = declarerValide(1);
        long[] avant = compter();
        RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                () -> service.ajouterPieces(autreClientId, sinistre.getId(), pdfs(1)));
        assertTrue(refus.estIntrouvable());
        assertArrayEquals(avant, compter());
        assertEquals(1, fichiersPresents());
        assertTrue(service.listerPourClient(autreClientId, null).stream()
                .noneMatch(s -> s.getId().equals(sinistre.getId())));
        assertTrue(service.listerPourClient(clientId, null).stream()
                .anyMatch(s -> s.getId().equals(sinistre.getId())));
    }

    @Test
    void lIdentifiantAbsentOuInconnuDonneIntrouvable() {
        assertTrue(assertThrows(RefusSinistreException.class, () -> service.trouver(null)).estIntrouvable());
        assertTrue(assertThrows(RefusSinistreException.class,
                () -> service.trouver(Long.MAX_VALUE)).estIntrouvable());
        assertTrue(assertThrows(RefusSinistreException.class,
                () -> service.trouverPiece(null, null)).estIntrouvable());
        assertTrue(assertThrows(RefusSinistreException.class,
                () -> service.trouverPiece(clientId, Long.MAX_VALUE)).estIntrouvable());
    }

    // ------------------------------------------------------------------ cycle de vie

    @Test
    void leCycleCompletJusquALIndemnisationLaisseUneTraceParChangement() {
        Sinistre sinistre = declarerValide(1);
        Long id = sinistre.getId();
        assertEquals(1, nombreDeCommentaires(id));

        service.changerStatut(agentId, id, StatutSinistre.EN_ANALYSE, null);
        assertEquals(StatutSinistre.EN_ANALYSE, service.trouver(id).getStatut());
        assertEquals(2, nombreDeCommentaires(id));

        service.changerStatut(agentId, id, StatutSinistre.ACCEPTE, null);
        assertEquals(StatutSinistre.ACCEPTE, service.trouver(id).getStatut());
        assertEquals(3, nombreDeCommentaires(id));

        service.indemniser(agentId, id, new BigDecimal("1500"));
        Sinistre fini = service.trouver(id);
        assertEquals(StatutSinistre.INDEMNISE, fini.getStatut());
        assertEquals(0, new BigDecimal("1500").compareTo(fini.getMontantIndemnisation()));
        List<CommentaireSinistre> commentaires = service.commentaires(id);
        assertEquals(4, commentaires.size());
        CommentaireSinistre derniere = commentaires.get(3);
        assertEquals(agentId, derniere.getAuteur().getId());
        assertEquals("Statut : Accepté → Indemnisé. Montant d'indemnisation : 1500,00 €.", derniere.getContenu());
    }

    @Test
    void unePremiereTransitionInterditeEstRefuseeSansTrace() {
        Sinistre sinistre = declarerValide(1);
        Long id = sinistre.getId();
        RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                () -> service.changerStatut(agentId, id, StatutSinistre.ACCEPTE, null));
        assertEquals("statut", refus.getChamp());
        assertEquals(StatutSinistre.DECLARE, service.trouver(id).getStatut());
        assertEquals(1, nombreDeCommentaires(id));
    }

    @Test
    void passerParChangerStatutVersIndemniseEstRefuse() {
        Sinistre sinistre = declarerAnalyserEtAccepter();
        RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                () -> service.changerStatut(agentId, sinistre.getId(), StatutSinistre.INDEMNISE, null));
        assertEquals("statut", refus.getChamp());
        assertEquals(StatutSinistre.ACCEPTE, service.trouver(sinistre.getId()).getStatut());
    }

    @Test
    void unRefusSansMotifEstRefuse() {
        Sinistre sinistre = declarerEtAnalyser();
        Long id = sinistre.getId();
        int commentairesAvant = nombreDeCommentaires(id);
        for (String motif : new String[]{null, "", "   "}) {
            RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                    () -> service.changerStatut(agentId, id, StatutSinistre.REFUSE, motif));
            assertEquals("motif", refus.getChamp());
        }
        assertEquals(StatutSinistre.EN_ANALYSE, service.trouver(id).getStatut());
        assertEquals(commentairesAvant, nombreDeCommentaires(id));
    }

    @Test
    void unRefusAvecMotifGardeLeMotifDansLeCommentaire() {
        Sinistre sinistre = declarerEtAnalyser();
        Long id = sinistre.getId();
        service.changerStatut(agentId, id, StatutSinistre.REFUSE, "  Hors garantie du contrat  ");
        assertEquals(StatutSinistre.REFUSE, service.trouver(id).getStatut());
        List<CommentaireSinistre> commentaires = service.commentaires(id);
        String derniere = commentaires.get(commentaires.size() - 1).getContenu();
        assertTrue(derniere.contains("Hors garantie du contrat"), derniere);
        assertTrue(derniere.startsWith("Statut : En analyse → Refusé."), derniere);
    }

    @Test
    void unSinistreRefuseNeBougePlus() {
        Sinistre sinistre = declarerEtAnalyser();
        Long id = sinistre.getId();
        service.changerStatut(agentId, id, StatutSinistre.REFUSE, "Motif");
        assertThrows(RefusSinistreException.class,
                () -> service.changerStatut(agentId, id, StatutSinistre.ACCEPTE, null));
        assertThrows(RefusSinistreException.class,
                () -> service.indemniser(agentId, id, new BigDecimal("10")));
        assertEquals(StatutSinistre.REFUSE, service.trouver(id).getStatut());
    }

    @Test
    void indemniserUnSinistreNonAccepteEstRefuse() {
        Sinistre declare = declarerValide(1);
        Sinistre enAnalyse = declarerEtAnalyser();
        for (Sinistre sinistre : List.of(declare, enAnalyse)) {
            StatutSinistre statut = service.trouver(sinistre.getId()).getStatut();
            int commentairesAvant = nombreDeCommentaires(sinistre.getId());
            RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                    () -> service.indemniser(agentId, sinistre.getId(), new BigDecimal("500")),
                    "statut " + statut);
            // message en haut de la fiche : le formulaire d'indemnisation n'y est pas affiché
            assertEquals("general", refus.getChamp());
            assertEquals("Seul un sinistre accepté peut être indemnisé (statut actuel : "
                    + statut.getLibelle() + ").", refus.getMessage());
            Sinistre relu = service.trouver(sinistre.getId());
            assertEquals(statut, relu.getStatut());
            assertNull(relu.getMontantIndemnisation());
            assertEquals(commentairesAvant, nombreDeCommentaires(sinistre.getId()));
        }
    }

    @Test
    void indemniserRefuseUnMontantAuDelaDeLaColonne() {
        Sinistre sinistre = declarerAnalyserEtAccepter();
        for (String montant : new String[]{"100000000000", "1E+20", "10000000000"}) {
            RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                    () -> service.indemniser(agentId, sinistre.getId(), new BigDecimal(montant)), montant);
            assertEquals("montant", refus.getChamp());
        }
        assertEquals(StatutSinistre.ACCEPTE, service.trouver(sinistre.getId()).getStatut());
        service.indemniser(agentId, sinistre.getId(), FormulaireSinistre.MONTANT_MAX);
        assertEquals(0, FormulaireSinistre.MONTANT_MAX.compareTo(
                service.trouver(sinistre.getId()).getMontantIndemnisation()));
    }

    @Test
    void indemniserRefuseUnMontantNulOuNegatif() {
        Sinistre sinistre = declarerAnalyserEtAccepter();
        for (BigDecimal montant : new BigDecimal[]{null, BigDecimal.ZERO, new BigDecimal("-1")}) {
            RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                    () -> service.indemniser(agentId, sinistre.getId(), montant));
            assertEquals("montant", refus.getChamp());
        }
        assertEquals(StatutSinistre.ACCEPTE, service.trouver(sinistre.getId()).getStatut());
    }

    @Test
    void ecrireSurUnSinistreInconnuDonneIntrouvable() {
        assertTrue(assertThrows(RefusSinistreException.class, () -> service.changerStatut(agentId,
                Long.MAX_VALUE, StatutSinistre.EN_ANALYSE, null)).estIntrouvable());
        assertTrue(assertThrows(RefusSinistreException.class,
                () -> service.indemniser(agentId, Long.MAX_VALUE, BigDecimal.TEN)).estIntrouvable());
        assertTrue(assertThrows(RefusSinistreException.class,
                () -> service.commenter(agentId, Long.MAX_VALUE, "texte")).estIntrouvable());
    }

    @Test
    void unAgentPeutCommenterUnSinistre() {
        Sinistre sinistre = declarerValide(1);
        service.commenter(agentId, sinistre.getId(), "  Pièces reçues  ");
        List<CommentaireSinistre> commentaires = service.commentaires(sinistre.getId());
        assertEquals(2, commentaires.size());
        assertEquals("Pièces reçues", commentaires.get(1).getContenu());
        assertEquals(agentId, commentaires.get(1).getAuteur().getId());
    }

    // ------------------------------------------------------------------ pièces ajoutées

    @Test
    void ajouterUnePieceSurUnSinistreDeclareEstAccepte() throws IOException {
        Sinistre sinistre = declarerValide(1);
        service.ajouterPieces(clientId, sinistre.getId(), pdfs(2));
        assertEquals(3, service.pieces(sinistre.getId()).size());
        assertEquals(3, fichiersPresents());
    }

    @Test
    void ajouterUnePieceSansFichierEstRefuse() {
        Sinistre sinistre = declarerValide(1);
        RefusSinistreException refus = assertThrows(RefusSinistreException.class,
                () -> service.ajouterPieces(clientId, sinistre.getId(), List.of()));
        assertEquals("pieces", refus.getChamp());
    }

    @Test
    void ajouterUnePieceSurUnSinistreRefuseEstRefuse() throws IOException {
        Sinistre sinistre = declarerEtAnalyser();
        service.changerStatut(agentId, sinistre.getId(), StatutSinistre.REFUSE, "Hors garantie");
        assertRefusSansTrace("pieces", () -> service.ajouterPieces(clientId, sinistre.getId(), pdfs(1)));
        assertEquals(1, service.pieces(sinistre.getId()).size());
    }

    @Test
    void ajouterUnePieceSurUnSinistreAccepteEstRefuse() throws IOException {
        Sinistre sinistre = declarerAnalyserEtAccepter();
        assertRefusSansTrace("pieces", () -> service.ajouterPieces(clientId, sinistre.getId(), pdfs(1)));
    }

    @Test
    void laSixiemePieceEstRefusee() throws IOException {
        Sinistre sinistre = declarerValide(5);
        assertEquals(5, service.pieces(sinistre.getId()).size());
        assertRefusSansTrace("pieces", () -> service.ajouterPieces(clientId, sinistre.getId(), pdfs(1)));
        assertEquals(5, service.pieces(sinistre.getId()).size());
        assertEquals(5, fichiersPresents());
    }

    @Test
    void unLotQuiDepasseAvecLesPiecesDejaPresentesEstRefuseEnEntier() throws IOException {
        Sinistre sinistre = declarerValide(3);
        assertRefusSansTrace("pieces", () -> service.ajouterPieces(clientId, sinistre.getId(), pdfs(3)));
        service.ajouterPieces(clientId, sinistre.getId(), pdfs(2));
        assertEquals(5, service.pieces(sinistre.getId()).size());
    }

    @Test
    void lesTransitionsManuellesExcluentLIndemnisation() {
        assertEquals(List.of(StatutSinistre.EN_ANALYSE),
                SinistreService.transitionsManuelles(StatutSinistre.DECLARE));
        assertEquals(List.of(StatutSinistre.ACCEPTE, StatutSinistre.REFUSE),
                SinistreService.transitionsManuelles(StatutSinistre.EN_ANALYSE));
        assertTrue(SinistreService.transitionsManuelles(StatutSinistre.ACCEPTE).isEmpty());
        assertTrue(SinistreService.transitionsManuelles(StatutSinistre.REFUSE).isEmpty());
        assertTrue(SinistreService.transitionsManuelles(StatutSinistre.INDEMNISE).isEmpty());
        assertTrue(SinistreService.accepteDesPieces(StatutSinistre.DECLARE));
        assertTrue(SinistreService.accepteDesPieces(StatutSinistre.EN_ANALYSE));
        assertFalse(SinistreService.accepteDesPieces(StatutSinistre.ACCEPTE));
    }

    @Test
    void lesContratsDeclarablesSontLesContratsActifsDuClient() {
        List<Contrat> contrats = service.contratsDeclarables(clientId);
        assertTrue(contrats.stream().anyMatch(c -> c.getId().equals(contratActif.getId())));
        assertTrue(contrats.stream().allMatch(c -> c.getStatut() == StatutContrat.ACTIF
                && c.getClient().getId().equals(clientId)));
    }
}
