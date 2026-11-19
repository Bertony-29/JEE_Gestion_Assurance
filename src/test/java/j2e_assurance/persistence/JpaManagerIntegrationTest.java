package j2e_assurance.persistence;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Test d'intégration optionnel, exécuté uniquement si le mot de passe local est configuré. */
class JpaManagerIntegrationTest {
    @AfterEach
    void fermerJpa() {
        JpaManager.fermer();
    }

    @Test
    void ouvreUneConnexionReelleEtExecuteUneRequete() {
        Optional<DatabaseConfig> configuration = DatabaseConfig.depuisEnvironnement();
        assumeTrue(configuration.isPresent(),
                "SUPABASE_DB_PASSWORD absente : test d'intégration ignoré.");

        JpaManager.initialiser(configuration.orElseThrow());

        assertTrue(JpaManager.estDisponible());
        try (EntityManager entityManager = JpaManager.creerEntityManager()) {
            Object resultat = entityManager.createNativeQuery("SELECT 1").getSingleResult();
            assertEquals(1, ((Number) resultat).intValue());
        }
    }
}
