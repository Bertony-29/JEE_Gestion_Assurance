package j2e_assurance.repository.contrat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.support.BaseLocale;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Requêtes de {@link ContratRepository} et de son fragment de recherche, sur les contrats de démonstration
 * (CTR-DEMO-001 à CTR-DEMO-0xx). Lecture seule. Ignoré sans base de test (voir {@link BaseLocale}).
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@BaseLocale
class ContratRepositoryTest {

    @Autowired
    private ContratRepository contrats;

    @Autowired
    private EntityManager em;

    private Contrat premierContratDemo() {
        return contrats.rechercher("CTR-DEMO-001", null, null, null).get(0);
    }

    @Test
    void rechercherSansCritereRendTousLesContratsDuPlusRecentAuPlusAncien() {
        List<Contrat> tous = contrats.rechercher(null, null, null, null);

        assertFalse(tous.isEmpty());
        for (int i = 1; i < tous.size(); i++) {
            assertFalse(tous.get(i).getDateDebut().isAfter(tous.get(i - 1).getDateDebut()));
        }
        assertNotNull(tous.get(0).getClient().getNom());
        assertNotNull(tous.get(0).getTypeAssurance().getNom());
    }

    @Test
    void rechercherFiltreParTermeStatutTypeEtClient() {
        Contrat demo = premierContratDemo();
        assertEquals("CTR-DEMO-001", demo.getNumero());

        assertTrue(contrats.rechercher("ctr-demo-001", null, null, null).stream()
                .allMatch(c -> c.getNumero().equals("CTR-DEMO-001")));
        assertTrue(contrats.rechercher(demo.getClient().getNom().toUpperCase(), null, null, null).stream()
                .anyMatch(c -> c.getId().equals(demo.getId())));
        assertTrue(contrats.rechercher(demo.getClient().getPrenom() + " " + demo.getClient().getNom(), null, null, null)
                .stream().anyMatch(c -> c.getId().equals(demo.getId())));
        assertTrue(contrats.rechercher("  ", null, null, null).size() >= contrats.rechercher("ctr", null, null, null)
                .size());
        assertTrue(contrats.rechercher(null, StatutContrat.ACTIF, null, null).stream()
                .allMatch(c -> c.getStatut() == StatutContrat.ACTIF));
        assertTrue(contrats.rechercher(null, null, demo.getTypeAssurance().getId(), null).stream()
                .allMatch(c -> c.getTypeAssurance().getId().equals(demo.getTypeAssurance().getId())));
        assertTrue(contrats.rechercher(null, null, null, demo.getClient().getId()).stream()
                .allMatch(c -> c.getClient().getId().equals(demo.getClient().getId())));
        assertTrue(contrats.rechercher("introuvable-xyz", null, null, null).isEmpty());
    }

    @Test
    void trouverParClientEstLaRechercheSurLeClient() {
        Long clientId = premierContratDemo().getClient().getId();

        assertEquals(contrats.rechercher(null, null, null, clientId).stream().map(Contrat::getId).toList(),
                contrats.trouverParClient(clientId).stream().map(Contrat::getId).toList());
    }

    @Test
    void leDetailChargeClientTypeEtGaranties() {
        Contrat demo = premierContratDemo();
        em.clear();

        Contrat detail = contrats.trouverDetail(demo.getId()).orElseThrow();

        assertEquals(demo.getNumero(), detail.getNumero());
        assertTrue(em.getEntityManagerFactory().getPersistenceUnitUtil().isLoaded(detail, "garanties"));
        assertTrue(em.getEntityManagerFactory().getPersistenceUnitUtil().isLoaded(detail, "client"));
        assertFalse(detail.getGaranties().isEmpty());
        assertTrue(contrats.trouverDetail(-1L).isEmpty());
    }

    @Test
    void leDetailPourUnClientVerifieLaPropriete() {
        Contrat demo = premierContratDemo();
        Long clientId = demo.getClient().getId();

        assertTrue(contrats.trouverDetailPourClient(demo.getId(), clientId).isPresent());
        assertTrue(contrats.trouverDetailPourClient(demo.getId(), clientId + 1_000_000L).isEmpty());
    }

    @Test
    void trouverRenouvellementRetrouveLeContratQuiRenouvelle() {
        @SuppressWarnings("unchecked")
        List<Number> precedents = em.createNativeQuery(
                "SELECT contrat_precedent_id FROM contrats WHERE contrat_precedent_id IS NOT NULL").getResultList();
        for (Number precedent : precedents) {
            Optional<Contrat> suite = contrats.trouverRenouvellement(precedent.longValue());
            assertTrue(suite.isPresent());
            assertEquals(precedent.longValue(), suite.get().getContratPrecedent().getId());
        }
        assertTrue(contrats.trouverRenouvellement(-1L).isEmpty());
    }

    @Test
    void numeroExisteIgnoreLaCasseEtLesEspaces() {
        assertTrue(contrats.numeroExiste("CTR-DEMO-001"));
        assertTrue(contrats.numeroExiste("  ctr-demo-001 "));
        assertFalse(contrats.numeroExiste("CTR-INCONNU-999"));
    }

    @Test
    void lesClientsActifsSontDesComptesClientActifs() {
        List<Utilisateur> clients = contrats.clientsActifs();

        assertFalse(clients.isEmpty());
        assertTrue(clients.stream().allMatch(u -> u.isActif() && "CLIENT".equals(u.getRole().getLibelle())));
        Long id = clients.get(0).getId();
        assertTrue(contrats.trouverClientActif(id).isPresent());
        Long agentId = em.createQuery("SELECT u.id FROM Utilisateur u WHERE u.role.libelle = 'AGENT'", Long.class)
                .setMaxResults(1).getSingleResult();
        assertTrue(contrats.trouverClientActif(agentId).isEmpty());
    }
}
