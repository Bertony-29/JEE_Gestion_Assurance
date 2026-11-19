package j2e_assurance.servlet.auth;

import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.service.AuthService;
import j2e_assurance.service.utilisateur.SaisieUtilisateur;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Inscription d'un nouveau client : formulaire (GET) et création du compte (POST). Le compte créé a
 * toujours le rôle CLIENT. Saisie invalide ou email déjà pris : formulaire réaffiché avec les messages.
 */
@WebServlet("/inscription")
public class InscriptionServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    static final String VUE = "/WEB-INF/views/auth/inscription.jsp";

    /**
     * Affiche le formulaire ; un utilisateur déjà connecté part vers son accueil.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (SessionUtil.utilisateurId(request) != null) {
            response.sendRedirect(request.getContextPath() + SessionUtil.accueil(SessionUtil.role(request)));
            return;
        }
        afficher(request, response, null, new LinkedHashMap<>());
    }

    /**
     * Valide la saisie puis crée le compte client et redirige vers la connexion.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> erreurs = new LinkedHashMap<>();
        SaisieUtilisateur saisie = SaisieUtilisateur.lire(request::getParameter, true, erreurs);
        if (erreurs.isEmpty()) {
            try {
                new AuthService().inscrire(saisie.getEmail(), saisie.getMotDePasse(), saisie.getNom(),
                        saisie.getPrenom(), saisie.getTelephone(), saisie.getAdresse());
                SessionUtil.flash(request, SessionUtil.SUCCES, "Votre compte est créé : vous pouvez vous connecter.");
                response.sendRedirect(request.getContextPath() + "/connexion");
                return;
            } catch (EmailDejaUtiliseException e) {
                erreurs.put("email", e.getMessage());
            }
        }
        afficher(request, response, saisie, erreurs);
    }

    private void afficher(HttpServletRequest request, HttpServletResponse response, SaisieUtilisateur saisie,
                          Map<String, String> erreurs) throws ServletException, IOException {
        request.setAttribute("saisie", saisie);
        request.setAttribute("erreurs", erreurs);
        request.setAttribute("pageTitle", "Inscription");
        request.setAttribute("activePage", "inscription");
        request.getRequestDispatcher(VUE).forward(request, response);
    }
}
