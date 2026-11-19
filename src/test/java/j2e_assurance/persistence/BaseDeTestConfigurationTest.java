package j2e_assurance.persistence;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lecture des variables de la base de test et garde-fou « base locale » (sans connexion). */
class BaseDeTestConfigurationTest {

    @Test
    void sansAdresseLaBaseDeTestNestPasConfiguree() {
        assertFalse(BaseDeTest.estConfiguree(Map.of()));
        assertThrows(IllegalStateException.class, () -> BaseDeTest.configuration(Map.of()));
    }

    @Test
    void lesVariablesCommunesPassentAvantCellesDeP5() {
        DatabaseConfig configuration = BaseDeTest.configuration(Map.of(
                "ASSURANCE_TESTS_BASE_URL", "jdbc:postgresql://localhost:5432/ga_integ",
                "ASSURANCE_TESTS_BASE_UTILISATEUR", "commun",
                "ASSURANCE_TESTS_BASE_MOT_DE_PASSE", "secret-commun",
                "P5_TESTS_BASE_URL", "jdbc:postgresql://localhost:5432/autre",
                "P5_TESTS_BASE_UTILISATEUR", "p5"));
        Map<String, Object> proprietes = configuration.proprietesJpa();

        assertEquals("jdbc:postgresql://localhost:5432/ga_integ", proprietes.get("jakarta.persistence.jdbc.url"));
        assertEquals("commun", proprietes.get("jakarta.persistence.jdbc.user"));
        assertEquals("validate", proprietes.get("hibernate.hbm2ddl.auto"));
    }

    @Test
    void repliSurLesVariablesDeP5() {
        Map<String, String> environnement = Map.of(
                "P5_TESTS_BASE_URL", "jdbc:postgresql://127.0.0.1:5432/assurance_test",
                "P5_TESTS_BASE_UTILISATEUR", "p5",
                "P5_TESTS_BASE_MOT_DE_PASSE", "secret-p5");

        assertTrue(BaseDeTest.estConfiguree(environnement));
        assertEquals("p5", BaseDeTest.configuration(environnement).proprietesJpa()
                .get("jakarta.persistence.jdbc.user"));
    }

    @Test
    void refuseUneBaseQuiNestPasLocale() {
        assertThrows(IllegalStateException.class, () -> BaseDeTest.configuration(Map.of(
                "ASSURANCE_TESTS_BASE_URL", "jdbc:postgresql://exemple.pooler.test:5432/postgres",
                "ASSURANCE_TESTS_BASE_UTILISATEUR", "u",
                "ASSURANCE_TESTS_BASE_MOT_DE_PASSE", "p")));
        assertThrows(IllegalStateException.class, () -> BaseDeTest.configuration(Map.of(
                "ASSURANCE_TESTS_BASE_URL", "jdbc:postgresql://localhost.exemple.test:5432/postgres",
                "ASSURANCE_TESTS_BASE_UTILISATEUR", "u",
                "ASSURANCE_TESTS_BASE_MOT_DE_PASSE", "p")));
    }
}
