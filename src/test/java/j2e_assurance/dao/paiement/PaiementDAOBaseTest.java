package j2e_assurance.dao.paiement;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.persistence.BaseDeTest;
import j2e_assurance.service.paiement.PaiementService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de {@link PaiementDAO} et des règles de {@link PaiementService} contre la base PostgreSQL de test.
 *
 * Chaque test travaille sur un contrat de test dédié (prime 541,00, début il y a trois mois), créé
 * avant le test et supprimé après avec ses paiements : le jeu de démo n'est pas touché, sauf par
 * {@code marquerRetards}, qui fait sur toute la table ce que fait la tâche de fond horaire.
 * Ignoré sans base de test configurée (condition commune de {@link BaseDeTest}).
 */
class PaiementDAOBaseTest extends BaseDeTest {

    private static final BigDecimal PRIME = new BigDecimal("541.00");

    private static EntityManagerFactory emf;
    private static PaiementDAO dao;
    private static PaiementService service;
    private Contrat contrat;

    @BeforeAll
    static void ouvrirBase() {
        emf = ouvrirFabrique();
        dao = new PaiementDAO(emf);
        service = new PaiementService(emf);
    }

    @AfterAll
    static void fermerBase() {
        emf.close();
    }

    @BeforeEach
    void creerContratDeTest() {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Utilisateur client = em.createQuery(
                            "SELECT u FROM Utilisateur u WHERE u.role.libelle = 'CLIENT' ORDER BY u.id", Utilisateur.class)
                    .setMaxResults(1).getSingleResult();
            Long typeId = ((Number) em.createNativeQuery("SELECT id FROM types_assurance ORDER BY id")
                    .setMaxResults(1).getSingleResult()).longValue();
            contrat = new Contrat("TEST-M2-" + System.nanoTime() % 1_000_000_000L,
                    LocalDate.now().minusMonths(3), LocalDate.now().plusMonths(9), PRIME, client, typeId);
            contrat.activer();
            em.persist(contrat);
            tx.commit();
        } finally {
            em.close();
        }
    }

    @AfterEach
    void supprimerContratDeTest() {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.createQuery("DELETE FROM Paiement p WHERE p.contrat.id = :id")
                    .setParameter("id", contrat.getId()).executeUpdate();
            em.createQuery("DELETE FROM Contrat c WHERE c.id = :id")
                    .setParameter("id", contrat.getId()).executeUpdate();
            tx.commit();
        } finally {
            em.close();
        }
    }

    @Test
    void genererCreeDouzeEcheancesDontLaSommeVautLaPrimeSansDoublon() {
        List<Paiement> crees = service.genererEcheances(contrat);

        assertEquals(12, crees.size());
        List<Paiement> echeancier = dao.trouverParContrat(contrat.getId());
        assertEquals(12, echeancier.size());
        BigDecimal somme = echeancier.stream().map(Paiement::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, PRIME.compareTo(somme), "la somme des mensualités doit valoir la prime");
        assertEquals(0, new BigDecimal("45.12").compareTo(echeancier.get(11).getMontant()), "12e mensualité ajustée");
        for (int k = 0; k < 12; k++) {
            assertEquals(contrat.getDateDebut().plusMonths(k), echeancier.get(k).getDateEcheance());
            assertEquals(StatutPaiement.EN_ATTENTE, echeancier.get(k).getStatut());
        }

        assertTrue(service.genererEcheances(contrat).isEmpty(), "second appel : rien ne doit être créé");
        assertEquals(12, dao.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void genererRefuseUnContratResilie() {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.find(Contrat.class, contrat.getId()).resilier();
            tx.commit();
        } finally {
            em.close();
        }

        assertThrows(IllegalStateException.class, () -> service.genererEcheances(contrat));
        assertTrue(dao.trouverParContrat(contrat.getId()).isEmpty(), "aucune échéance ne doit être créée");
    }

    @Test
    void marquerRetardsPasseEnRetardLesEcheancesDepassees() {
        service.genererEcheances(contrat);
        LocalDate aujourdHui = LocalDate.now();
        long attendus = dao.trouverParContrat(contrat.getId()).stream()
                .filter(p -> p.getDateEcheance().isBefore(aujourdHui)).count();

        int modifies = service.marquerRetards(aujourdHui);

        assertTrue(attendus >= 2, "le contrat de test commence il y a trois mois");
        assertTrue(modifies >= attendus);
        for (Paiement p : dao.trouverParContrat(contrat.getId())) {
            StatutPaiement attendu = p.getDateEcheance().isBefore(aujourdHui)
                    ? StatutPaiement.EN_RETARD : StatutPaiement.EN_ATTENTE;
            assertEquals(attendu, p.getStatut(), "échéance du " + p.getDateEcheance());
        }
        assertEquals(0, service.marquerRetards(aujourdHui), "second passage : plus rien à marquer");
    }

    @Test
    void payerUnPaiementDejaPayeEstRefuse() {
        Paiement premier = service.genererEcheances(contrat).get(0);

        Paiement paye = service.payer(premier.getId(), ModePaiement.CB, LocalDate.now());
        assertEquals(StatutPaiement.PAYE, paye.getStatut());
        assertEquals(ModePaiement.CB, paye.getMode());

        IllegalStateException refus = assertThrows(IllegalStateException.class,
                () -> service.payer(premier.getId(), ModePaiement.VIREMENT, LocalDate.now()));
        assertEquals("Ce paiement a déjà été enregistré ou annulé.", refus.getMessage());
        assertEquals(ModePaiement.CB, dao.trouverParId(premier.getId()).getMode(), "le premier règlement reste");

        Map<String, BigDecimal> totaux = PaiementService.totaux(dao.trouverParContrat(contrat.getId()));
        assertEquals(0, premier.getMontant().compareTo(totaux.get("paye")));
        assertEquals(0, PRIME.compareTo(totaux.get("total")));
    }

    @Test
    void annulerNonPayesAnnuleLesDusEtGardeLesPayes() {
        Paiement premier = service.genererEcheances(contrat).get(0);
        service.payer(premier.getId(), ModePaiement.PRELEVEMENT, LocalDate.now());

        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        int annules;
        try {
            tx.begin();
            annules = dao.annulerNonPayes(em, contrat.getId());
            tx.commit();
        } finally {
            em.close();
        }

        assertEquals(11, annules);
        for (Paiement p : dao.trouverParContrat(contrat.getId())) {
            StatutPaiement attendu = p.getId().equals(premier.getId()) ? StatutPaiement.PAYE : StatutPaiement.ANNULE;
            assertEquals(attendu, p.getStatut());
        }
        assertTrue(service.genererEcheances(contrat).isEmpty(),
                "une échéance payée reste : aucun second échéancier");
        assertEquals(12, dao.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void genererApresDouzeEcheancesPayeesEstRefuse() {
        for (Paiement p : service.genererEcheances(contrat)) {
            service.payer(p.getId(), ModePaiement.CB, LocalDate.now());
        }

        assertTrue(service.genererEcheances(contrat).isEmpty(), "la même période ne doit pas être facturée deux fois");
        assertEquals(12, dao.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void genererApresDouzeEcheancesAnnuleesEstPermis() {
        for (Paiement p : service.genererEcheances(contrat)) {
            service.annuler(p.getId());
        }

        assertEquals(12, service.genererEcheances(contrat).size());
    }

    @Test
    void genererRefuseUnContratSuspendu() {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.find(Contrat.class, contrat.getId()).suspendre();
            tx.commit();
        } finally {
            em.close();
        }

        assertThrows(IllegalStateException.class, () -> service.genererEcheances(contrat));
        assertTrue(dao.trouverParContrat(contrat.getId()).isEmpty());
    }

    @Test
    void deuxGenerationsSimultaneesNeCreentQueDouzeEcheances() throws Exception {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            assertEquals(12, service.genererEcheances(em, contrat).size());
            em.flush();
            CompletableFuture<List<Paiement>> seconde = CompletableFuture.supplyAsync(() -> service.genererEcheances(contrat));
            Thread.sleep(1500);
            tx.commit();
            assertTrue(seconde.get(30, TimeUnit.SECONDS).isEmpty(), "la seconde génération doit attendre puis refuser");
        } finally {
            if (tx.isActive()) {
                tx.rollback();
            }
            em.close();
        }
        assertEquals(12, dao.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void unPaiementQuiCroiseLaResiliationNEcrasePasAnnule() throws Exception {
        Paiement premier = service.genererEcheances(contrat).get(0);
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            assertEquals(12, dao.annulerNonPayes(em, contrat.getId()));
            CompletableFuture<Paiement> paiement = CompletableFuture.supplyAsync(
                    () -> service.payer(premier.getId(), ModePaiement.CB, LocalDate.now()));
            Thread.sleep(1500);
            tx.commit();
            ExecutionException refus = assertThrows(ExecutionException.class, () -> paiement.get(30, TimeUnit.SECONDS));
            assertTrue(refus.getCause() instanceof IllegalStateException, String.valueOf(refus.getCause()));
        } finally {
            if (tx.isActive()) {
                tx.rollback();
            }
            em.close();
        }
        assertEquals(StatutPaiement.ANNULE, dao.trouverParId(premier.getId()).getStatut());
    }

    @Test
    void unClientNeVoitQueSesPaiements() {
        Paiement premier = service.genererEcheances(contrat).get(0);
        Long clientId = contrat.getClient().getId();

        assertTrue(dao.appartientAuClient(premier.getId(), clientId));
        assertTrue(dao.trouverParClient(clientId, PaiementDAO.FILTRE_TOUT).stream()
                .allMatch(p -> p.getContrat().getClient().getId().equals(clientId)));
        Long autreClient = clientId + 1;
        assertTrue(!dao.appartientAuClient(premier.getId(), autreClient));
        assertTrue(dao.trouverParClient(autreClient, PaiementDAO.FILTRE_TOUT).stream()
                .noneMatch(p -> p.getContrat().getId().equals(contrat.getId())));
    }
}
