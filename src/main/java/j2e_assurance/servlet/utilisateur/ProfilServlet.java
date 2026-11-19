package j2e_assurance.servlet.utilisateur;

import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.utilisateur.SaisieUtilisateur;
import j2e_assurance.service.utilisateur.UtilisateurService;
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
 * Profil de l'utilisateur connecté (tous les rôles) : consultation et modification de ses informations
 * personnelles ({@code GET} et {@code POST /profil}). Le rôle et l'état du compte ne se modifient pas ici.
 * L'utilisateur vient toujours de la session.
 */
@WebServlet("/profil")
public class ProfilServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    static final String VUE = "/WEB-INF/views/utilisateur/profil.jsp";

    private final UtilisateurService service = new UtilisateurService();

    /**
     * Affiche le profil et son formulaire prérempli.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response)) {
            return;
        }
        Utilisateur utilisateur = service.trouver(SessionUtil.utilisateurId(request));
        if (utilisateur == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        afficher(request, response, utilisateur, SaisieUtilisateur.depuis(utilisateur), new LinkedHashMap<>());
    }

    /**
     * Valide et enregistre les nouvelles informations, puis met à jour le nom affiché dans l'en-tête.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response)) {
            return;
        }
        Long id = SessionUtil.utilisateurId(request);
        Map<String, String> erreurs = new LinkedHashMap<>();
        SaisieUtilisateur saisie = SaisieUtilisateur.lire(request::getParameter, false, erreurs);
        if (erreurs.isEmpty()) {
            try {
                Utilisateur modifie = service.modifierInformations(id, saisie);
                rafraichirSession(request, modifie);
                SessionUtil.flash(request, SessionUtil.SUCCES, "Vos informations ont été enregistrées.");
                response.sendRedirect(request.getContextPath() + "/profil");
                return;
            } catch (EmailDejaUtiliseException e) {
                erreurs.put("email", e.getMessage());
            }
        }
        Utilisateur utilisateur = service.trouver(id);
        if (utilisateur == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        afficher(request, response, utilisateur, saisie, erreurs);
    }

    /**
     * Recopie le prénom et le nom d'un utilisateur modifié dans la session (affichage de l'en-tête).
     *
     * @param request     requête en cours
     * @param utilisateur utilisateur connecté, après modification
     */
    static void rafraichirSession(HttpServletRequest request, Utilisateur utilisateur) {
        request.getSession().setAttribute(SessionUtil.PRENOM, utilisateur.getPrenom());
        request.getSession().setAttribute(SessionUtil.NOM, utilisateur.getNom());
    }

    private void afficher(HttpServletRequest request, HttpServletResponse response, Utilisateur utilisateur,
                          SaisieUtilisateur saisie, Map<String, String> erreurs) throws ServletException, IOException {
        request.setAttribute("utilisateur", utilisateur);
        request.setAttribute("saisie", saisie);
        request.setAttribute("erreurs", erreurs);
        request.setAttribute("pageTitle", "Mon profil");
        request.setAttribute("activePage", "profil");
        request.getRequestDispatcher(VUE).forward(request, response);
    }
}
