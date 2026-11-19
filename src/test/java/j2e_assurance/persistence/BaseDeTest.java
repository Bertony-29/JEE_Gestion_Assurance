package j2e_assurance.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.util.Map;

/**
 * Classe de base commune des tests avec base de données (PostgreSQL locale, jamais Supabase).
 *
 * La base est donnée par {@code ASSURANCE_TESTS_BASE_URL}, {@code ASSURANCE_TESTS_BASE_UTILISATEUR} et
 * {@code ASSURANCE_TESTS_BASE_MOT_DE_PASSE}, avec repli sur {@code P5_TESTS_BASE_*}. Sans adresse définie,
 * les classes qui héritent de celle-ci sont ignorées (aucune méthode de cycle de vie n'est exécutée).
 * Une adresse qui ne vise pas {@code localhost} ou {@code 127.0.0.1} est refusée.
 *
 * Avant les tests d'une classe, {@link JpaManager} est ouvert sur la base de test avec
 * {@code hibernate.hbm2ddl.auto=validate} : le code qui passe par {@code JPAUtil} l'utilise donc aussi.
 * Une sous-classe obtient un EntityManager par {@link #nouvelEntityManager()} et le ferme elle-même.
 */
@ExtendWith(BaseDeTest.SiBaseDeTest.class)
public abstract class BaseDeTest {

    /** Variable : adresse JDBC de la base de test. */
    public static final String VAR_URL = "ASSURANCE_TESTS_BASE_URL";
    /** Variable : utilisateur de la base de test. */
    public static final String VAR_UTILISATEUR = "ASSURANCE_TESTS_BASE_UTILISATEUR";
    /** Variable : mot de passe de la base de test. */
    public static final String VAR_MOT_DE_PASSE = "ASSURANCE_TESTS_BASE_MOT_DE_PASSE";
    /** Variable de repli (tests P5) : adresse JDBC. */
    public static final String VAR_URL_P5 = "P5_TESTS_BASE_URL";
    /** Variable de repli (tests P5) : utilisateur. */
    public static final String VAR_UTILISATEUR_P5 = "P5_TESTS_BASE_UTILISATEUR";
    /** Variable de repli (tests P5) : mot de passe. */
    public static final String VAR_MOT_DE_PASSE_P5 = "P5_TESTS_BASE_MOT_DE_PASSE";

    /** Ouvre JpaManager sur la base de test avant les tests de la classe. */
    @BeforeAll
    protected static void ouvrirBaseDeTest() {
        JpaManager.fermer();
        JpaManager.initialiser(configuration(System.getenv()));
    }

    /** Ferme JpaManager après les tests de la classe. */
    @AfterAll
    protected static void fermerBaseDeTest() {
        JpaManager.fermer();
    }

    /**
     * EntityManager neuf sur la base de test, à fermer par l'appelant.
     *
     * @return l'EntityManager
     */
    protected static EntityManager nouvelEntityManager() {
        return JpaManager.creerEntityManager();
    }

    /**
     * Indique si une base de test est configurée (adresse définie).
     *
     * @return vrai si {@code ASSURANCE_TESTS_BASE_URL} ou {@code P5_TESTS_BASE_URL} est définie
     */
    public static boolean estConfiguree() {
        return estConfiguree(System.getenv());
    }

    /**
     * Fabrique d'EntityManager indépendante, branchée sur la base de test (validate).
     * Pour le code qui reçoit une fabrique (DAO de P5) ; à fermer par l'appelant.
     *
     * @return la fabrique
     */
    public static EntityManagerFactory ouvrirFabrique() {
        return Persistence.createEntityManagerFactory(JpaManager.PERSISTENCE_UNIT,
                configuration(System.getenv()).proprietesJpa());
    }

    /**
     * Indique si un jeu de variables donne une adresse de base de test.
     *
     * @param environnement variables (nom vers valeur)
     * @return vrai si une adresse est définie
     */
    static boolean estConfiguree(Map<String, String> environnement) {
        return lire(environnement, VAR_URL, VAR_URL_P5) != null;
    }

    /**
     * Configuration de la base de test lue dans un jeu de variables (variables
     * {@code ASSURANCE_TESTS_BASE_*}, sinon {@code P5_TESTS_BASE_*}), en mode {@code validate}.
     *
     * @param environnement variables (nom vers valeur)
     * @return la configuration
     * @throws IllegalStateException si l'adresse manque ou ne vise pas une base locale
     */
    static DatabaseConfig configuration(Map<String, String> environnement) {
        String url = lire(environnement, VAR_URL, VAR_URL_P5);
        if (url == null) {
            throw new IllegalStateException("Aucune base de test : définir " + VAR_URL + ".");
        }
        if (!url.startsWith("jdbc:postgresql://localhost:") && !url.startsWith("jdbc:postgresql://localhost/")
                && !url.startsWith("jdbc:postgresql://127.0.0.1:")
                && !url.startsWith("jdbc:postgresql://127.0.0.1/")) {
            throw new IllegalStateException("La base de test doit être locale (localhost ou 127.0.0.1).");
        }
        return DatabaseConfig.explicite(url,
                lire(environnement, VAR_UTILISATEUR, VAR_UTILISATEUR_P5),
                lire(environnement, VAR_MOT_DE_PASSE, VAR_MOT_DE_PASSE_P5),
                "validate");
    }

    private static String lire(Map<String, String> environnement, String nom, String repli) {
        String valeur = environnement.get(nom);
        if (valeur == null || valeur.isBlank()) {
            valeur = environnement.get(repli);
        }
        return valeur == null || valeur.isBlank() ? null : valeur;
    }

    /** Condition JUnit : la classe de test ne s'exécute que si une base de test est configurée. */
    static final class SiBaseDeTest implements ExecutionCondition {
        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext contexte) {
            return estConfiguree()
                    ? ConditionEvaluationResult.enabled("Base de test configurée.")
                    : ConditionEvaluationResult.disabled(VAR_URL + " absente : test avec base ignoré.");
        }
    }
}
