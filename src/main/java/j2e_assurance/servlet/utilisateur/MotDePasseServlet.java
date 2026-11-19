package j2e_assurance.servlet.utilisateur;

import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.service.AuthService;
import j2e_assurance.service.utilisateur.SaisieUtilisateur;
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
 * Changement de mot de passe de l'utilisateur connecté ({@code /profil/mot-de-passe}) : l'ancien mot de
 * passe est exigé, le nouveau doit faire au moins 8 caractères et être confirmé. Aucun mot de passe
 * n'est réaffiché.
 */
@WebServlet("/profil/mot-de-passe")
public class MotDePasseServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    static final String VUE = "/WEB-INF/views/utilisateur/mot-de-passe.jsp";

    /**
     * Affiche le formulaire.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response)) {
            return;
        }
        afficher(request, response, new LinkedHashMap<>());
    }

    /**
     * Contrôle la saisie et l'ancien mot de passe, enregistre le nouveau, puis revient au profil.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response)) {
            return;
        }
        Map<String, String> erreurs = new LinkedHashMap<>();
        String ancien = request.getParameter("ancien");
        if (ancien == null || ancien.isEmpty()) {
            erreurs.put("ancien", ValidationUtil.MESSAGE_OBLIGATOIRE);
        }
        String nouveau = SaisieUtilisateur.motDePasse(request.getParameter("nouveau"),
                request.getParameter("confirmation"), "nouveau", erreurs);
        if (erreurs.isEmpty()) {
            try {
                new AuthService().modifierMotDePasse(SessionUtil.utilisateurId(request), ancien, nouveau);
                SessionUtil.flash(request, SessionUtil.SUCCES, "Votre mot de passe a été changé.");
                response.sendRedirect(request.getContextPath() + "/profil");
                return;
            } catch (RegleMetierException e) {
                erreurs.put("ancien", e.getMessage());
            }
        }
        afficher(request, response, erreurs);
    }

    private void afficher(HttpServletRequest request, HttpServletResponse response, Map<String, String> erreurs)
            throws ServletException, IOException {
        request.setAttribute("erreurs", erreurs);
        request.setAttribute("pageTitle", "Changer mon mot de passe");
        request.setAttribute("activePage", "profil");
        request.getRequestDispatcher(VUE).forward(request, response);
    }
}
