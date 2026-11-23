package j2e_assurance.config;

import j2e_assurance.service.assistant.AssistantServiceFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Choix du mode de l'assistant au démarrage : appel à l'API Groq si une clé est configurée
 * ({@code assurance.groq.cle}), sinon assistant simulé. Remplace {@code init()} de {@code AssistantServlet}.
 * Seul le mode et le modèle sont journalisés, jamais la clé.
 */
@Configuration
public class AssistantConfig {

    private static final Logger JOURNAL = LoggerFactory.getLogger(AssistantConfig.class);

    /**
     * Assistant retenu, partagé par toutes les sessions.
     *
     * @param proprietes propriétés de l'application ({@code assurance.groq.*})
     * @return l'assistant, son mode et son modèle
     */
    @Bean
    public AssistantServiceFactory.Selection selectionAssistant(ProprietesAssurance proprietes) {
        AssistantServiceFactory.Selection selection = AssistantServiceFactory.selectionner(proprietes.groq());
        String mode = selection.iaActive() ? "API (" + selection.modele() + ")" : "simulé";
        JOURNAL.info("Assistant assurance initialisé en mode {}.", mode);
        return selection;
    }
}
