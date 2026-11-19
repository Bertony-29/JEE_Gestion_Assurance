package j2e_assurance.persistence;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConfigTest {
    @Test
    void resteDesactiveeSansMotDePasse() {
        assertTrue(DatabaseConfig.depuisEnvironnement(Map.of()).isEmpty());
        assertTrue(DatabaseConfig.depuisEnvironnement(
                Map.of("SUPABASE_DB_PASSWORD", "  ")).isEmpty());
    }

    @Test
    void utiliseLePoolerEtUtilisateurParDefaut() {
        DatabaseConfig configuration = DatabaseConfig.depuisEnvironnement(
                Map.of("SUPABASE_DB_PASSWORD", "secret-local")).orElseThrow();

        Map<String, Object> proprietes = configuration.proprietesJpa();
        assertEquals(DatabaseConfig.DEFAULT_URL,
                proprietes.get("jakarta.persistence.jdbc.url"));
        assertEquals(DatabaseConfig.DEFAULT_USER,
                proprietes.get("jakarta.persistence.jdbc.user"));
        assertEquals("none", proprietes.get("hibernate.hbm2ddl.auto"));
    }

    @Test
    void accepteDesParametresLocauxSansExposerLeMotDePasse() {
        Map<String, String> environnement = new HashMap<>();
        environnement.put("SUPABASE_DB_PASSWORD", "mot-de-passe-test");
        environnement.put("SUPABASE_DB_URL",
                "jdbc:postgresql://localhost:5432/assurance");
        environnement.put("SUPABASE_DB_USER", "assurance");

        DatabaseConfig configuration = DatabaseConfig.depuisEnvironnement(environnement)
                .orElseThrow();

        assertEquals("assurance via localhost:5432", configuration.descriptionSecurisee());
        assertFalse(configuration.toString().contains("mot-de-passe-test"));
        assertTrue(configuration.toString().contains("password=***"));
    }

    @Test
    void conserveExactementLesCaracteresDuMotDePasse() {
        DatabaseConfig configuration = DatabaseConfig.depuisEnvironnement(
                Map.of("SUPABASE_DB_PASSWORD", " secret avec espaces ")).orElseThrow();

        assertEquals(" secret avec espaces ",
                configuration.proprietesJpa().get("jakarta.persistence.jdbc.password"));
    }

    @Test
    void refuseUneUrlQuiNestPasJdbcPostgresql() {
        assertThrows(IllegalArgumentException.class, () ->
                DatabaseConfig.depuisEnvironnement(Map.of(
                        "SUPABASE_DB_PASSWORD", "secret-local",
                        "SUPABASE_DB_URL", "https://example.test")));
    }
}
