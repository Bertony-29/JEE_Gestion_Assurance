package j2e_assurance.repository.paiement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.support.BaseLocale;
import j2e_assurance.support.ContratDeTest;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Requêtes de {@link PaiementRepository} (et de son fragment) contre la base PostgreSQL locale. Chaque test travaille
 * sur un contrat de test créé dans sa propre transaction, annulée à la fin : le jeu de démonstration n'est jamais
 * modifié, y compris par {@code marquerRetards} qui agit sur toute la table. Les écritures de règlement,
 * d'annulation et de génération sont dans les services, pas ici.
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@BaseLocale
class PaiementRepositoryTest {

    private static final BigDecimal MONTANT = new BigDecimal("45.08");

    @Autowired
    private PaiementRepository paiements;

    @Autowired
    private EntityManager em;

    private Contrat contrat;
    private Long clientId;

    @BeforeEach
    void creerContratDeTest() {
        contrat = ContratDeTest.creer(em);
        clientId = contrat.getClient().getId();
    }

    /** Écrit une échéance du contrat de test à une date donnée. */
    private Paiement ajouter(LocalDate dateEcheance) {
        Paiement paiement = new Paiement(MONTANT, dateEcheance, contrat);
        em.persist(paiement);
        em.flush();
        return paiement;
    }

    @Test
    void marquerRetardsPasseEnRetardLesEcheancesDepassees() {
        LocalDate aujourdHui = LocalDate.now();
        Paiement passee = ajouter(aujourdHui.minusDays(10));
        Paiement hier = ajouter(aujourdHui.minusDays(1));
        Paiement aujourdhui = ajouter(aujourdHui);
        Paiement future = ajouter(aujourdHui.plusDays(10));

        int modifies = paiements.marquerRetards(aujourdHui);

        assertTrue(modifies >= 2);
        assertEquals(StatutPaiement.EN_RETARD, paiements.trouverParId(passee.getId()).getStatut());
        assertEquals(StatutPaiement.EN_RETARD, paiements.trouverParId(hier.getId()).getStatut());
        assertEquals(StatutPaiement.EN_ATTENTE, paiements.trouverParId(aujourdhui.getId()).getStatut());
        assertEquals(StatutPaiement.EN_ATTENTE, paiements.trouverParId(future.getId()).getStatut());
        assertEquals(0, paiements.marquerRetards(aujourdHui), "second passage : plus rien à marquer");
    }

    @Test
    void marquerRetardsNeToucheNiLesPayesNiLesAnnules() {
        LocalDate aujourdHui = LocalDate.now();
        Paiement paye = ajouter(aujourdHui.minusDays(20));
        paye.payer(ModePaiement.CB, aujourdHui.minusDays(19));
        Paiement annule = ajouter(aujourdHui.minusDays(15));
        annule.annuler();
        em.flush();

        paiements.marquerRetards(aujourdHui);

        assertEquals(StatutPaiement.PAYE, paiements.trouverParId(paye.getId()).getStatut());
        assertEquals(StatutPaiement.ANNULE, paiements.trouverParId(annule.getId()).getStatut());
    }

    @Test
    void trouverParContratRendLEcheancierDuPlusAncienAuPlusRecent() {
        LocalDate aujourdHui = LocalDate.now();
        Paiement tardive = ajouter(aujourdHui.plusDays(60));
        Paiement precoce = ajouter(aujourdHui.minusDays(60));
        Paiement milieu = ajouter(aujourdHui);
        em.clear();

        List<Paiement> echeancier = paiements.trouverParContrat(contrat.getId());

        assertEquals(List.of(precoce.getId(), milieu.getId(), tardive.getId()),
                echeancier.stream().map(Paiement::getId).toList());
        assertEquals(clientId, echeancier.get(0).getContrat().getClient().getId());
        assertTrue(paiements.trouverParContrat(-1L).isEmpty());
    }

    @Test
    void unClientNeVoitQueSesPaiements() {
        Paiement premier = ajouter(LocalDate.now().plusDays(3));

        assertTrue(paiements.appartientAuClient(premier.getId(), clientId));
        assertTrue(paiements.trouverParClient(clientId, PaiementRepository.FILTRE_TOUT).stream()
                .allMatch(p -> p.getContrat().getClient().getId().equals(clientId)));
        assertTrue(paiements.trouverParClient(clientId, PaiementRepository.FILTRE_TOUT).stream()
                .anyMatch(p -> p.getId().equals(premier.getId())));
        Long autreClient = clientId + 1;
        assertFalse(paiements.appartientAuClient(premier.getId(), autreClient));
        assertTrue(paiements.trouverParClient(autreClient, PaiementRepository.FILTRE_TOUT).stream()
                .noneMatch(p -> p.getContrat().getId().equals(contrat.getId())));
    }

