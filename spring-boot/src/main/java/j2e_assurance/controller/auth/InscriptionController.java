package j2e_assurance.controller.auth;

import j2e_assurance.dto.utilisateur.FormulaireUtilisateur;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.Flash;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Inscription d'un nouveau client : formulaire (GET) et création du compte (POST). Le compte créé a
 * toujours le rôle CLIENT. Saisie invalide ou email déjà pris : formulaire réaffiché avec les messages.
 * Remplace {@code InscriptionServlet}.
 */
@Controller
public class InscriptionController {

    private static final String VUE = "auth/inscription";

    private final AuthService auth;

    /**
     * @param auth création des comptes
     */
    public InscriptionController(AuthService auth) {
        this.auth = auth;
    }

    /**
     * Affiche le formulaire ; un utilisateur déjà connecté part vers son accueil.
     *
     * @param moi   utilisateur connecté, ou {@code null}
     * @param model modèle de la vue
     * @return la vue ou la redirection
     */
    @GetMapping("/inscription")
    public String afficher(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        if (moi != null) {
            return "redirect:" + UtilisateurConnecte.accueil(moi.role());
        }
        return vue(model, null, new LinkedHashMap<>());
    }

    /**
     * Valide la saisie puis crée le compte client et redirige vers la connexion.
     *
     * @param request    requête (lecture des champs du formulaire)
     * @param model      modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers la connexion, ou le formulaire avec les erreurs
     */
    @PostMapping("/inscription")
    public String inscrire(HttpServletRequest request, Model model, RedirectAttributes redirection) {
        Map<String, String> erreurs = new LinkedHashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(request::getParameter, true, erreurs);
        if (erreurs.isEmpty()) {
            try {
                auth.inscrire(saisie.getEmail(), saisie.getMotDePasse(), saisie.getNom(), saisie.getPrenom(),
                        saisie.getTelephone(), saisie.getAdresse());
                redirection.addFlashAttribute(Flash.ATTRIBUT,
                        Flash.succes("Votre compte est créé : vous pouvez vous connecter."));
                return "redirect:/connexion";
            } catch (EmailDejaUtiliseException e) {
                erreurs.put("email", e.getMessage());
            }
        }
        return vue(model, saisie, erreurs);
    }

    private static String vue(Model model, FormulaireUtilisateur saisie, Map<String, String> erreurs) {
        model.addAttribute("saisie", saisie);
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("pageTitle", "Inscription");
        model.addAttribute("activePage", "inscription");
        return VUE;
    }
}
