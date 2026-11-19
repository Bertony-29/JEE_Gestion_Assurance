package j2e_assurance.persistence;

import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JpaManager et la façade JPAUtil ouvrent la base de test avec validate (entités et scripts concordent).
 * Ignoré sans base de test (voir {@link BaseDeTest}).
 */
class JpaManagerIntegrationTest extends BaseDeTest {

    @Test
    void laFacadeExecuteUneRequeteSurLaBaseDeTest() {
        assertTrue(JPAUtil.estDisponible());
        try (EntityManager em = JPAUtil.getEntityManager()) {
            Object resultat = em.createNativeQuery("SELECT 1").getSingleResult();
            assertEquals(1, ((Number) resultat).intValue());
        }
    }
}
