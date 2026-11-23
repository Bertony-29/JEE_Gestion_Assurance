package j2e_assurance.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.web.servlet.error.ErrorAttributes;
import org.springframework.boot.autoconfigure.web.servlet.error.AbstractErrorController;
import org.springframework.boot.autoconfigure.web.servlet.error.ErrorViewResolver;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

/**
 * Pages d'erreur (400, 403, 404, 500, 503) toujours en HTML, comme les pages d'erreur de la version J2EE.
 *
 * <p>Le contrôleur d'erreur de Spring Boot répond en JSON à un client qui ne demande pas explicitement du HTML
 * (curl, donc les parcours, accepte tout type de réponse). Or les parcours lisent les pages d'erreur comme
 * les autres : le jeton du bouton de déconnexion, par exemple, se relit sur la page où mène {@code /connexion}.
 * Celui-ci rend donc la vue {@code templates/error/<code>.html} (repli : {@code templates/error.html}) quel que soit
 * l'en-tête {@code Accept}. Absent d'un contexte sans serveur web (tests de services).</p>
 */
@Controller
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class ErreurController extends AbstractErrorController {

    /**
     * @param attributs  attributs de l'erreur (code, adresse)
     * @param resolveurs choix de la vue d'après le code
     */
    public ErreurController(ErrorAttributes attributs, List<ErrorViewResolver> resolveurs) {
        super(attributs, resolveurs);
    }

    /**
     * Rend la page d'erreur du code de la réponse.
     *
     * @param request  requête en erreur
     * @param response réponse en cours
     * @return la vue de la page d'erreur
     */
    @RequestMapping("${server.error.path:${error.path:/error}}")
    public ModelAndView erreur(HttpServletRequest request, HttpServletResponse response) {
        HttpStatus statut = getStatus(request);
        Map<String, Object> modele = Collections.unmodifiableMap(
                getErrorAttributes(request, ErrorAttributeOptions.defaults()));
        response.setStatus(statut.value());
        ModelAndView vue = resolveErrorView(request, response, statut, modele);
        return vue != null ? vue : new ModelAndView("error", modele);
    }
}
