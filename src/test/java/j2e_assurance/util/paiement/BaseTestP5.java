package j2e_assurance.util.paiement;

import j2e_assurance.persistence.BaseDeTest;
import jakarta.persistence.EntityManagerFactory;

/**
 * Ouvre la base des tests P5 en déléguant à la classe de base commune {@link BaseDeTest} :
 * variables {@code ASSURANCE_TESTS_BASE_*}, avec repli sur {@code P5_TESTS_BASE_URL},
 * {@code P5_TESTS_BASE_UTILISATEUR} et {@code P5_TESTS_BASE_MOT_DE_PASSE} (une base PostgreSQL
 * locale, jamais Supabase).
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
        return BaseDeTest.ouvrirFabrique();
    }
}
