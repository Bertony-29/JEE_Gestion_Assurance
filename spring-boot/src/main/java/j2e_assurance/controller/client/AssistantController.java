package j2e_assurance.controller.client;

import j2e_assurance.dto.assistant.QuestionAssistant;
import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.MessageConversation;
import j2e_assurance.repository.assistant.ContexteClientRepository;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.assistant.AssistantIndisponibleException;
import j2e_assurance.service.assistant.AssistantService;
import j2e_assurance.service.assistant.AssistantServiceFactory;
import j2e_assurance.service.assistant.AssistantServiceSimule;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Assistant du client : affiche la conversation et traite les questions.
 * La question est validée côté serveur ; les données du client connecté (identifiant pris dans la
 * session) sont jointes à chaque appel. En cas de panne ou de délai de l'API, la réponse vient de
 * l'assistant simulé. L'historique, borné, est gardé en session. Le jeton anti-falsification des formulaires
 * est contrôlé par la chaîne de sécurité, commune à toute l'application. Remplace {@code AssistantServlet}.
 */
@Controller
@RequestMapping("/espace-client/assistant")
public class AssistantController {

    private static final Logger JOURNAL = LoggerFactory.getLogger(AssistantController.class);
    private static final String HISTORIQUE_SESSION = "historiqueAssistant";
    private static final String AVERTISSEMENT_SESSION = "avertissementAssistant";
    private static final String VUE = "client/assistant";
    private static final String REDIRECTION = "redirect:/espace-client/assistant";
    /** Nombre maximal de messages gardés dans l'historique (questions et réponses). */
    static final int NOMBRE_MAX_MESSAGES = 20;
    private static final int NOMBRE_MAX_REQUETES_PAR_MINUTE = 12;
    private static final long FENETRE_REQUETES_MS = 60_000L;
    private static final int STATUT_TROP_DE_REQUETES = 429;
    /**
     * Heures des dernières questions de chaque client, rangées par identifiant d'utilisateur dans la mémoire
     * de l'application : se reconnecter ou ouvrir plusieurs sessions ne remet pas la limite à zéro.
     */
    private static final Map<Long, Deque<Long>> REQUETES_PAR_UTILISATEUR = new ConcurrentHashMap<>();

    private final ContexteClientRepository contextes;
    private final AssistantService serviceSecours = new AssistantServiceSimule();
    private final AssistantService assistantService;
    private final boolean iaActive;

    /**
     * @param selection assistant retenu au démarrage (API si la clé est configurée, sinon simulé)
     * @param contextes lecture des données du client jointes à chaque question
     */
    public AssistantController(AssistantServiceFactory.Selection selection, ContexteClientRepository contextes) {
        this.assistantService = selection.service();
        this.iaActive = selection.iaActive();
        this.contextes = contextes;
    }

    /**
     * Affiche la conversation.
     *
     * @param moi     utilisateur connecté
     * @param session session HTTP (historique et avertissement)
     * @param model   modèle de la vue
     * @return la vue {@code client/assistant}
     */
    @GetMapping
    public String afficher(@AuthenticationPrincipal UtilisateurConnecte moi, HttpSession session, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        return afficher(session, model, null, null);
    }

    /**
     * Traite une question ou l'effacement de la conversation, puis redirige.
     *
     * @param moi      utilisateur connecté
     * @param action   {@code effacer} pour vider la conversation
     * @param question question posée
     * @param session  session HTTP (historique et avertissement)
     * @param response réponse (400 si la question est refusée, 429 si la limite de débit est atteinte)
     * @param model    modèle de la vue
     * @return la redirection vers la conversation, ou la vue avec le message d'erreur
     */
    @PostMapping
    public String traiter(@AuthenticationPrincipal UtilisateurConnecte moi,
                          @RequestParam(required = false) String action,
                          @RequestParam(required = false) String question,
                          HttpSession session, HttpServletResponse response, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);

        if ("effacer".equals(action)) {
            session.removeAttribute(HISTORIQUE_SESSION);
            session.removeAttribute(AVERTISSEMENT_SESSION);
            return REDIRECTION;
        }