    @Test
    void lesFiltresDeLEcranChoisissentLesStatuts() {
        LocalDate aujourdHui = LocalDate.now();
        Paiement paye = ajouter(aujourdHui.minusDays(40));
        paye.payer(ModePaiement.VIREMENT, aujourdHui.minusDays(39));
        Paiement enRetard = ajouter(aujourdHui.minusDays(20));
        enRetard.marquerEnRetardSi(aujourdHui);
        Paiement enAttente = ajouter(aujourdHui.plusDays(5));
        em.flush();

        List<Long> effectues = identifiants(paiements.trouverParClient(clientId, PaiementRepository.FILTRE_EFFECTUES));
        assertTrue(effectues.contains(paye.getId()));
        assertFalse(effectues.contains(enRetard.getId()));
        assertFalse(effectues.contains(enAttente.getId()));

        List<Long> dus = identifiants(paiements.trouverParClient(clientId, PaiementRepository.FILTRE_ATTENTE));
        assertFalse(dus.contains(paye.getId()));
        assertTrue(dus.contains(enRetard.getId()));
        assertTrue(dus.contains(enAttente.getId()));

        List<Long> tous = identifiants(paiements.trouverParClient(clientId, "valeur-inconnue"));
        assertTrue(tous.containsAll(List.of(paye.getId(), enRetard.getId(), enAttente.getId())));
    }

    @Test
    void lEcranAgentRendLEcheancierDuContratOuLaListeGlobale() {
        LocalDate aujourdHui = LocalDate.now();
        Paiement premiere = ajouter(aujourdHui.minusDays(30));
        Paiement seconde = ajouter(aujourdHui.plusDays(30));

        List<Long> duContrat = identifiants(paiements.trouverPourAgent(PaiementRepository.FILTRE_EFFECTUES,
                contrat.getId()));
        assertEquals(List.of(premiere.getId(), seconde.getId()), duContrat, "le filtre est ignoré avec un contrat");

        List<Long> globale = identifiants(paiements.trouverPourAgent(PaiementRepository.FILTRE_ATTENTE, null));
        assertTrue(globale.containsAll(List.of(premiere.getId(), seconde.getId())));
        assertTrue(identifiants(paiements.trouverPourAgent(PaiementRepository.FILTRE_EFFECTUES, null))
                .stream().noneMatch(duContrat::contains));
    }

    @Test
    void lesEcheancesAVenirSontEnAttenteDansLHorizonEtLaPlusProcheEstPremiere() {
        LocalDate aujourdHui = LocalDate.now();
        Paiement tropTot = ajouter(aujourdHui.minusDays(2));
        Paiement proche = ajouter(aujourdHui.plusDays(5));
        Paiement lointaine = ajouter(aujourdHui.plusDays(40));
        Paiement ceJour = ajouter(aujourdHui);

        List<Paiement> avenir = paiements.trouverEcheancesAVenir(clientId, PaiementRepository.JOURS_ECHEANCES);

        List<Long> ids = identifiants(avenir);
        assertTrue(ids.contains(proche.getId()));
        assertTrue(ids.contains(ceJour.getId()));
        assertFalse(ids.contains(tropTot.getId()));
        assertFalse(ids.contains(lointaine.getId()));
        assertTrue(ids.indexOf(ceJour.getId()) < ids.indexOf(proche.getId()));
        for (Paiement p : avenir) {
            assertEquals(StatutPaiement.EN_ATTENTE, p.getStatut());
            assertFalse(p.getDateEcheance().isBefore(aujourdHui));
            assertFalse(p.getDateEcheance().isAfter(aujourdHui.plusDays(PaiementRepository.JOURS_ECHEANCES)));
        }
        assertTrue(identifiants(paiements.trouverParClient(clientId, PaiementRepository.FILTRE_ECHEANCES))
                .containsAll(List.of(proche.getId(), ceJour.getId())));
        assertTrue(identifiants(paiements.trouverEcheancesAVenir(null, 365)).contains(lointaine.getId()));
    }

    @Test
    void verrouillerRelitUnPaiementOuRendNull() {
        Paiement paiement = ajouter(LocalDate.now().plusDays(1));

        Paiement verrouille = paiements.verrouiller(paiement.getId());

        assertNotNull(verrouille);
        assertEquals(paiement.getId(), verrouille.getId());
        assertNull(paiements.verrouiller(-1L));
        assertNull(paiements.trouverParId(-1L));
    }

    @Test
    void chargerContratRendLeContratAvecSonClient() {
        em.clear();

        Contrat charge = paiements.chargerContrat(contrat.getId());

        assertNotNull(charge);
        assertEquals(contrat.getNumero(), charge.getNumero());
        assertEquals(clientId, charge.getClient().getId());
        assertNull(paiements.chargerContrat(-1L));
    }

    @Test
    void lesNomsDesTypesSontRangesParIdentifiant() {
        Map<Long, String> noms = paiements.nomsTypesAssurance();

        assertFalse(noms.isEmpty());
        @SuppressWarnings("unchecked")
        List<Object[]> lignes = em.createNativeQuery("SELECT id, nom FROM types_assurance").getResultList();
        for (Object[] ligne : lignes) {
            assertEquals(ligne[1], noms.get(((Number) ligne[0]).longValue()));
        }
    }

    private static List<Long> identifiants(List<Paiement> liste) {
        return liste.stream().map(Paiement::getId).toList();
    }
}
