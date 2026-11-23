package j2e_assurance.support;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Condition JUnit des tests qui ont besoin d'une base PostgreSQL <strong>locale</strong> (jamais Supabase).
 *
 * <p>La base est donnée par {@code ASSURANCE_TESTS_BASE_URL} (repli {@code P5_TESTS_BASE_URL}), que
 * {@code application-test.properties} recopie dans {@code spring.datasource.*}. Sans adresse, la classe de test est
 * ignorée. Une adresse qui ne commence pas par {@code jdbc:postgresql://localhost} ou
 * {@code jdbc:postgresql://127.0.0.1} fait échouer la classe immédiatement, avant toute connexion.</p>
 *
 * <p>S'utilise par l'annotation {@link BaseLocale}.</p>
 */
public class BaseLocaleRequise implements ExecutionCondition {

    /** Variable : adresse JDBC de la base de test. */
    public static final String VAR_URL = "ASSURANCE_TESTS_BASE_URL";
    /** Variable de repli : adresse JDBC de la base de test des paiements. */
    public static final String VAR_URL_P5 = "P5_TESTS_BASE_URL";

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext contexte) {
        String url = adresse(System.getenv(VAR_URL), System.getenv(VAR_URL_P5));
        if (url == null) {
            return ConditionEvaluationResult.disabled(VAR_URL + " absente : test avec base ignoré.");
        }
        verifierLocale(url);
        return ConditionEvaluationResult.enabled("Base de test locale configurée.");
    }

    /**
     * Choisit l'adresse de la base de test.
     *
     * @param principale valeur de {@code ASSURANCE_TESTS_BASE_URL}, ou {@code null}
     * @param repli      valeur de {@code P5_TESTS_BASE_URL}, ou {@code null}
     * @return la première valeur non vide, ou {@code null}
     */
    static String adresse(String principale, String repli) {
        if (principale != null && !principale.isBlank()) {
            return principale;
        }
        return repli == null || repli.isBlank() ? null : repli;
    }

    /**
     * Refuse une adresse qui ne vise pas la machine locale.
     *
     * @param url adresse JDBC
     * @throws IllegalStateException si l'adresse ne commence pas par {@code jdbc:postgresql://localhost} ou
     *                               {@code jdbc:postgresql://127.0.0.1}
     */
    static void verifierLocale(String url) {
        if (!url.startsWith("jdbc:postgresql://localhost") && !url.startsWith("jdbc:postgresql://127.0.0.1")) {
            throw new IllegalStateException("La base de test doit être locale (localhost ou 127.0.0.1).");
        }
    }
}
