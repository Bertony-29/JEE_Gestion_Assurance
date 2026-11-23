package j2e_assurance.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Ouverture, mise à jour et fermeture de la session d'un utilisateur (remplace {@code SessionUtil} de la version
 * J2EE). La connexion elle-même (vérification du mot de passe) reste dans {@code AuthService}.
 */
@Component
public class Connexions {

    private final SecurityContextRepository depotContexte;
    private final JetonCsrfRepository jetons;
    private final SecurityContextHolderStrategy contextes = SecurityContextHolder.getContextHolderStrategy();

    /**
     * @param depotContexte dépôt du contexte de sécurité (la session HTTP)
     * @param jetons        dépôt du jeton anti-falsification
     */
    public Connexions(SecurityContextRepository depotContexte, JetonCsrfRepository jetons) {
        this.depotContexte = depotContexte;
        this.jetons = jetons;
    }

    /**
     * Connecte un utilisateur : nouvel identifiant de session (contre la fixation de session), jeton
     * anti-falsification neuf, utilisateur rangé dans la session.
     *
     * @param request     requête de connexion
     * @param response    réponse en cours
     * @param utilisateur utilisateur authentifié
     */
    public void connecter(HttpServletRequest request, HttpServletResponse response, UtilisateurConnecte utilisateur) {
        request.getSession();
        request.changeSessionId();
        jetons.renouveler(request, response);
        enregistrer(request, response, utilisateur);
    }

    /**
     * Remplace l'utilisateur rangé dans la session (prénom ou nom modifiés, rôle changé par un administrateur).
     *
     * @param request     requête en cours
     * @param response    réponse en cours
     * @param utilisateur nouvelle valeur
     */
    public void mettreAJour(HttpServletRequest request, HttpServletResponse response, UtilisateurConnecte utilisateur) {
        enregistrer(request, response, utilisateur);
    }

    /**
     * Ferme la session en cours (déconnexion ou compte désactivé). Une page affichée ensuite ouvre une session neuve.
     *
     * @param request  requête en cours
     * @param response réponse en cours
     */
    public void deconnecter(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, contextes.getContext().getAuthentication());
    }

    /**
     * Utilisateur connecté pour la requête en cours.
     *
     * @return l'utilisateur, ou {@code null} pour un visiteur anonyme
     */
    public static UtilisateurConnecte courant() {
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        return authentification != null && authentification.getPrincipal() instanceof UtilisateurConnecte moi
                ? moi : null;
    }

    private void enregistrer(HttpServletRequest request, HttpServletResponse response, UtilisateurConnecte utilisateur) {
        Authentication authentification = UsernamePasswordAuthenticationToken.authenticated(
                utilisateur, null, utilisateur.autorites());
        SecurityContext contexte = contextes.createEmptyContext();
        contexte.setAuthentication(authentification);
        contextes.setContext(contexte);
        depotContexte.saveContext(contexte, request, response);
    }
}
