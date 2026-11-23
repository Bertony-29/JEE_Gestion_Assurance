package j2e_assurance.controller.auth;

import j2e_assurance.security.Connexions;
import j2e_assurance.util.Flash;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Déconnexion ({@code POST /deconnexion}, bouton de l'en-tête) : ferme la session puis redirige vers la connexion
 * avec un message. Aucune déconnexion en GET (405). Remplace {@code DeconnexionServlet}.
 */
@Controller
public class DeconnexionController {

    private final Connexions connexions;

    /**
     * @param connexions fermeture de la session
     */
    public DeconnexionController(Connexions connexions) {
        this.connexions = connexions;
    }

    /**
     * Ferme la session en cours et redirige vers {@code /connexion}, où s'affiche « Vous êtes déconnecté. ».
     *
     * @param request  requête en cours
     * @param response réponse en cours
     * @return la redirection vers la connexion
     */
    @PostMapping("/deconnexion")
    public String deconnecter(HttpServletRequest request, HttpServletResponse response) {
        connexions.deconnecter(request, response);
        Flash.poserAvantRedirection(request, response, "/connexion", Flash.succes("Vous êtes déconnecté."));
        return "redirect:/connexion";
    }
}
