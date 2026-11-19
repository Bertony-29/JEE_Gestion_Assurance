package j2e_assurance.dao.stats;

import j2e_assurance.util.paiement.BaseTestP5;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Vérifie les requêtes du tableau de bord contre la vraie base PostgreSQL (jeu de démo chargé).
 * Ignoré si la variable {@code P5_TESTS_BASE_URL} n'est pas définie (voir {@link BaseTestP5}).
 * Lecture seule, sauf la mise à jour des retards (F9) faite à chaque affichage du tableau de bord.
 */
@EnabledIfEnvironmentVariable(named = "P5_TESTS_BASE_URL", matches = ".+")
class StatsDAOTest {

    private static EntityManagerFactory emf;
    private static StatsDAO dao;

    @BeforeAll
    static void ouvrirBase() {
        emf = BaseTestP5.ouvrir();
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
    void tauxRecouvrementEntreZeroEtCentOuNull() {
        BigDecimal taux = dao.tauxRecouvrement();
        if (taux != null) {
            assertTrue(taux.compareTo(BigDecimal.ZERO) >= 0 && taux.compareTo(new BigDecimal("100")) <= 0,
                    "taux hors de [0, 100] : " + taux);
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
