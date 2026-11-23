package j2e_assurance.servlet.utilisateur;

import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.utilisateur.UtilisateurService;
import j2e_assurance.util.RequeteUtil;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Consultation des clients par l'agent : {@code GET /agent/clients?q=} (liste et recherche par nom,
 * prénom ou email) et {@code GET /agent/clients/fiche?id=} (fiche, avec le lien vers ses contrats).
 * Un identifiant qui n'est pas celui d'un client donne 404.
 */
@WebServlet(urlPatterns = {"/agent/clients", "/agent/clients/*"})
public class AgentClientsServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    static final String VUE_LISTE = "/WEB-INF/views/agent/clients.jsp";
    static final String VUE_FICHE = "/WEB-INF/views/agent/client-fiche.jsp";

    private final UtilisateurService service = new UtilisateurService();

    /**
     * Liste ou fiche selon l'adresse ; adresse inconnue : 404.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response, SessionUtil.AGENT)) {
            return;
        }
        String action = RequeteUtil.action(request);
        request.setAttribute("activePage", "clients");
        if ("/".equals(action)) {
            Map<String, String> erreurs = new LinkedHashMap<>();
            String q = ValidationUtil.texteFacultatif(request.getParameter("q"), "q", 100, erreurs);
            request.setAttribute("clients", service.rechercher(q, SessionUtil.CLIENT));
            request.setAttribute("q", q);
            request.setAttribute("erreurs", erreurs);
            request.setAttribute("pageTitle", "Clients");
            request.getRequestDispatcher(VUE_LISTE).forward(request, response);
        } else if ("/fiche".equals(action)) {
            Utilisateur client = service.trouverClient(ValidationUtil.identifiantOuNull(request.getParameter("id")));
            if (client == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            request.setAttribute("client", client);
            request.setAttribute("pageTitle", "Client " + client.getPrenom() + " " + client.getNom());
            request.getRequestDispatcher(VUE_FICHE).forward(request, response);
        } else {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
