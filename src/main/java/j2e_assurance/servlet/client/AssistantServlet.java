package j2e_assurance.servlet.client;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import j2e_assurance.model.assistant.MessageConversation;
import j2e_assurance.service.assistant.AssistantService;
import j2e_assurance.service.assistant.AssistantServiceFactory;
import j2e_assurance.service.assistant.AssistantServiceSimule;
import j2e_assurance.model.utilisateur.Utilisateur;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;

/**
 * Affiche l'assistant et traite les questions du client.
 */
@WebServlet("/espace-client/assistant")
public class AssistantServlet extends HttpServlet {
    private static final String HISTORIQUE_SESSION = "historiqueAssistant";
    private static final String ERREUR_SESSION = "erreurAssistant";
    private static final String AVERTISSEMENT_SESSION = "avertissementAssistant";
    private static final String CSRF_SESSION = "csrfAssistant";
    private static final String REQUETES_SESSION = "requetesAssistant";
    private static final int LONGUEUR_MAX_QUESTION = 500;
    private static final int NOMBRE_MAX_MESSAGES = 20;
    private static final int NOMBRE_MAX_REQUETES_PAR_MINUTE = 12;
    private static final long FENETRE_REQUETES_MS = 60_000L;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private AssistantService assistantService;
    private final AssistantService serviceSecours = new AssistantServiceSimule();
    private boolean iaActive;
    private String modele;

    @Override
    public void init() {
        AssistantServiceFactory.Selection selection = AssistantServiceFactory.selectionner();
        assistantService = selection.service();
        iaActive = selection.iaActive();
        modele = selection.modele();

        String mode = iaActive ? "IA (" + modele + ")" : "démonstration";
        getServletContext().log("Assistant assurance initialisé en mode " + mode + ".");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();

        request.setAttribute("pageTitle", "Assistant assurance");
        request.setAttribute("activePage", "assistant");
        preparerIdentite(request, session);
        request.setAttribute("historique", copieHistorique(session));
        request.setAttribute("erreurAssistant", session.getAttribute(ERREUR_SESSION));
        request.setAttribute("avertissementAssistant", session.getAttribute(AVERTISSEMENT_SESSION));
        request.setAttribute("assistantIaActive", iaActive);
        request.setAttribute("csrfToken", obtenirJetonCsrf(session));
        session.removeAttribute(ERREUR_SESSION);
        session.removeAttribute(AVERTISSEMENT_SESSION);

        request.getRequestDispatcher("/WEB-INF/views/client/assistant.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession();

        if (!jetonCsrfValide(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "La session du formulaire a expiré. Rechargez la page.");
            return;
        }

        if ("effacer".equals(request.getParameter("action"))) {
            session.removeAttribute(HISTORIQUE_SESSION);
            session.removeAttribute(ERREUR_SESSION);
            session.removeAttribute(AVERTISSEMENT_SESSION);
            response.sendRedirect(request.getContextPath() + "/espace-client/assistant");
            return;
        }

        String question = request.getParameter("question");
        question = question == null ? "" : question.trim();

        if (question.isEmpty()) {
            session.setAttribute(ERREUR_SESSION, "Veuillez saisir une question.");
        } else if (question.length() > LONGUEUR_MAX_QUESTION) {
            session.setAttribute(ERREUR_SESSION,
                    "La question ne doit pas dépasser " + LONGUEUR_MAX_QUESTION + " caractères.");
        } else if (!requeteAutorisee(session)) {
            session.setAttribute(ERREUR_SESSION,
                    "Trop de questions ont été envoyées. Patientez une minute avant de réessayer.");
        } else {
            List<MessageConversation> historique = obtenirHistorique(session);
            synchronized (historique) {
                historique.add(new MessageConversation(MessageConversation.Auteur.CLIENT, question));
                try {
                    historique.add(new MessageConversation(
                            MessageConversation.Auteur.ASSISTANT,
                            assistantService.repondre(question)
                    ));
                } catch (RuntimeException exception) {
                    getServletContext().log("Échec de la génération d'une réponse par l'assistant.", exception);
                    historique.add(new MessageConversation(
                            MessageConversation.Auteur.ASSISTANT,
                            serviceSecours.repondre(question)
                    ));
                    session.setAttribute(AVERTISSEMENT_SESSION,
                            "L'IA est temporairement indisponible : une réponse locale a été utilisée.");
                }
                limiterHistorique(historique);
            }
        }

        response.sendRedirect(request.getContextPath() + "/espace-client/assistant");
    }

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

    @SuppressWarnings("unchecked")
    private List<MessageConversation> obtenirHistorique(HttpSession session) {
        Object valeur = session.getAttribute(HISTORIQUE_SESSION);
        if (valeur instanceof List<?>) {
            return (List<MessageConversation>) valeur;
        }

        List<MessageConversation> historique = new ArrayList<>();
        session.setAttribute(HISTORIQUE_SESSION, historique);
        return historique;
    }

    private List<MessageConversation> copieHistorique(HttpSession session) {
        List<MessageConversation> historique = obtenirHistorique(session);
        synchronized (historique) {
            return List.copyOf(historique);
        }
    }

    private void limiterHistorique(List<MessageConversation> historique) {
        while (historique.size() > NOMBRE_MAX_MESSAGES) {
            historique.remove(0);
        }
    }

    private static void preparerIdentite(HttpServletRequest request, HttpSession session) {
        Object valeur = session.getAttribute("utilisateurConnecte");
        if (valeur instanceof Utilisateur utilisateur) {
            request.setAttribute("prenomClient", utilisateur.getPrenom());
            String role = utilisateur.getRole() == null ? "CLIENT"
                    : utilisateur.getRole().getLibelle();
            request.setAttribute("roleUtilisateur", role);
            return;
        }
        request.setAttribute("roleUtilisateur", "CLIENT");
        request.setAttribute("prenomClient", "Ryan");
    }

    private static String obtenirJetonCsrf(HttpSession session) {
        Object existant = session.getAttribute(CSRF_SESSION);
        if (existant instanceof String token) return token;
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
        if (!(attendu instanceof String token) || fourni == null) return false;
        return MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),
                fourni.getBytes(StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private static boolean requeteAutorisee(HttpSession session) {
        long maintenant = System.currentTimeMillis();
        Object valeur = session.getAttribute(REQUETES_SESSION);
        Deque<Long> requetes = valeur instanceof Deque<?>
                ? (Deque<Long>) valeur : new ArrayDeque<>();
        synchronized (requetes) {
            while (!requetes.isEmpty()
                    && maintenant - requetes.peekFirst() >= FENETRE_REQUETES_MS) {
                requetes.removeFirst();
            }
            if (requetes.size() >= NOMBRE_MAX_REQUETES_PAR_MINUTE) return false;
            requetes.addLast(maintenant);
            session.setAttribute(REQUETES_SESSION, requetes);
            return true;
        }
    }
}
