package j2e_assurance.servlet.client;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import j2e_assurance.model.assistant.MessageConversation;
import j2e_assurance.service.assistant.AssistantService;
import j2e_assurance.service.assistant.AssistantServiceSimule;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Affiche l'assistant et traite les questions du client.
 */
@WebServlet("/espace-client/assistant")
public class AssistantServlet extends HttpServlet {
    private static final String HISTORIQUE_SESSION = "historiqueAssistant";
    private static final String ERREUR_SESSION = "erreurAssistant";
    private static final int LONGUEUR_MAX_QUESTION = 500;
    private static final int NOMBRE_MAX_MESSAGES = 20;

    private final AssistantService assistantService = new AssistantServiceSimule();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();

        request.setAttribute("pageTitle", "Assistant assurance");
        request.setAttribute("activePage", "assistant");
        request.setAttribute("roleUtilisateur", "CLIENT");
        request.setAttribute("prenomClient", "Ryan");
        request.setAttribute("historique", obtenirHistorique(session));
        request.setAttribute("erreurAssistant", session.getAttribute(ERREUR_SESSION));
        session.removeAttribute(ERREUR_SESSION);

        request.getRequestDispatcher("/WEB-INF/views/client/assistant.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession();

        if ("effacer".equals(request.getParameter("action"))) {
            session.removeAttribute(HISTORIQUE_SESSION);
            session.removeAttribute(ERREUR_SESSION);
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
        } else {
            List<MessageConversation> historique = obtenirHistorique(session);
            historique.add(new MessageConversation(MessageConversation.Auteur.CLIENT, question));
            try {
                historique.add(new MessageConversation(
                        MessageConversation.Auteur.ASSISTANT,
                        assistantService.repondre(question)
                ));
            } catch (RuntimeException exception) {
                session.setAttribute(ERREUR_SESSION,
                        "L'assistant est temporairement indisponible. Veuillez réessayer.");
            }
            limiterHistorique(historique);
        }

        response.sendRedirect(request.getContextPath() + "/espace-client/assistant");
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

    private void limiterHistorique(List<MessageConversation> historique) {
        while (historique.size() > NOMBRE_MAX_MESSAGES) {
            historique.remove(0);
        }
    }
}
