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

    /** Message unique d'échec : ne révèle ni l'existence du compte ni son état. */
    static final String MESSAGE_ECHEC = "Identifiants incorrects.";

    /**
     * Message d'un compte au mot de passe juste dont le rôle n'a pas d'espace (rôle créé par l'administrateur).
     * Il n'est affiché qu'après une authentification réussie : il ne révèle rien à un inconnu.
     *
     * @param role libellé du rôle du compte
     * @return le message à afficher
     */
    static String messageRoleSansEspace(String role) {
        return "Votre compte porte le rôle « " + role + " », qui n'a pas encore d'espace dans l'application. "
                + "Contactez un administrateur.";
    }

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
        afficher(request, response);
    }

    private void afficher(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Connexion");
        request.setAttribute("activePage", "connexion");
        request.getRequestDispatcher(VUE).forward(request, response);
    }

    /**
     * Authentifie l'utilisateur puis redirige selon son rôle ; en cas d'échec (email inconnu, mot de passe faux,
     * compte désactivé), réaffiche le formulaire avec un message unique ; un compte authentifié dont le rôle n'a
     * pas d'espace reçoit un message distinct.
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
                request.setAttribute("erreur", messageRoleSansEspace(role));
                request.setAttribute("email", email);
                afficher(request, response);
                return;
            }
            SessionUtil.connecter(request, utilisateur.getId(), role, utilisateur.getPrenom(), utilisateur.getNom());
            response.sendRedirect(request.getContextPath() + SessionUtil.accueil(role));
        } catch (AuthentificationException | IllegalArgumentException e) {
            request.setAttribute("erreur", MESSAGE_ECHEC);
            request.setAttribute("email", email);
            afficher(request, response);
        }
    }
}
