package j2e_assurance.service.assistant;

import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

/**
 * Sélectionne l'assistant réel lorsque sa clé est configurée et conserve un
 * mode de démonstration fonctionnel dans les autres environnements.
 */
public final class AssistantServiceFactory {
    static final String MODELE_PAR_DEFAUT = "openai/gpt-oss-20b";

    private AssistantServiceFactory() {
    }

    public static Selection selectionner() {
        return selectionner(System.getenv(), AssistantServiceGroq::new);
    }

    static Selection selectionner(
            Map<String, String> environnement,
            BiFunction<String, String, AssistantService> fabriqueGroq
    ) {
        Objects.requireNonNull(environnement, "L'environnement est obligatoire.");
        Objects.requireNonNull(fabriqueGroq, "La fabrique Groq est obligatoire.");

        String apiKey = valeurNettoyee(environnement.get("GROQ_API_KEY"));
        if (apiKey == null) {
            return new Selection(new AssistantServiceSimule(), false, null);
        }

        String modele = valeurNettoyee(environnement.get("GROQ_MODEL"));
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

    public record Selection(AssistantService service, boolean iaActive, String modele) {
        public Selection {
            Objects.requireNonNull(service, "Le service assistant est obligatoire.");
        }
    }
}
