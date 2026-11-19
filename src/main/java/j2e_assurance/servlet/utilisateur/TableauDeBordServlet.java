package j2e_assurance.servlet.utilisateur;

import j2e_assurance.service.utilisateur.UtilisateurService;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Tableaux de bord de l'administrateur ({@code /admin}) et de l'agent ({@code /agent}) : page d'arrivée
 * après connexion, avec quelques compteurs d'utilisateurs et les liens du menu de chaque rôle.
 */
@WebServlet(urlPatterns = {"/admin", "/agent"})
public class TableauDeBordServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    /**
     * Affiche le tableau de bord du rôle correspondant à l'adresse.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        boolean admin = "/admin".equals(request.getServletPath());
        if (!SessionUtil.exiger(request, response, admin ? SessionUtil.ADMIN : SessionUtil.AGENT)) {
            return;
        }
        UtilisateurService service = new UtilisateurService();
        request.setAttribute("compteurs", admin ? service.compteursAdmin() : service.compteursAgent());
        request.setAttribute("pageTitle", "Tableau de bord");
        request.setAttribute("activePage", admin ? "admin" : "agent");
        request.getRequestDispatcher(admin ? "/WEB-INF/views/admin/accueil.jsp" : "/WEB-INF/views/agent/accueil.jsp")
                .forward(request, response);
    }
}
