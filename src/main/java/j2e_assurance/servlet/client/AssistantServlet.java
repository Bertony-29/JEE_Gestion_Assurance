package j2e_assurance.servlet.client;

import j2e_assurance.dao.assistant.ContexteClientDAO;
import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.MessageConversation;
import j2e_assurance.service.assistant.AssistantService;
import j2e_assurance.service.assistant.AssistantServiceFactory;
import j2e_assurance.service.assistant.AssistantServiceSimule;
import j2e_assurance.service.assistant.QuestionAssistant;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Assistant du client : affiche la conversation et traite les questions.
 * La question est validée côté serveur ; les données du client connecté (identifiant pris dans la
 * session) sont jointes à chaque appel. En cas de panne ou de délai de l'API, la réponse vient de
 * l'assistant simulé. L'historique, borné, est gardé en session.
 */
@WebServlet("/espace-client/assistant")
public class AssistantServlet extends HttpServlet {
    private static final String HISTORIQUE_SESSION = "historiqueAssistant";
    private static final String AVERTISSEMENT_SESSION = "avertissementAssistant";
    private static final String CSRF_SESSION = "csrfAssistant";
    private static final String VUE = "/WEB-INF/views/client/assistant.jsp";
    /** Nombre maximal de messages gardés dans l'historique (questions et réponses). */
    static final int NOMBRE_MAX_MESSAGES = 20;
    private static final int NOMBRE_MAX_REQUETES_PAR_MINUTE = 12;
    private static final long FENETRE_REQUETES_MS = 60_000L;
    private static final int STATUT_TROP_DE_REQUETES = 429;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    /**
     * Heures des dernières questions de chaque client, rangées par identifiant d'utilisateur dans la mémoire
     * de l'application : se reconnecter ou ouvrir plusieurs sessions ne remet pas la limite à zéro.
     */
    private static final Map<Long, Deque<Long>> REQUETES_PAR_UTILISATEUR = new ConcurrentHashMap<>();

    private final ContexteClientDAO contexteDAO = new ContexteClientDAO();
    private final AssistantService serviceSecours = new AssistantServiceSimule();
    private AssistantService assistantService;
    private boolean iaActive;

    /** Choisit le mode de l'assistant (API si la clé est configurée, sinon simulé). */
    @Override
    public void init() {
        AssistantServiceFactory.Selection selection = AssistantServiceFactory.selectionner();
        assistantService = selection.service();
        iaActive = selection.iaActive();
        String mode = iaActive ? "API (" + selection.modele() + ")" : "simulé";
        getServletContext().log("Assistant assurance initialisé en mode " + mode + ".");
    }

    /**
     * Affiche la conversation.
     *
     * @param request  requête
     * @param response réponse
     * @throws ServletException erreur de la vue
     * @throws IOException      erreur d'écriture
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response, SessionUtil.CLIENT)) {
            return;
        }
        afficher(request, response, null, null);
    }

    /**
     * Traite une question ou l'effacement de la conversation, puis redirige.
     *
     * @param request  requête
     * @param response réponse
     * @throws ServletException erreur de la vue
     * @throws IOException      erreur d'écriture
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response, SessionUtil.CLIENT)) {
            return;
        }
        HttpSession session = request.getSession();
        if (!jetonCsrfValide(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "La session du formulaire a expiré. Rechargez la page.");
            return;
        }

        if ("effacer".equals(request.getParameter("action"))) {
            session.removeAttribute(HISTORIQUE_SESSION);
            session.removeAttribute(AVERTISSEMENT_SESSION);
            response.sendRedirect(request.getContextPath() + "/espace-client/assistant");
            return;
        }

        String question = QuestionAssistant.nettoyer(request.getParameter("question"));
        String erreur = QuestionAssistant.erreur(question);
        if (erreur != null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            afficher(request, response, erreur, question);
            return;
        }
        if (!requeteAutorisee(SessionUtil.utilisateurId(request), System.currentTimeMillis())) {
            response.setStatus(STATUT_TROP_DE_REQUETES);
            afficher(request, response,
                    "Trop de questions ont été envoyées. Patientez une minute avant de réessayer.", question);
            return;
        }

        ContexteClient contexte = contexteDAO.charger(SessionUtil.utilisateurId(request));
        String reponse;
        session.removeAttribute(AVERTISSEMENT_SESSION);
        try {
            reponse = assistantService.repondre(question, contexte);
        } catch (RuntimeException exception) {
            // Seuls les noms de classe sont journalisés : jamais la clé ni le message brut de l'API.
            Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
            getServletContext().log("Échec de l'appel à l'API de l'assistant : réponse locale utilisée ("
                    + exception.getClass().getSimpleName() + ", " + cause.getClass().getSimpleName() + ").");
            reponse = serviceSecours.repondre(question, contexte);
            session.setAttribute(AVERTISSEMENT_SESSION,
                    exception instanceof j2e_assurance.service.assistant.AssistantIndisponibleException
                            ? exception.getMessage() + " Une réponse locale a été utilisée."
                            : "Le service distant est temporairement indisponible : une réponse locale a été utilisée.");
        }

        List<MessageConversation> historique = obtenirHistorique(session);
        synchronized (historique) {
            historique.add(new MessageConversation(MessageConversation.Auteur.CLIENT, question));
            historique.add(new MessageConversation(MessageConversation.Auteur.ASSISTANT, reponse));
            while (historique.size() > NOMBRE_MAX_MESSAGES) {
                historique.remove(0);
            }
        }
        response.sendRedirect(request.getContextPath() + "/espace-client/assistant");
    }

    /** Ferme le client de l'API s'il en a un. */
    @Override
    public void destroy() {
        if (assistantService instanceof AutoCloseable serviceFermable) {
            try {
                serviceFermable.close();
            } catch (Exception exception) {
                getServletContext().log("Erreur lors de la fermeture du service assistant.", exception);
            }
        }
    }

    private void afficher(HttpServletRequest request, HttpServletResponse response, String erreur,
                          String questionSaisie) throws ServletException, IOException {
        HttpSession session = request.getSession();
        request.setAttribute("pageTitle", "Assistant assurance");
        request.setAttribute("activePage", "assistant");
        request.setAttribute("historique", copieHistorique(session));
        request.setAttribute("erreurAssistant", erreur);
        request.setAttribute("questionSaisie", questionSaisie);
        request.setAttribute("avertissementAssistant", session.getAttribute(AVERTISSEMENT_SESSION));
        request.setAttribute("assistantIaActive", iaActive);
        request.setAttribute("longueurMax", QuestionAssistant.LONGUEUR_MAX);
        request.setAttribute("csrfToken", obtenirJetonCsrf(session));
        session.removeAttribute(AVERTISSEMENT_SESSION);
        request.getRequestDispatcher(VUE).forward(request, response);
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

    private static String obtenirJetonCsrf(HttpSession session) {
        Object existant = session.getAttribute(CSRF_SESSION);
        if (existant instanceof String token) {
            return token;
        }
        byte[] aleatoire = new byte[32];
        SECURE_RANDOM.nextBytes(aleatoire);
        String token = HexFormat.of().formatHex(aleatoire);
        session.setAttribute(CSRF_SESSION, token);
        return token;
    }

    private static boolean jetonCsrfValide(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object attendu = session == null ? null : session.getAttribute(CSRF_SESSION);
        String fourni = request.getParameter("csrfToken");
        if (!(attendu instanceof String token) || fourni == null) {
            return false;
        }
        return MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),
                fourni.getBytes(StandardCharsets.UTF_8));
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
