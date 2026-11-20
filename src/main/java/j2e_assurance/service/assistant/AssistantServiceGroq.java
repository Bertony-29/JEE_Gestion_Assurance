package j2e_assurance.service.assistant;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.models.Reasoning;
import com.openai.models.ReasoningEffort;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponseCreateParams;

import j2e_assurance.model.assistant.ContexteClient;

import java.time.Duration;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Implémentation de l'assistant basée sur l'API Responses compatible de Groq. Les données du client
 * sont jointes à chaque appel ; la clé d'API reste dans le serveur (variable d'environnement).
 */
public final class AssistantServiceGroq implements AssistantService, AutoCloseable {
    private static final String GROQ_BASE_URL = "https://api.groq.com/openai/v1";
    /**
     * Deux appels au plus (un seul nouvel essai, et seulement si la réponse est vide), sans nouvel essai
     * automatique du client HTTP : la requête du client attend au plus 2 x 8 s = 16 s.
     */
    static final int NOMBRE_MAX_TENTATIVES_REPONSE_VIDE = 2;
    /** Délai total d'un appel (connexion, envoi et lecture compris). */
    static final Duration DELAI_PAR_APPEL = Duration.ofSeconds(8);
    private static final String INSTRUCTIONS = """
            Tu es l'assistant d'une application française de gestion d'assurance.
            Réponds en français, de façon claire, concise et pédagogique.
            Réponds uniquement en texte brut : aucun Markdown, aucun tableau, aucun titre et aucun bloc de code.
            Limite chaque réponse à 120 mots et termine toujours la dernière phrase.
            Tu peux expliquer les contrats, garanties, sinistres et paiements d'assurance.
            N'invente jamais de contrat, garantie, montant, date, sinistre ou donnée personnelle.
            Les données du compte du client te sont fournies avant sa question : appuie-toi uniquement
            sur elles pour parler de ses contrats, garanties, sinistres et paiements. Si une information
            n'y figure pas, dis-le et indique la rubrique de l'espace client où la consulter.
            Pour déclarer un sinistre, le client passe par la rubrique « Mes sinistres ».
            Ne présente pas ta réponse comme un conseil juridique définitif.
            """;

    private final String modele;
    private final ReponsesGateway gateway;
    private final Runnable fermeture;

    public AssistantServiceGroq(String apiKey, String modele) {
        this(creerClient(apiKey), verifierModele(modele));
    }

    private AssistantServiceGroq(OpenAIClient client, String modele) {
        this(modele, question -> appelerApi(client, modele, question), client::close);
    }

    AssistantServiceGroq(String modele, ReponsesGateway gateway) {
        this(verifierModele(modele), gateway, () -> { });
    }

    private AssistantServiceGroq(String modele, ReponsesGateway gateway, Runnable fermeture) {
        this.modele = modele;
        this.gateway = Objects.requireNonNull(gateway, "Le client Groq est obligatoire.");
        this.fermeture = Objects.requireNonNull(fermeture, "La fermeture est obligatoire.");
    }

    @Override
    public String repondre(String question, ContexteClient contexte) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("La question ne peut pas être vide.");
        }

        String entree = construireEntree(question.trim(), contexte);
        for (int tentative = 0; tentative < NOMBRE_MAX_TENTATIVES_REPONSE_VIDE; tentative++) {
            String reponse = appelerPasserelle(entree);
            if (reponse != null && !reponse.isBlank()) {
                return nettoyerReponse(reponse);
            }
        }
        throw AssistantIndisponibleException.reponseVide();
    }

    /**
     * Fait un appel à l'API ; toute panne devient une {@link AssistantIndisponibleException} classée.
     *
     * @param entree texte de l'appel
     * @return le texte renvoyé (peut être vide)
     */
    private String appelerPasserelle(String entree) {
        try {
            return gateway.generer(entree);
        } catch (RuntimeException exception) {
            throw AssistantIndisponibleException.depuis(exception);
        }
    }

    @Override
    public void close() {
        fermeture.run();
    }

    String getModele() {
        return modele;
    }

    /**
     * Construit le texte envoyé à l'API : les données du client puis sa question.
     *
     * @param question question nettoyée
     * @param contexte données du client (peut être null)
     * @return le texte de l'appel
     */
    static String construireEntree(String question, ContexteClient contexte) {
        return "Données du client :\n" + ContexteTexte.decrire(contexte) + "\nQuestion du client : " + question;
    }

    static String nettoyerReponse(String reponse) {
        return reponse
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replace("**", "")
                .replace("`", "")
                .trim();
    }

    private static OpenAIClient creerClient(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("La clé API Groq est obligatoire.");
        }

        return OpenAIOkHttpClient.builder()
                .apiKey(apiKey.trim())
                .baseUrl(GROQ_BASE_URL)
                .timeout(DELAI_PAR_APPEL)
                .maxRetries(0)
                .build();
    }

    private static String verifierModele(String modele) {
        if (modele == null || modele.isBlank()) {
            throw new IllegalArgumentException("Le modèle Groq est obligatoire.");
        }
        return modele.trim();
    }

    private static String appelerApi(OpenAIClient client, String modele, String entree) {
        ResponseCreateParams parametres = ResponseCreateParams.builder()
                .model(modele)
                .instructions(INSTRUCTIONS)
                .input(entree)
                .reasoning(Reasoning.builder()
                        .effort(ReasoningEffort.LOW)
                        .build())
                .maxOutputTokens(600)
                .build();

        Response reponse = client.responses().create(parametres);
        return reponse.output().stream()
                .flatMap(element -> element.message().stream())
                .flatMap(message -> message.content().stream())
                .flatMap(contenu -> contenu.outputText().stream())
                .map(texte -> texte.text())
                .collect(Collectors.joining("\n"));
    }

    @FunctionalInterface
    interface ReponsesGateway {
        String generer(String entree);
    }
}
