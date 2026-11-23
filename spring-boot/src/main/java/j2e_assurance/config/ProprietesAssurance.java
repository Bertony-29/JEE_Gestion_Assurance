package j2e_assurance.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Propriétés propres à l'application (préfixe {@code assurance} de {@code application.properties}), vérifiées au
 * démarrage. Elles remplacent les lectures directes de variables de la version J2EE ; les variables
 * d'environnement gardent leur nom ({@code ASSURANCE_DOSSIER_PIECES}, {@code GROQ_API_KEY}, {@code GROQ_MODEL}).
 *
 * @param pieces  dépôt des pièces justificatives
 * @param groq    assistant de l'espace client
 * @param retards passage automatique des échéances en retard
 */
@Validated
@ConfigurationProperties(prefix = "assurance")
public record ProprietesAssurance(@NotNull @Valid Pieces pieces, @NotNull @Valid Groq groq,
                                  @NotNull @Valid Retards retards) {

    /**
     * @param dossier dossier où sont rangées les pièces déposées
     */
    public record Pieces(@NotBlank String dossier) {
    }

    /**
     * @param cle    clé de l'API Groq ; vide : assistant simulé
     * @param modele modèle demandé à Groq ; vide (variable {@code GROQ_MODEL} posée sans valeur) : modèle par défaut
     *               de {@code AssistantServiceFactory}, comme la version J2EE
     */
    public record Groq(String cle, String modele) {
    }

    /**
     * @param actif {@code false} dans les tests : aucune tâche planifiée ne touche la base
     */
    public record Retards(boolean actif) {
    }
}
