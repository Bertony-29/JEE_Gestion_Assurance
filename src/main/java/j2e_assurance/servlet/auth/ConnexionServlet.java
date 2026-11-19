package j2e_assurance.servlet.auth;

import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Connexion : affiche le formulaire (GET), authentifie l'utilisateur (POST), pose les clés de
 * session ({@code utilisateurId}, {@code role}, {@code prenom}, {@code nom}) et redirige vers
 * l'accueil de son rôle ({@code /admin}, {@code /agent} ou {@code /espace-client}).
 */
@WebServlet("/connexion")
public class ConnexionServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private static final String VUE = "/WEB-INF/views/auth/connexion.jsp";

    /**
     * Affiche le formulaire de connexion ; un utilisateur déjà connecté part vers son accueil.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (SessionUtil.utilisateurId(request) != null) {
            response.sendRedirect(request.getContextPath() + SessionUtil.accueil(SessionUtil.role(request)));
            return;
        }
        request.getRequestDispatcher(VUE).forward(request, response);
    }

    /**
     * Authentifie l'utilisateur puis redirige selon son rôle ; en cas d'échec, réaffiche le formulaire.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String email = request.getParameter("email");
        String motDePasse = request.getParameter("motDePasse");
        try {
            Utilisateur utilisateur = new AuthService().authentifier(email, motDePasse);
            String role = utilisateur.getRole().getLibelle();
            if (!SessionUtil.CLIENT.equals(role) && !SessionUtil.AGENT.equals(role)
                    && !SessionUtil.ADMIN.equals(role)) {
                request.setAttribute("erreurR", "Rôle non valide. Retour à la page de connexion.");
                request.getRequestDispatcher(VUE).forward(request, response);
                return;
            }
            SessionUtil.connecter(request, utilisateur.getId(), role, utilisateur.getPrenom(), utilisateur.getNom());
            response.sendRedirect(request.getContextPath() + SessionUtil.accueil(role));
        } catch (AuthentificationException e) {
            request.setAttribute("erreurI", "Identifiants incorrects.");
            request.getRequestDispatcher(VUE).forward(request, response);
        } catch (IllegalArgumentException e) {
            request.setAttribute("erreurV", "Renseignez vos identifiants.");
            request.getRequestDispatcher(VUE).forward(request, response);
        }
    }
}
