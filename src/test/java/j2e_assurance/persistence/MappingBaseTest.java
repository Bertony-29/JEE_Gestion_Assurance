package j2e_assurance.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Vérifie le mapping contre la base de test : le démarrage de l'unité de persistance échoue si
 * une entité ne peut pas être reliée aux tables, puis la table {@code paiements} doit contenir
 * le jeu de démo. Suppose que {@code sql/05_paiements.sql} a été exécuté.
 *
 * Ignoré sans base de test configurée (condition commune de {@link BaseDeTest}).
 */
class MappingBaseTest extends BaseDeTest {

    private static EntityManagerFactory emf;

    @BeforeAll
    static void ouvrirBase() {
        emf = ouvrirFabrique();
    }

    @AfterAll
    static void fermerBase() {
        emf.close();
    }

    @Test
    void leMappingEstValideEtLaTablePaiementsEstRemplie() {
        EntityManager em = emf.createEntityManager();
        try {
            Number nb = (Number) em.createNativeQuery("SELECT COUNT(*) FROM paiements").getSingleResult();
            assertTrue(nb.longValue() > 0, "la table paiements doit contenir le jeu de démo");
        } finally {
            em.close();
        }
    }
}