        String saisie = QuestionAssistant.nettoyer(question);
        String erreur = QuestionAssistant.erreur(saisie);
        if (erreur != null) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return afficher(session, model, erreur, saisie);
        }
        if (!requeteAutorisee(moi.id(), System.currentTimeMillis())) {
            response.setStatus(STATUT_TROP_DE_REQUETES);
            return afficher(session, model,
                    "Trop de questions ont été envoyées. Patientez une minute avant de réessayer.", saisie);
        }

        ContexteClient contexte = contextes.charger(moi.id());
        String reponse;
        session.removeAttribute(AVERTISSEMENT_SESSION);
        try {
            reponse = assistantService.repondre(saisie, contexte);
        } catch (RuntimeException exception) {
            // Seuls les noms de classe sont journalisés : jamais la clé ni le message brut de l'API.
            Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
            JOURNAL.warn("Échec de l'appel à l'API de l'assistant : réponse locale utilisée ({}, {}).",
                    exception.getClass().getSimpleName(), cause.getClass().getSimpleName());
            reponse = serviceSecours.repondre(saisie, contexte);
            session.setAttribute(AVERTISSEMENT_SESSION,
                    exception instanceof AssistantIndisponibleException
                            ? exception.getMessage() + " Une réponse locale a été utilisée."
                            : "Le service distant est temporairement indisponible : une réponse locale a été utilisée.");
        }

        List<MessageConversation> historique = obtenirHistorique(session);
        synchronized (historique) {
            historique.add(new MessageConversation(MessageConversation.Auteur.CLIENT, saisie));
            historique.add(new MessageConversation(MessageConversation.Auteur.ASSISTANT, reponse));
            while (historique.size() > NOMBRE_MAX_MESSAGES) {
                historique.remove(0);
            }
        }
        return REDIRECTION;
    }

    /**
     * Adresses inconnues sous l'assistant : 404, comme avant. Limité à {@code /espace-client/assistant} :
     * les autres adresses de l'espace client appartiennent à leurs propres contrôleurs.
     */
    @RequestMapping(value = "/**", method = {RequestMethod.GET, RequestMethod.POST})
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    /** Ferme le client de l'API s'il en a un. */
    @PreDestroy
    void fermer() {
        if (assistantService instanceof AutoCloseable serviceFermable) {
            try {
                serviceFermable.close();
            } catch (Exception exception) {
                JOURNAL.warn("Erreur lors de la fermeture du service assistant.", exception);
            }
        }
    }

    private String afficher(HttpSession session, Model model, String erreur, String questionSaisie) {
        model.addAttribute("pageTitle", "Assistant assurance");
        model.addAttribute("activePage", "assistant");
        model.addAttribute("historique", copieHistorique(session));
        model.addAttribute("erreurAssistant", erreur);
        model.addAttribute("questionSaisie", questionSaisie);
        model.addAttribute("avertissementAssistant", session.getAttribute(AVERTISSEMENT_SESSION));
        model.addAttribute("assistantIaActive", iaActive);
        model.addAttribute("longueurMax", QuestionAssistant.LONGUEUR_MAX);
        session.removeAttribute(AVERTISSEMENT_SESSION);
        return VUE;
    }

    @SuppressWarnings("unchecked")
    private static List<MessageConversation> obtenirHistorique(HttpSession session) {
        Object valeur = session.getAttribute(HISTORIQUE_SESSION);
        if (valeur instanceof List<?>) {
            return (List<MessageConversation>) valeur;
        }
        List<MessageConversation> historique = new ArrayList<>();
        session.setAttribute(HISTORIQUE_SESSION, historique);
        return historique;
    }

    private static List<MessageConversation> copieHistorique(HttpSession session) {
        List<MessageConversation> historique = obtenirHistorique(session);
        synchronized (historique) {
            return List.copyOf(historique);
        }
    }

    /**
     * Compte une question du client dans la fenêtre glissante d'une minute.
     *
     * @param utilisateurId identifiant du client connecté
     * @param maintenant    heure de la question, en millisecondes
     * @return vrai si la question est acceptée, faux si la limite par minute est atteinte
     */
    static boolean requeteAutorisee(Long utilisateurId, long maintenant) {
        Deque<Long> requetes = REQUETES_PAR_UTILISATEUR.computeIfAbsent(utilisateurId, id -> new ArrayDeque<>());
        synchronized (requetes) {
            while (!requetes.isEmpty() && maintenant - requetes.peekFirst() >= FENETRE_REQUETES_MS) {
                requetes.removeFirst();
            }
            if (requetes.size() >= NOMBRE_MAX_REQUETES_PAR_MINUTE) {
                return false;
            }
            requetes.addLast(maintenant);
            return true;
        }
    }
}
