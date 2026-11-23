package j2e_assurance.dao.stats;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.persistence.BaseDeTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Vérifie les requêtes du tableau de bord contre la vraie base PostgreSQL (jeu de démo chargé).
 * Ignoré sans base de test configurée (condition commune de {@link BaseDeTest}).
 * Lecture seule : le tableau de bord n'écrit plus en base (les retards sont marqués en tâche de fond),
 * ce que vérifie un test sur un contrat et un paiement créés pour lui puis supprimés.
 */
class StatsDAOBaseTest extends BaseDeTest {

    private static EntityManagerFactory emf;
    private static StatsDAO dao;

    @BeforeAll
    static void ouvrirBase() {
        emf = ouvrirFabrique();
        dao = new StatsDAO(emf);
    }

    @AfterAll
    static void fermerBase() {
        emf.close();
    }

    @Test
    void chaqueSerieMensuelleADouzePoints() {
        assertEquals(12, dao.nouveauxClientsParMois().size(), "C2");
        assertEquals(12, dao.contratsParMois().size(), "K3");
        assertEquals(12, dao.encaisseParMois().size(), "F3");
        assertEquals(12, dao.indemnisationsParMois().size(), "F6");
    }

    @Test
    void compteursContratsCoherentsAvecLaRepartitionParStatut() {
        Map<String, BigDecimal> compteurs = dao.compteursContrats();
        List<PointSerie> parStatut = dao.contratsParStatut();
        assertEquals(compteurs.get("actifs"), valeurDe(parStatut, "ACTIF"));
        assertEquals(compteurs.get("expires"), valeurDe(parStatut, "EXPIRE"));
        assertEquals(compteurs.get("resilies"), valeurDe(parStatut, "RESILIE"));
    }

    @Test
    void contratsParTypeCompteTousLesContrats() {
        BigDecimal total = dao.contratsParType().stream()
                .map(PointSerie::valeur)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        EntityManager em = emf.createEntityManager();
        try {
            long attendu = em.createQuery("SELECT COUNT(c) FROM Contrat c", Long.class).getSingleResult();
            assertEquals(attendu, total.longValueExact(), "K2 : somme des contrats par type");
        } finally {
            em.close();
        }
    }

    @Test
    void tauxRecouvrementEntreZeroEtCentOuNull() {
        BigDecimal taux = dao.tauxRecouvrement();
        if (taux != null) {
            assertTrue(taux.compareTo(BigDecimal.ZERO) >= 0 && taux.compareTo(new BigDecimal("100")) <= 0,
                    "taux hors de [0, 100] : " + taux);
        }
    }

    @Test
    void tableauDeBordNePassePasEnRetardUneEcheanceDepassee() {
        Long[] ids = creerContratAvecEcheanceDepassee();
        try {
            dao.tableauDeBord();
            assertEquals(StatutPaiement.EN_ATTENTE, statutPaiement(ids[1]),
                    "le tableau de bord ne doit plus écrire en base");
        } finally {
            supprimerContrat(ids[0]);
        }
    }

    /** Crée un contrat actif et une échéance EN_ATTENTE d'hier ; rend {id du contrat, id du paiement}. */
    private static Long[] creerContratAvecEcheanceDepassee() {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Utilisateur client = em.createQuery(
                            "SELECT u FROM Utilisateur u WHERE u.role.libelle = 'CLIENT' ORDER BY u.id", Utilisateur.class)
                    .setMaxResults(1).getSingleResult();
            Long typeId = ((Number) em.createNativeQuery("SELECT id FROM types_assurance ORDER BY id")
                    .setMaxResults(1).getSingleResult()).longValue();
            Contrat contrat = new Contrat("TEST-ST-" + System.nanoTime() % 1_000_000_000L,
                    LocalDate.now().minusMonths(3), LocalDate.now().plusMonths(9), new BigDecimal("120.00"),
                    client, typeId);
            contrat.activer();
            em.persist(contrat);
            Paiement paiement = new Paiement(new BigDecimal("10.00"), LocalDate.now().minusDays(1), contrat);
            em.persist(paiement);
            tx.commit();
            return new Long[] {contrat.getId(), paiement.getId()};
        } finally {
            if (tx.isActive()) {
                tx.rollback();
            }
            em.close();
        }
    }

    private static StatutPaiement statutPaiement(Long paiementId) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(Paiement.class, paiementId).getStatut();
        } finally {
            em.close();
        }
    }

    private static void supprimerContrat(Long contratId) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.createQuery("DELETE FROM Paiement p WHERE p.contrat.id = :id")
                    .setParameter("id", contratId).executeUpdate();
            em.createQuery("DELETE FROM Contrat c WHERE c.id = :id")
                    .setParameter("id", contratId).executeUpdate();
            tx.commit();
        } finally {
            em.close();
        }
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
