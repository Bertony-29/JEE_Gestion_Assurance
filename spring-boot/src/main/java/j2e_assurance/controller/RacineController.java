package j2e_assurance.controller;

import j2e_assurance.security.UtilisateurConnecte;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Racine du site (remplace {@code index.jsp}) : renvoie vers l'accueil du rôle connecté, ou vers la connexion.
 */
@Controller
public class RacineController {

    /**
     * Redirige vers {@code /admin}, {@code /agent}, {@code /espace-client} ou {@code /connexion}.
     *
     * @param moi utilisateur connecté, ou {@code null}
     * @return la redirection
     */
    @GetMapping({"/", "/index.jsp"})
    public String racine(@AuthenticationPrincipal UtilisateurConnecte moi) {
        return "redirect:" + UtilisateurConnecte.accueil(moi == null ? null : moi.role());
    }
}
