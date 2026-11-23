package j2e_assurance.controller.utilisateur;

import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.utilisateur.UtilisateurService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Tableaux de bord de l'administrateur ({@code /admin}) et de l'agent ({@code /agent}) : page d'arrivée
 * après connexion, avec quelques compteurs d'utilisateurs et les liens du menu de chaque rôle.
 * Remplace {@code TableauDeBordServlet}.
 */
@Controller
public class TableauDeBordController {

    private final UtilisateurService service;

    /**
     * @param service compteurs des tableaux de bord
     */
    public TableauDeBordController(UtilisateurService service) {
        this.service = service;
    }

    /**
     * Tableau de bord de l'administrateur.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue {@code admin/accueil}
     */
    @GetMapping("/admin")
    public String admin(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        model.addAttribute("compteurs", service.compteursAdmin());
        poserPage(model, "admin");
        return "admin/accueil";
    }

    /**
     * Tableau de bord de l'agent.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue {@code agent/accueil}
     */
    @GetMapping("/agent")
    public String agent(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        model.addAttribute("compteurs", service.compteursAgent());
        poserPage(model, "agent");
        return "agent/accueil";
    }

    private static void poserPage(Model model, String activePage) {
        model.addAttribute("pageTitle", "Tableau de bord");
        model.addAttribute("activePage", activePage);
    }
}
