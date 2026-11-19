package j2e_assurance.servlet.utilisateur;

import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.AuthService;
import j2e_assurance.service.utilisateur.RoleService;
import j2e_assurance.service.utilisateur.SaisieUtilisateur;
import j2e_assurance.service.utilisateur.UtilisateurService;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gestion des utilisateurs par l'administrateur.
 * <ul>
 *   <li>{@code GET /admin/utilisateurs?q=&role=} : liste, recherche (nom, prénom, email) et filtre par rôle ;</li>
 *   <li>{@code GET|POST /admin/utilisateurs/nouveau} : création d'un compte de n'importe quel rôle ;</li>
 *   <li>{@code GET /admin/utilisateurs/fiche?id=} : fiche avec les formulaires de modification ;</li>
 *   <li>{@code POST /admin/utilisateurs/modifier}, {@code /role}, {@code /etat} : informations, rôle,
 *       activation ou désactivation (jamais de suppression physique).</li>
 * </ul>
 * Garde-fous : un administrateur ne se désactive pas, ne change pas son propre rôle, et le dernier
 * administrateur actif ne peut être ni désactivé ni rétrogradé.
 */
@WebServlet(urlPatterns = {"/admin/utilisateurs", "/admin/utilisateurs/*"})
public class AdminUtilisateursServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    static final String VUE_LISTE = "/WEB-INF/views/admin/utilisateurs.jsp";
    static final String VUE_NOUVEAU = "/WEB-INF/views/admin/utilisateur-nouveau.jsp";
    static final String VUE_FICHE = "/WEB-INF/views/admin/utilisateur-fiche.jsp";

    private final UtilisateurService service = new UtilisateurService();
    private final RoleService roleService = new RoleService();

    /**
     * Liste, formulaire de création ou fiche selon l'adresse ; adresse inconnue : 404.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response, SessionUtil.ADMIN)) {
            return;
        }
        switch (action(request)) {
            case "" -> liste(request, response);
            case "/nouveau" -> afficherNouveau(request, response, null, null, new LinkedHashMap<>());
            case "/fiche" -> {
                Utilisateur utilisateur = service.trouver(ValidationUtil.identifiantOuNull(request.getParameter("id")));
                if (utilisateur == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                afficherFiche(request, response, utilisateur, SaisieUtilisateur.depuis(utilisateur),
                        new LinkedHashMap<>());
            }
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    /**
     * Création, modification des informations, du rôle ou de l'état ; adresse inconnue : 404.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response, SessionUtil.ADMIN)) {
            return;
        }
        switch (action(request)) {
            case "/nouveau" -> creer(request, response);
            case "/modifier" -> modifier(request, response);
            case "/role" -> changerRole(request, response);
            case "/etat" -> changerEtat(request, response);
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void liste(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> erreurs = new LinkedHashMap<>();
        String q = ValidationUtil.texteFacultatif(request.getParameter("q"), "q", 100, erreurs);
        List<Role> roles = roleService.lister();
        String demande = request.getParameter("role");
        String roleFiltre = roles.stream().anyMatch(r -> r.getLibelle().equals(demande)) ? demande : null;
        request.setAttribute("utilisateurs", service.rechercher(q, roleFiltre));
        request.setAttribute("roles", roles);
        request.setAttribute("q", q);
        request.setAttribute("roleFiltre", roleFiltre);
        request.setAttribute("erreurs", erreurs);
        poserPage(request, "Utilisateurs");
        request.getRequestDispatcher(VUE_LISTE).forward(request, response);
    }

    private void creer(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> erreurs = new LinkedHashMap<>();
        SaisieUtilisateur saisie = SaisieUtilisateur.lire(request::getParameter, true, erreurs);
        Long roleId = ValidationUtil.identifiant(request.getParameter("roleId"), "roleId", erreurs);
        if (erreurs.isEmpty()) {
            try {
                Long id = new AuthService().creer(saisie.getEmail(), saisie.getMotDePasse(), saisie.getNom(),
                        saisie.getPrenom(), saisie.getTelephone(), saisie.getAdresse(), roleId);
                SessionUtil.flash(request, SessionUtil.SUCCES, "Le compte a été créé.");
                response.sendRedirect(request.getContextPath() + "/admin/utilisateurs/fiche?id=" + id);
                return;
            } catch (EmailDejaUtiliseException e) {
                erreurs.put("email", e.getMessage());
            } catch (RegleMetierException e) {
                erreurs.put("roleId", e.getMessage());
            }
        }
        afficherNouveau(request, response, saisie, roleId, erreurs);
    }

    private void modifier(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Utilisateur utilisateur = service.trouver(ValidationUtil.identifiantOuNull(request.getParameter("id")));
        if (utilisateur == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Map<String, String> erreurs = new LinkedHashMap<>();
        SaisieUtilisateur saisie = SaisieUtilisateur.lire(request::getParameter, false, erreurs);
        if (erreurs.isEmpty()) {
            try {
                Utilisateur modifie = service.modifierInformations(utilisateur.getId(), saisie);
                if (modifie.getId().equals(SessionUtil.utilisateurId(request))) {
                    ProfilServlet.rafraichirSession(request, modifie);
                }
                SessionUtil.flash(request, SessionUtil.SUCCES, "Les informations ont été enregistrées.");
                redirigerFiche(request, response, utilisateur.getId());
                return;
            } catch (EmailDejaUtiliseException e) {
                erreurs.put("email", e.getMessage());
            }
        }
        afficherFiche(request, response, utilisateur, saisie, erreurs);
    }

    private void changerRole(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Long id = ValidationUtil.identifiantOuNull(request.getParameter("id"));
        if (id == null || service.trouver(id) == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Long roleId = ValidationUtil.identifiantOuNull(request.getParameter("roleId"));
        try {
            if (roleId == null) {
                throw new RegleMetierException("Choisissez un rôle.");
            }
            service.changerRole(SessionUtil.utilisateurId(request), id, roleId);
            SessionUtil.flash(request, SessionUtil.SUCCES, "Le rôle a été changé.");
        } catch (RegleMetierException e) {
            SessionUtil.flash(request, SessionUtil.ERREUR, e.getMessage());
        }
        redirigerFiche(request, response, id);
    }

    private void changerEtat(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Long id = ValidationUtil.identifiantOuNull(request.getParameter("id"));
        if (id == null || service.trouver(id) == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String actif = request.getParameter("actif");
        try {
            if (!"true".equals(actif) && !"false".equals(actif)) {
                throw new RegleMetierException("État demandé invalide.");
            }
            boolean activer = Boolean.parseBoolean(actif);
            service.changerEtat(SessionUtil.utilisateurId(request), id, activer);
            SessionUtil.flash(request, SessionUtil.SUCCES, activer ? "Le compte a été activé." : "Le compte a été désactivé.");
        } catch (RegleMetierException e) {
            SessionUtil.flash(request, SessionUtil.ERREUR, e.getMessage());
        }
        redirigerFiche(request, response, id);
    }

    private void afficherNouveau(HttpServletRequest request, HttpServletResponse response, SaisieUtilisateur saisie,
                                 Long roleId, Map<String, String> erreurs) throws ServletException, IOException {
        request.setAttribute("saisie", saisie);
        request.setAttribute("roleId", roleId);
        request.setAttribute("roles", roleService.lister());
        request.setAttribute("erreurs", erreurs);
        poserPage(request, "Nouvel utilisateur");
        request.getRequestDispatcher(VUE_NOUVEAU).forward(request, response);
    }

    private void afficherFiche(HttpServletRequest request, HttpServletResponse response, Utilisateur utilisateur,
                               SaisieUtilisateur saisie, Map<String, String> erreurs)
            throws ServletException, IOException {
        request.setAttribute("utilisateur", utilisateur);
        request.setAttribute("saisie", saisie);
        request.setAttribute("roles", roleService.lister());
        request.setAttribute("soiMeme", utilisateur.getId().equals(SessionUtil.utilisateurId(request)));
        request.setAttribute("erreurs", erreurs);
        poserPage(request, "Utilisateur " + utilisateur.getPrenom() + " " + utilisateur.getNom());
        request.getRequestDispatcher(VUE_FICHE).forward(request, response);
    }

    private static void redirigerFiche(HttpServletRequest request, HttpServletResponse response, Long id)
            throws IOException {
        response.sendRedirect(request.getContextPath() + "/admin/utilisateurs/fiche?id=" + id);
    }

    private static void poserPage(HttpServletRequest request, String titre) {
        request.setAttribute("pageTitle", titre);
        request.setAttribute("activePage", "utilisateurs");
    }

    /** Partie de l'adresse après {@code /admin/utilisateurs} : vide pour la liste. */
    private static String action(HttpServletRequest request) {
        String chemin = request.getPathInfo();
        return chemin == null || "/".equals(chemin) ? "" : chemin;
    }
}
