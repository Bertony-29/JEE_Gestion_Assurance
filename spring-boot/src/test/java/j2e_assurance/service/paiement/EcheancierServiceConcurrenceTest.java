package j2e_assurance.service.paiement;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cas de {@link EcheancierService} qui demandent de vraies transactions validées et deux transactions simultanées :
 * verrou de la ligne du contrat (deux générations), verrou de la ligne d'un paiement (règlement qui croise une
 * résiliation) et obligation d'être appelé dans une transaction. Pas de {@code @Transactional} sur la classe : le
 * contrat de test est écrit et supprimé par des transactions de ce test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@BaseLocale
class EcheancierServiceConcurrenceTest {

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
    void deuxGenerationsSimultaneesNeCreentQueDouzeEcheances() throws Exception {
        CompletableFuture<List<Paiement>> seconde = transaction.execute(statut -> {
            assertEquals(12, echeancier.genererEcheances(contrat).size());
            em.flush();
            CompletableFuture<List<Paiement>> autre = CompletableFuture.supplyAsync(
                    () -> new TransactionTemplate(gestionnaire).execute(s -> echeancier.genererEcheances(contrat)));
            pause();
            return autre;
        });

        assertTrue(seconde.get(30, TimeUnit.SECONDS).isEmpty(), "la seconde génération doit attendre puis refuser");
        assertEquals(12, paiements.trouverParContrat(contrat.getId()).size());
    }

    @Test
    void unPaiementQuiCroiseLaResiliationNEcrasePasAnnule() throws Exception {
        Long premierId = transaction.execute(statut -> echeancier.genererEcheances(contrat).get(0).getId());

        CompletableFuture<Paiement> reglement = transaction.execute(statut -> {
            assertEquals(12, echeancier.annulerNonPayes(contrat.getId()));
            CompletableFuture<Paiement> autre = CompletableFuture.supplyAsync(
                    () -> new TransactionTemplate(gestionnaire).execute(s -> {
                        Paiement verrouille = paiements.verrouiller(premierId);
                        verrouille.payer(ModePaiement.CB, LocalDate.now());
                        return verrouille;
                    }));
            pause();
            return autre;
        });

        ExecutionException refus = assertThrows(ExecutionException.class, () -> reglement.get(30, TimeUnit.SECONDS));
        assertTrue(refus.getCause() instanceof IllegalStateException, String.valueOf(refus.getCause()));
        assertEquals(StatutPaiement.ANNULE, paiements.trouverParId(premierId).getStatut());
    }

    @Test
    void sansTransactionEnCoursLesOperationsEchouent() {
        assertThrows(IllegalTransactionStateException.class, () -> echeancier.annulerNonPayes(contrat.getId()));
        assertThrows(IllegalTransactionStateException.class, () -> echeancier.genererEcheances(contrat));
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
