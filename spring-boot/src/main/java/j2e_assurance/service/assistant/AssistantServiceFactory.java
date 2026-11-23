package j2e_assurance.service.assistant;

import j2e_assurance.config.ProprietesAssurance;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

/**
 * Sélectionne l'assistant réel lorsque sa clé est configurée et conserve un
 * mode de démonstration fonctionnel dans les autres environnements.
 * La clé et le modèle viennent des propriétés {@code assurance.groq.cle} et {@code assurance.groq.modele}
 * (variables d'environnement {@code GROQ_API_KEY} et {@code GROQ_MODEL}), jamais d'une lecture directe de l'environnement.
 */
public final class AssistantServiceFactory {
    static final String MODELE_PAR_DEFAUT = "openai/gpt-oss-20b";
    /** Nom de la propriété qui porte la clé d'API. */
    static final String PROPRIETE_CLE = "assurance.groq.cle";
    /** Nom de la propriété qui porte le modèle demandé. */
    static final String PROPRIETE_MODELE = "assurance.groq.modele";

    private AssistantServiceFactory() {
    }

    /**
     * Choisit l'assistant d'après les propriétés de l'application.
     *
     * @param groq propriétés {@code assurance.groq.*} (clé vide : assistant simulé)
     * @return l'assistant retenu, son mode et son modèle
     */
    public static Selection selectionner(ProprietesAssurance.Groq groq) {
        Objects.requireNonNull(groq, "Les propriétés de l'assistant sont obligatoires.");
        Map<String, String> proprietes = new HashMap<>();
        proprietes.put(PROPRIETE_CLE, groq.cle());
        proprietes.put(PROPRIETE_MODELE, groq.modele());
        return selectionner(proprietes, AssistantServiceGroq::new);
    }

    static Selection selectionner(
            Map<String, String> proprietes,
            BiFunction<String, String, AssistantService> fabriqueGroq
    ) {
        Objects.requireNonNull(proprietes, "Les propriétés sont obligatoires.");
        Objects.requireNonNull(fabriqueGroq, "La fabrique Groq est obligatoire.");

        String apiKey = valeurNettoyee(proprietes.get(PROPRIETE_CLE));
        if (apiKey == null) {
            return new Selection(new AssistantServiceSimule(), false, null);
        }

        String modele = valeurNettoyee(proprietes.get(PROPRIETE_MODELE));
        if (modele == null) {
            modele = MODELE_PAR_DEFAUT;
        }
        return new Selection(fabriqueGroq.apply(apiKey, modele), true, modele);
    }

    private static String valeurNettoyee(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        return valeur.trim();
    }

    /**
     * Assistant retenu.
     *
     * @param service  l'assistant (simulé ou distant)
     * @param iaActive vrai si l'API distante est utilisée
     * @param modele   modèle demandé à l'API, ou null en mode simulé
     */
    public record Selection(AssistantService service, boolean iaActive, String modele) {
        public Selection {
            Objects.requireNonNull(service, "Le service assistant est obligatoire.");
        }
    }
}
