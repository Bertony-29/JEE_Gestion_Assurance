package j2e_assurance.servlet.contrat;

import jakarta.persistence.EntityManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.service.contrat.ContratService;
import j2e_assurance.util.JPAUtil;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;

import java.io.IOException;

/**
 * Contrats du client connecté ({@code /espace-client/contrats/*}), en lecture seule :
 * GET {@code /espace-client/contrats} (ses contrats) et GET {@code /espace-client/contrats/{id}}
 * (détail et garanties). Le client vient de la session ; le contrat d'un autre client donne 404.
 */
@WebServlet(urlPatterns = {"/espace-client/contrats", "/espace-client/contrats/*"})
public class ClientContratServlet extends HttpServlet {

    static final String VUE_LISTE = "/WEB-INF/views/contrat/client-liste.jsp";
    static final String VUE_DETAIL = "/WEB-INF/views/contrat/client-detail.jsp";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.CLIENT)) {
            return;
        }
        Long clientId = SessionUtil.utilisateurId(req);
        String chemin = req.getPathInfo();
        try (EntityManager em = JPAUtil.getEntityManager()) {
            ContratService service = new ContratService(em);
            if (chemin == null || "/".equals(chemin)) {
                req.setAttribute("contrats", service.contratsDuClient(clientId));
                afficher(req, resp, VUE_LISTE, "Mes contrats");
                return;
            }
            Long id = ValidationUtil.identifiantOuNull(chemin.substring(1));
            Contrat contrat = id == null ? null : service.detailPourClient(id, clientId).orElse(null);
            if (contrat == null) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            req.setAttribute("contrat", contrat);
            afficher(req, resp, VUE_DETAIL, "Contrat " + contrat.getNumero());
        }
    }

    private static void afficher(HttpServletRequest req, HttpServletResponse resp, String vue, String titre)
            throws ServletException, IOException {
        req.setAttribute("pageTitle", titre);
        req.setAttribute("activePage", "contrats");
        req.getRequestDispatcher(vue).forward(req, resp);
    }
}
