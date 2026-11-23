package j2e_assurance.repository.stats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.support.BaseLocale;
import j2e_assurance.support.ContratDeTest;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

/**
 * Vérifie les requêtes du tableau de bord contre la vraie base PostgreSQL (jeu de démonstration chargé). Ignoré sans
 * base de test (voir {@link BaseLocale}). Lecture seule : le tableau de bord n'écrit pas en base (les retards sont
 * marqués en tâche de fond), ce que vérifie un test sur un contrat et un paiement créés pour lui dans une
 * transaction annulée à la fin.
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@BaseLocale
@Import(StatsRepository.class)
class StatsRepositoryTest {

    @Autowired
    private StatsRepository stats;

    @Autowired
    private EntityManager em;

    @Test
    void chaqueSerieMensuelleADouzePoints() {
        assertEquals(12, stats.nouveauxClientsParMois().size(), "C2");
        assertEquals(12, stats.contratsParMois().size(), "K3");
        assertEquals(12, stats.encaisseParMois().size(), "F3");
        assertEquals(12, stats.indemnisationsParMois().size(), "F6");
    }

    @Test
    void compteursContratsCoherentsAvecLaRepartitionParStatut() {
        Map<String, BigDecimal> compteurs = stats.compteursContrats();
        List<PointSerie> parStatut = stats.contratsParStatut();
        assertEquals(compteurs.get("actifs"), valeurDe(parStatut, "ACTIF"));
        assertEquals(compteurs.get("expires"), valeurDe(parStatut, "EXPIRE"));
        assertEquals(compteurs.get("resilies"), valeurDe(parStatut, "RESILIE"));
    }

    @Test
    void contratsParTypeCompteTousLesContrats() {
        BigDecimal total = stats.contratsParType().stream()
                .map(PointSerie::valeur)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long attendu = em.createQuery("SELECT COUNT(c) FROM Contrat c", Long.class).getSingleResult();
        assertEquals(attendu, total.longValueExact(), "K2 : somme des contrats par type");
    }

    @Test
    void leTableauDeBordPorteLesContratsParTypeEtLesIndemnisationsParMois() {
        TableauDeBord tableau = stats.tableauDeBord();
        assertEquals(stats.contratsParType(), tableau.getContratsParType(), "K2");
        assertEquals(12, tableau.getIndemnisationsParMois().size(), "F6");
    }

    @Test
    void tauxRecouvrementEntreZeroEtCentOuNull() {
        BigDecimal taux = stats.tauxRecouvrement();
        if (taux != null) {
            assertTrue(taux.compareTo(BigDecimal.ZERO) >= 0 && taux.compareTo(new BigDecimal("100")) <= 0,
                    "taux hors de [0, 100] : " + taux);
        }
    }

    @Test
    void tableauDeBordNePassePasEnRetardUneEcheanceDepassee() {
        Contrat contrat = ContratDeTest.creer(em);
        Paiement paiement = new Paiement(new BigDecimal("10.00"), LocalDate.now().minusDays(1), contrat);
        em.persist(paiement);
        em.flush();
        em.clear();

        assertNotNull(stats.tableauDeBord());

        assertEquals(StatutPaiement.EN_ATTENTE, em.find(Paiement.class, paiement.getId()).getStatut(),
                "le tableau de bord ne doit pas écrire en base");
    }

    /** Valeur du point de libellé donné, ou 0 si le statut n'apparaît pas (aucun contrat dans ce statut). */
    private static BigDecimal valeurDe(List<PointSerie> serie, String libelle) {
        return serie.stream()
                .filter(p -> p.libelle().equals(libelle))
                .map(PointSerie::valeur)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }
}
