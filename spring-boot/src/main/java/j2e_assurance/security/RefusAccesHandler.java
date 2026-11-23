package j2e_assurance.security;

import j2e_assurance.util.Flash;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UrlPathHelper;

/**
 * Réponse à un refus d'accès, y compris un jeton anti-falsification absent ou faux (même comportement que la
 * version J2EE).
 *
 * <ul>
 *   <li>jeton refusé sur {@code /connexion}, {@code /inscription} ou {@code /deconnexion} : la page est restée
 *       ouverte au-delà de la session ; renvoi (303) vers le formulaire avec « Votre session a expiré, veuillez
 *       recommencer. » ;</li>
 *   <li>jeton refusé pour un visiteur anonyme ailleurs : renvoi (302) vers la connexion (la version J2EE contrôlait
 *       l'accès avant le jeton) ;</li>
 *   <li>sinon : 403 et page d'erreur.</li>
 * </ul>
 */
@Component
public class RefusAccesHandler implements AccessDeniedHandler {

    /** Message affiché quand le jeton d'un formulaire public a expiré. */
    public static final String MESSAGE_SESSION_EXPIREE = "Votre session a expiré, veuillez recommencer.";

    /** Formulaire public refusé, page vers laquelle renvoyer. */
    private static final Map<String, String> FORMULAIRES_PUBLICS = Map.of(
            "/connexion", "/connexion",
            "/inscription", "/inscription",
            "/deconnexion", "/connexion");

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException refus)
            throws IOException {
        if (refus instanceof CsrfException) {
            String formulaire = FORMULAIRES_PUBLICS.get(UrlPathHelper.defaultInstance.getPathWithinApplication(request));
            if (formulaire != null) {
                Flash.poserAvantRedirection(request, response, formulaire, Flash.erreur(MESSAGE_SESSION_EXPIREE));
                response.setStatus(HttpServletResponse.SC_SEE_OTHER);
                response.setHeader("Location", request.getContextPath() + formulaire);
                return;
            }
            if (anonyme()) {
                response.sendRedirect(request.getContextPath() + "/connexion");
                return;
            }
        }
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
    }

    private static boolean anonyme() {
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        return authentification == null || authentification instanceof AnonymousAuthenticationToken
                || !authentification.isAuthenticated();
    }
}
