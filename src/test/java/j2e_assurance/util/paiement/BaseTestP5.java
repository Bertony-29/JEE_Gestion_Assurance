package j2e_assurance.util.paiement;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;

/**
 * Ouvre la base des tests P5 : l'unité de persistance du groupe ({@code connexionSupabase}), dont
 * l'adresse, l'utilisateur et le mot de passe sont remplacés par ceux des variables
 * {@code P5_TESTS_BASE_URL}, {@code P5_TESTS_BASE_UTILISATEUR} et {@code P5_TESTS_BASE_MOT_DE_PASSE}
 * (une base PostgreSQL locale, jamais Supabase).
 *
 * Les tests qui l'utilisent portent
 * {@code @EnabledIfEnvironmentVariable(named = "P5_TESTS_BASE_URL", matches = ".+")} :
 * sans cette variable, ils sont ignorés.
 */
public final class BaseTestP5 {

    private BaseTestP5() {
    }

    /**
     * Crée une fabrique d'EntityManager branchée sur la base de test. À fermer en fin de classe.
     *
     * @return la fabrique, prête à l'emploi
     */
    public static EntityManagerFactory ouvrir() {
        Map<String, Object> proprietes = new HashMap<>();
        proprietes.put("jakarta.persistence.jdbc.url", System.getenv("P5_TESTS_BASE_URL"));
        proprietes.put("jakarta.persistence.jdbc.user", System.getenv("P5_TESTS_BASE_UTILISATEUR"));
        proprietes.put("jakarta.persistence.jdbc.password", System.getenv("P5_TESTS_BASE_MOT_DE_PASSE"));
        return Persistence.createEntityManagerFactory("connexionSupabase", proprietes);
    }
}
