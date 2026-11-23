package j2e_assurance.service.paiement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.repository.paiement.PaiementRepository;
import j2e_assurance.support.BaseLocale;
import j2e_assurance.support.ContratDeTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Règles de {@link PaiementService} contre la base PostgreSQL locale (transposé de l'ancien {@code PaiementDAOTest},
 * côté règles). Chaque test travaille sur un contrat de test dédié (prime 541,00, début il y a trois mois), créé avant
 * le test et supprimé après avec ses paiements : le jeu de démonstration n'est pas touché, sauf par
 * {@code marquerRetards}, qui fait sur toute la table ce que fait la tâche de fond horaire. Pas de
 * {@code @Transactional} sur la classe : chaque appel du service valide sa propre transaction, comme en production.
 * Ignoré sans base de test (voir {@link BaseLocale}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@BaseLocale
class PaiementServiceBaseTest {

    @Autowired
    private PaiementService service;

    @Autowired
    private EcheancierService echeancier;

    @Autowired
    private PaiementRepository paiements;

    @Autowired
    private PlatformTransactionManager gestionnaire;

    @PersistenceContext
    private EntityManager em;

    private TransactionTemplate transaction;
    private Contrat contrat;

    @BeforeEach
    void creerContratDeTest() {
        transaction = new TransactionTemplate(gestionnaire);
        contrat = transaction.execute(statut -> ContratDeTest.creer(em));
    }

    @AfterEach
    void supprimerContratDeTest() {
        transaction.executeWithoutResult(statut -> {
            em.createQuery("DELETE FROM Paiement p WHERE p.contrat.id = :id")
                    .setParameter("id", contrat.getId()).executeUpdate();
            em.createQuery("DELETE FROM Contrat c WHERE c.id = :id")
                    .setParameter("id", contrat.getId()).executeUpdate();
        });
    }

    @Test
    void genererCreeDouzeEcheancesDontLaSommeVautLaPrimeSansDoublon() {
        List<Paiement> crees = service.genererEcheances(contrat);

        assertEquals(12, crees.size());
        List<Paiement> echeancier = paiements.trouverParContrat(contrat.getId());
        assertEquals(12, echeancier.size());
        BigDecimal somme = echeancier.stream().map(Paiement::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, ContratDeTest.PRIME.compareTo(somme), "la somme des mensualités doit valoir la prime");
        assertEquals(0, new BigDecimal("45.12").compareTo(echeancier.get(11).getMontant()), "12e mensualité ajustée");
        for (int k = 0; k < 12; k++) {
            assertEquals(contrat.getDateDebut().plusMonths(k), echeancier.get(k).getDateEcheance());
            assertEquals(StatutPaiement.EN_ATTENTE, echeancier.get(k).getStatut());
        }

        assertTrue(service.genererEcheances(contrat).isEmpty(), "second appel : rien ne doit être créé");
        assertEquals(12, paiements.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void genererRefuseUnContratResilie() {
        transaction.executeWithoutResult(statut -> em.find(Contrat.class, contrat.getId()).resilier());

        assertThrows(IllegalStateException.class, () -> service.genererEcheances(contrat));
        assertTrue(paiements.trouverParContrat(contrat.getId()).isEmpty(), "aucune échéance ne doit être créée");
    }

    @Test
    void genererRefuseUnContratSuspendu() {
        transaction.executeWithoutResult(statut -> em.find(Contrat.class, contrat.getId()).suspendre());

        assertThrows(IllegalStateException.class, () -> service.genererEcheances(contrat));
        assertTrue(paiements.trouverParContrat(contrat.getId()).isEmpty());
    }

    @Test
    void marquerRetardsPasseEnRetardLesEcheancesDepassees() {
        service.genererEcheances(contrat);
        LocalDate aujourdHui = LocalDate.now();
        long attendus = paiements.trouverParContrat(contrat.getId()).stream()
                .filter(p -> p.getDateEcheance().isBefore(aujourdHui)).count();

        int modifies = service.marquerRetards(aujourdHui);

        assertTrue(attendus >= 2, "le contrat de test commence il y a trois mois");
        assertTrue(modifies >= attendus);
        for (Paiement p : paiements.trouverParContrat(contrat.getId())) {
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
        assertEquals(ModePaiement.CB, paiements.trouverParId(premier.getId()).getMode(), "le premier règlement reste");

        Map<String, BigDecimal> totaux = EcheancierService.totaux(paiements.trouverParContrat(contrat.getId()));
        assertEquals(0, premier.getMontant().compareTo(totaux.get("paye")));
        assertEquals(0, ContratDeTest.PRIME.compareTo(totaux.get("total")));
    }

    @Test
    void payerOuAnnulerUnPaiementInconnuEstRefuse() {
        IllegalArgumentException payer = assertThrows(IllegalArgumentException.class,
                () -> service.payer(Long.MAX_VALUE, ModePaiement.CB, LocalDate.now()));
        assertEquals("Élément introuvable.", payer.getMessage());
        IllegalArgumentException annuler = assertThrows(IllegalArgumentException.class,
                () -> service.annuler(Long.MAX_VALUE));
        assertEquals("Élément introuvable.", annuler.getMessage());
    }

    @Test
    void annulerUneEcheanceDueEtRefuserUneEcheancePayee() {
        List<Paiement> crees = service.genererEcheances(contrat);
        Paiement premier = crees.get(0);
        Paiement second = crees.get(1);
        service.payer(premier.getId(), ModePaiement.CB, LocalDate.now());

        assertEquals(StatutPaiement.ANNULE, service.annuler(second.getId()).getStatut());
        assertThrows(IllegalStateException.class, () -> service.annuler(premier.getId()));
        assertThrows(IllegalStateException.class, () -> service.annuler(second.getId()));
        assertEquals(StatutPaiement.PAYE, paiements.trouverParId(premier.getId()).getStatut());
        assertEquals(StatutPaiement.ANNULE, paiements.trouverParId(second.getId()).getStatut());
    }

    @Test
    void annulerNonPayesAnnuleLesDusEtGardeLesPayes() {
        Paiement premier = service.genererEcheances(contrat).get(0);
        service.payer(premier.getId(), ModePaiement.PRELEVEMENT, LocalDate.now());

        int annules = transaction.execute(statut -> echeancier.annulerNonPayes(contrat.getId()));

        assertEquals(11, annules);
        for (Paiement p : paiements.trouverParContrat(contrat.getId())) {
            StatutPaiement attendu = p.getId().equals(premier.getId()) ? StatutPaiement.PAYE : StatutPaiement.ANNULE;
            assertEquals(attendu, p.getStatut());
        }
        assertTrue(service.genererEcheances(contrat).isEmpty(), "une échéance payée reste : aucun second échéancier");
        assertEquals(12, paiements.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void genererApresDouzeEcheancesPayeesEstRefuse() {
        for (Paiement p : service.genererEcheances(contrat)) {
            service.payer(p.getId(), ModePaiement.CB, LocalDate.now());
        }

        assertTrue(service.genererEcheances(contrat).isEmpty(), "la même période ne doit pas être facturée deux fois");
        assertEquals(12, paiements.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void genererApresDouzeEcheancesAnnuleesEstPermis() {
        for (Paiement p : service.genererEcheances(contrat)) {
            service.annuler(p.getId());
        }

        assertEquals(12, service.genererEcheances(contrat).size());
    }

    @Test
    void deuxGenerationsSimultaneesNeCreentQueDouzeEcheances() throws Exception {
        CompletableFuture<List<Paiement>> seconde = transaction.execute(statut -> {
            assertEquals(12, echeancier.genererEcheances(contrat).size());
            em.flush();
            CompletableFuture<List<Paiement>> autre =
                    CompletableFuture.supplyAsync(() -> service.genererEcheances(contrat));
            pause();
            return autre;
        });

        assertTrue(seconde.get(30, TimeUnit.SECONDS).isEmpty(), "la seconde génération doit attendre puis refuser");
        assertEquals(12, paiements.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void unPaiementQuiCroiseLaResiliationNEcrasePasAnnule() throws Exception {
        Paiement premier = service.genererEcheances(contrat).get(0);

        CompletableFuture<Paiement> reglement = transaction.execute(statut -> {
            assertEquals(12, echeancier.annulerNonPayes(contrat.getId()));
            CompletableFuture<Paiement> autre = CompletableFuture.supplyAsync(
                    () -> service.payer(premier.getId(), ModePaiement.CB, LocalDate.now()));
            pause();
            return autre;
        });

        ExecutionException refus = assertThrows(ExecutionException.class, () -> reglement.get(30, TimeUnit.SECONDS));
        assertTrue(refus.getCause() instanceof IllegalStateException, String.valueOf(refus.getCause()));
        assertEquals(StatutPaiement.ANNULE, paiements.trouverParId(premier.getId()).getStatut());
    }

    @Test
    void unReglementLuAvantLeVerrouRelitLeStatutValide() {
        Paiement premier = service.genererEcheances(contrat).get(0);

        IllegalStateException refus = assertThrows(IllegalStateException.class, () -> transaction.execute(statut -> {
            Paiement lu = em.find(Paiement.class, premier.getId());
            assertEquals(StatutPaiement.EN_ATTENTE, lu.getStatut());
            CompletableFuture.runAsync(() -> transaction.executeWithoutResult(
                    s -> echeancier.annulerNonPayes(contrat.getId()))).join();
            return service.payer(premier.getId(), ModePaiement.CB, LocalDate.now());
        }));

        assertEquals("Ce paiement a déjà été enregistré ou annulé.", refus.getMessage());
        assertEquals(StatutPaiement.ANNULE, paiements.trouverParId(premier.getId()).getStatut());
    }

    @Test
    void unClientNeVoitQueSesPaiements() {
        Paiement premier = service.genererEcheances(contrat).get(0);
        Long clientId = contrat.getClient().getId();

        assertTrue(service.appartientAuClient(premier.getId(), clientId));
        assertTrue(service.trouverParClient(clientId, PaiementRepository.FILTRE_TOUT).stream()
                .allMatch(p -> p.getContrat().getClient().getId().equals(clientId)));
        Long autreClient = clientId + 1;
        assertFalse(service.appartientAuClient(premier.getId(), autreClient));
        assertTrue(service.trouverParClient(autreClient, PaiementRepository.FILTRE_TOUT).stream()
                .noneMatch(p -> p.getContrat().getId().equals(contrat.getId())));
    }

    @Test
    void leFiltreInconnuDonneLeFiltreParDefaut() {
        assertEquals(PaiementRepository.FILTRE_EFFECTUES,
                PaiementService.lireFiltre("effectues", PaiementRepository.FILTRE_TOUT));
        assertEquals(PaiementRepository.FILTRE_ATTENTE, PaiementService.lireFiltre(null, PaiementRepository.FILTRE_ATTENTE));
        assertEquals(PaiementRepository.FILTRE_TOUT, PaiementService.lireFiltre("inconnu", PaiementRepository.FILTRE_TOUT));
    }

    /** Laisse à l'autre transaction le temps d'arriver sur le verrou. */
    private static void pause() {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
