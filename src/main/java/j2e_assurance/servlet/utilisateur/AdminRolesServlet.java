package j2e_assurance.servlet.utilisateur;

import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.service.utilisateur.RoleService;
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
 * Gestion des rôles par l'administrateur : {@code GET /admin/roles} (liste avec le nombre d'utilisateurs),
 * {@code POST /admin/roles/creer}, {@code /renommer}, {@code /supprimer}. CLIENT, AGENT et ADMIN sont
 * protégés ; un rôle encore attribué ne se supprime pas.
 */
@WebServlet(urlPatterns = {"/admin/roles", "/admin/roles/*"})
public class AdminRolesServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    static final String VUE = "/WEB-INF/views/admin/roles.jsp";

    private final RoleService service = new RoleService();

    /**
     * Affiche la liste des rôles ; autre adresse : 404.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response, SessionUtil.ADMIN)) {
            return;
        }
        String chemin = request.getPathInfo();
        if (chemin != null && !"/".equals(chemin)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        afficher(request, response, new LinkedHashMap<>());
    }

    /**
     * Crée, renomme ou supprime un rôle ; adresse inconnue : 404.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response, SessionUtil.ADMIN)) {
            return;
        }
        String chemin = request.getPathInfo() == null ? "" : request.getPathInfo();
        switch (chemin) {
            case "/creer" -> creer(request, response);
            case "/renommer" -> renommer(request, response);
            case "/supprimer" -> supprimer(request, response);
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void creer(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> erreurs = new LinkedHashMap<>();
        String libelle = RoleService.validerLibelle(request.getParameter("libelle"), "libelle", erreurs);
        if (erreurs.isEmpty()) {
            try {
                service.creer(libelle);
                SessionUtil.flash(request, SessionUtil.SUCCES, "Le rôle " + libelle + " a été créé. "
                        + RoleService.AVERTISSEMENT_ROLE_SANS_ESPACE);
                response.sendRedirect(request.getContextPath() + "/admin/roles");
                return;
            } catch (RegleMetierException e) {
                erreurs.put("libelle", e.getMessage());
            }
        }
        request.setAttribute("libelle", request.getParameter("libelle"));
        afficher(request, response, erreurs);
    }

    private void renommer(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Long id = ValidationUtil.identifiantOuNull(request.getParameter("id"));
        if (id == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Map<String, String> erreurs = new LinkedHashMap<>();
        String libelle = RoleService.validerLibelle(request.getParameter("libelle"), "renommer", erreurs);
        if (erreurs.isEmpty()) {
            try {
                service.renommer(id, libelle);
                SessionUtil.flash(request, SessionUtil.SUCCES, "Le rôle a été renommé en " + libelle + ".");
                response.sendRedirect(request.getContextPath() + "/admin/roles");
                return;
            } catch (RegleMetierException e) {
                erreurs.put("renommer", e.getMessage());
            }
        }
        request.setAttribute("renommerId", id);
        request.setAttribute("renommerLibelle", request.getParameter("libelle"));
        afficher(request, response, erreurs);
    }

    private void supprimer(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Long id = ValidationUtil.identifiantOuNull(request.getParameter("id"));
        if (id == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            service.supprimer(id);
            SessionUtil.flash(request, SessionUtil.SUCCES, "Le rôle a été supprimé.");
        } catch (RegleMetierException e) {
            SessionUtil.flash(request, SessionUtil.ERREUR, e.getMessage());
        }
        response.sendRedirect(request.getContextPath() + "/admin/roles");
    }

    private void afficher(HttpServletRequest request, HttpServletResponse response, Map<String, String> erreurs)
            throws ServletException, IOException {
        request.setAttribute("roles", service.listerAvecNombre());
        request.setAttribute("erreurs", erreurs);
        request.setAttribute("pageTitle", "Rôles");
        request.setAttribute("activePage", "roles");
        request.getRequestDispatcher(VUE).forward(request, response);
    }
}
