package j2e_assurance.service.paiement;

import static j2e_assurance.support.ContratDeTest.PRIME;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

/**
 * Tests de {@link EcheancierService} contre la base PostgreSQL locale. Chaque test travaille sur un contrat de test
 * (prime 541,00, début il y a trois mois) créé dans une transaction annulée à la fin : le jeu de démonstration n'est
 * pas touché. Ce sont les tests de génération et d'annulation de l'ancien {@code PaiementDAOTest}. Les cas qui
 * demandent deux transactions simultanées sont dans {@link EcheancierServiceConcurrenceTest}.
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@BaseLocale
@Import(EcheancierService.class)
class EcheancierServiceTest {

    @Autowired
    private EcheancierService echeancier;

    @Autowired
    private PaiementRepository paiements;

    @Autowired
    private EntityManager em;

    private Contrat contrat;

    @BeforeEach
    void creerContratDeTest() {
        contrat = ContratDeTest.creer(em);
    }

    private List<Paiement> echeancierDuContrat() {
        em.flush();
        em.clear();
        return paiements.trouverParContrat(contrat.getId());
    }

    @Test
    void genererCreeDouzeEcheancesDontLaSommeVautLaPrimeSansDoublon() {
        List<Paiement> crees = echeancier.genererEcheances(contrat);

        assertEquals(12, crees.size());
        List<Paiement> relues = echeancierDuContrat();
        assertEquals(12, relues.size());
        BigDecimal somme = relues.stream().map(Paiement::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, PRIME.compareTo(somme), "la somme des mensualités doit valoir la prime");
        assertEquals(0, new BigDecimal("45.12").compareTo(relues.get(11).getMontant()), "12e mensualité ajustée");
        for (int k = 0; k < 12; k++) {
            assertEquals(contrat.getDateDebut().plusMonths(k), relues.get(k).getDateEcheance());
            assertEquals(StatutPaiement.EN_ATTENTE, relues.get(k).getStatut());
        }

        assertTrue(echeancier.genererEcheances(contrat).isEmpty(), "second appel : rien ne doit être créé");
        assertEquals(12, echeancierDuContrat().size());
    }

    @Test
    void genererRefuseUnContratResilie() {
        contrat.resilier();
        em.flush();

        assertThrows(IllegalStateException.class, () -> echeancier.genererEcheances(contrat));
        assertTrue(echeancierDuContrat().isEmpty(), "aucune échéance ne doit être créée");
    }

    @Test
    void genererRefuseUnContratSuspendu() {
        contrat.suspendre();
        em.flush();

        assertThrows(IllegalStateException.class, () -> echeancier.genererEcheances(contrat));
        assertTrue(echeancierDuContrat().isEmpty());
    }

    @Test
    void genererRefuseUnContratAbsentDeLaBase() {
        em.remove(contrat);
        em.flush();
        em.clear();

        IllegalArgumentException refus = assertThrows(IllegalArgumentException.class,
                () -> echeancier.genererEcheances(contrat));
        assertEquals("Élément introuvable.", refus.getMessage());
    }

    @Test
    void annulerNonPayesAnnuleLesDusEtGardeLesPayes() {
        Paiement premier = echeancier.genererEcheances(contrat).get(0);
        em.flush();
        premier.payer(ModePaiement.PRELEVEMENT, LocalDate.now());
        em.flush();

        int annules = echeancier.annulerNonPayes(contrat.getId());

        assertEquals(11, annules);
        for (Paiement p : echeancierDuContrat()) {
            StatutPaiement attendu = p.getId().equals(premier.getId()) ? StatutPaiement.PAYE : StatutPaiement.ANNULE;
            assertEquals(attendu, p.getStatut());
        }
        assertTrue(echeancier.genererEcheances(contrat).isEmpty(),
                "une échéance payée reste : aucun second échéancier");
        assertEquals(12, echeancierDuContrat().size());
    }

    @Test
    void genererApresDouzeEcheancesPayeesEstRefuse() {
        for (Paiement p : echeancier.genererEcheances(contrat)) {
            p.payer(ModePaiement.CB, LocalDate.now());
        }
        em.flush();

        assertTrue(echeancier.genererEcheances(contrat).isEmpty(), "la même période ne doit pas être facturée deux fois");
        assertEquals(12, echeancierDuContrat().size());
    }

    @Test
    void genererApresDouzeEcheancesAnnuleesEstPermis() {
        for (Paiement p : echeancier.genererEcheances(contrat)) {
            p.annuler();
        }
        em.flush();

        assertEquals(12, echeancier.genererEcheances(contrat).size());
    }

    @Test
    void seulUnContratActifPeutRecevoirDesEcheances() {
        assertTrue(EcheancierService.peutRecevoirEcheances(contrat));
        contrat.suspendre();
        assertFalse(EcheancierService.peutRecevoirEcheances(contrat));
    }

    @Test
    void lesTotauxSeparentLePayeLeDuEtLesAnnules() {
        List<Paiement> crees = echeancier.genererEcheances(contrat);
        crees.get(0).payer(ModePaiement.VIREMENT, LocalDate.now());
        crees.get(1).annuler();

        Map<String, BigDecimal> totaux = EcheancierService.totaux(crees);

        assertEquals(0, crees.get(0).getMontant().compareTo(totaux.get("paye")));
        BigDecimal attenduDu = crees.stream().skip(2).map(Paiement::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, attenduDu.compareTo(totaux.get("du")));
        assertEquals(0, totaux.get("paye").add(totaux.get("du")).compareTo(totaux.get("total")));
    }
}
