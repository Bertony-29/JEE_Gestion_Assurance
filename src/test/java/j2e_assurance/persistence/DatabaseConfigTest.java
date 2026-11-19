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
        assertFalse(proprietes.containsKey("hibernate.hbm2ddl.auto"),
                "Sans ASSURANCE_HBM2DDL, la valeur de persistence.xml s'applique.");
    }

    @Test
    void sappuieSurLAncienneVariableDuMotDePasse() {
        DatabaseConfig configuration = DatabaseConfig.depuisEnvironnement(
                Map.of("SUPABASE_MOT_DE_PASSE", "ancien-secret")).orElseThrow();

        assertEquals("ancien-secret", configuration.proprietesJpa().get("jakarta.persistence.jdbc.password"));
    }

    @Test
    void prefereLaNouvelleVariableDuMotDePasse() {
        DatabaseConfig configuration = DatabaseConfig.depuisEnvironnement(Map.of(
                "SUPABASE_DB_PASSWORD", "nouveau", "SUPABASE_MOT_DE_PASSE", "ancien")).orElseThrow();

        assertEquals("nouveau", configuration.proprietesJpa().get("jakarta.persistence.jdbc.password"));
    }

    @Test
    void appliqueUneValeurAdmiseDeAssuranceHbm2ddl() {
        Map<String, String> attendues = Map.of("none", "none", "validate", "validate", "update", "update",
                " VALIDATE ", "validate");
        attendues.forEach((saisie, attendue) -> {
            DatabaseConfig configuration = DatabaseConfig.depuisEnvironnement(Map.of(
                    "SUPABASE_DB_PASSWORD", "secret-local", "ASSURANCE_HBM2DDL", saisie)).orElseThrow();
            assertEquals(attendue, configuration.proprietesJpa().get("hibernate.hbm2ddl.auto"), saisie);
        });
    }

    @Test
    void ignoreUneValeurVideDeAssuranceHbm2ddl() {
        DatabaseConfig configuration = DatabaseConfig.depuisEnvironnement(Map.of(
                "SUPABASE_DB_PASSWORD", "secret-local", "ASSURANCE_HBM2DDL", "  ")).orElseThrow();

        assertFalse(configuration.proprietesJpa().containsKey("hibernate.hbm2ddl.auto"));
    }

    @Test
    void refuseUneValeurInvalideDeAssuranceHbm2ddl() {
        assertThrows(IllegalArgumentException.class, () -> DatabaseConfig.depuisEnvironnement(Map.of(
                "SUPABASE_DB_PASSWORD", "secret-local", "ASSURANCE_HBM2DDL", "create-drop")));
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
