package j2e_assurance.controller.utilisateur;

import j2e_assurance.dto.utilisateur.FormulaireUtilisateur;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Changement de mot de passe de l'utilisateur connecté ({@code /profil/mot-de-passe}) : l'ancien mot de
 * passe est exigé, le nouveau doit faire au moins 8 caractères et être confirmé. Aucun mot de passe
 * n'est réaffiché. Remplace {@code MotDePasseServlet}.
 */
@Controller
public class MotDePasseController {

    private static final String VUE = "utilisateur/mot-de-passe";

    private final AuthService auth;

    /**
     * @param auth contrôle de l'ancien mot de passe et enregistrement du nouveau
     */
    public MotDePasseController(AuthService auth) {
        this.auth = auth;
    }

    /**
     * Affiche le formulaire.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue du formulaire
     */
    @GetMapping("/profil/mot-de-passe")
    public String afficher(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi);
        return vue(model, new LinkedHashMap<>());
    }

    /**
     * Contrôle la saisie et l'ancien mot de passe, enregistre le nouveau, puis revient au profil.
     *
     * @param moi          utilisateur connecté
     * @param ancien       mot de passe actuel
     * @param nouveau      nouveau mot de passe
     * @param confirmation confirmation du nouveau
     * @param model        modèle de la vue
     * @param redirection  message flash de la page suivante
     * @return la redirection vers le profil, ou le formulaire avec les erreurs
     */
    @PostMapping("/profil/mot-de-passe")
    public String modifier(@AuthenticationPrincipal UtilisateurConnecte moi,
                           @RequestParam(required = false) String ancien,
                           @RequestParam(required = false) String nouveau,
                           @RequestParam(required = false) String confirmation,
                           Model model, RedirectAttributes redirection) {
        Acces.exiger(moi);
        Map<String, String> erreurs = new LinkedHashMap<>();
        if (ancien == null || ancien.isEmpty()) {
            erreurs.put("ancien", ValidationUtil.MESSAGE_OBLIGATOIRE);
        }
        String valide = FormulaireUtilisateur.motDePasse(nouveau, confirmation, "nouveau", erreurs);
        if (erreurs.isEmpty()) {
            try {
                auth.modifierMotDePasse(moi.id(), ancien, valide);
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Votre mot de passe a été changé."));
                return "redirect:/profil";
            } catch (RegleMetierException e) {
                erreurs.put("ancien", e.getMessage());
            }
        }
        return vue(model, erreurs);
    }

    private static String vue(Model model, Map<String, String> erreurs) {
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("pageTitle", "Changer mon mot de passe");
        model.addAttribute("activePage", "profil");
        return VUE;
    }
}
