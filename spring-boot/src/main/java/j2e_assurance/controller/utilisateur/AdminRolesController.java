package j2e_assurance.controller.utilisateur;

import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.utilisateur.RoleService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Gestion des rôles par l'administrateur (remplace {@code AdminRolesServlet}) : {@code GET /admin/roles} (liste
 * avec le nombre d'utilisateurs), {@code POST /admin/roles/creer}, {@code /renommer}, {@code /supprimer} ; toute
 * autre adresse sous {@code /admin/roles}, en GET ou en POST : 404. CLIENT, AGENT et ADMIN sont protégés ; un rôle
 * encore attribué ne se supprime pas.
 */
@Controller
public class AdminRolesController {

    private static final String VUE = "admin/roles";

    private final RoleService service;

    /**
     * @param service gestion des rôles
     */
    public AdminRolesController(RoleService service) {
        this.service = service;
    }

    /**
     * Affiche la liste des rôles.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue des rôles
     */
    @GetMapping({"/admin/roles", "/admin/roles/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        return vue(model, new LinkedHashMap<>());
    }

    /**
     * Crée un rôle ; libellé invalide ou déjà pris : liste réaffichée avec le message.
     *
     * @param moi         utilisateur connecté
     * @param libelle     libellé saisi
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers la liste, ou la liste avec l'erreur
     */
    @PostMapping("/admin/roles/creer")
    public String creer(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String libelle, Model model,
                        RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Map<String, String> erreurs = new LinkedHashMap<>();
        String valide = RoleService.validerLibelle(libelle, "libelle", erreurs);
        if (erreurs.isEmpty()) {
            try {
                service.creer(valide);
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Le rôle " + valide + " a été créé. "
                        + RoleService.AVERTISSEMENT_ROLE_SANS_ESPACE));
                return "redirect:/admin/roles";
            } catch (RegleMetierException e) {
                erreurs.put("libelle", e.getMessage());
            }
        }
        model.addAttribute("libelle", libelle);
        return vue(model, erreurs);
    }

    /**
     * Renomme un rôle ; identifiant absent ou invalide : 404 ; libellé invalide, pris ou rôle protégé : liste
     * réaffichée avec le message.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du rôle
     * @param libelle     nouveau libellé saisi
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers la liste, ou la liste avec l'erreur
     */
    @PostMapping("/admin/roles/renommer")
    public String renommer(@AuthenticationPrincipal UtilisateurConnecte moi,
                           @RequestParam(required = false) String id,
                           @RequestParam(required = false) String libelle, Model model,
                           RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Long roleId = identifiantExige(id);
        Map<String, String> erreurs = new LinkedHashMap<>();
        String valide = RoleService.validerLibelle(libelle, "renommer", erreurs);
        if (erreurs.isEmpty()) {
            try {
                service.renommer(roleId, valide);
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Le rôle a été renommé en " + valide + "."));
                return "redirect:/admin/roles";
            } catch (RegleMetierException e) {
                erreurs.put("renommer", e.getMessage());
            }
        }
        model.addAttribute("renommerId", roleId);
        model.addAttribute("renommerLibelle", libelle);
        return vue(model, erreurs);
    }

    /**
     * Supprime un rôle ; identifiant absent ou invalide : 404 ; refus (rôle protégé, inconnu ou attribué) : message
     * sur la liste.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du rôle
     * @param redirection message flash de la page suivante
     * @return la redirection vers la liste
     */
    @PostMapping("/admin/roles/supprimer")
    public String supprimer(@AuthenticationPrincipal UtilisateurConnecte moi,
                            @RequestParam(required = false) String id, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Long roleId = identifiantExige(id);
        try {
            service.supprimer(roleId);
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Le rôle a été supprimé."));
        } catch (RegleMetierException e) {
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur(e.getMessage()));
        }
        return "redirect:/admin/roles";
    }

    /**
     * Toute autre adresse sous {@code /admin/roles} : 404, en GET comme en POST.
     */
    @RequestMapping(value = "/admin/roles/**", method = {RequestMethod.GET, RequestMethod.POST})
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private static Long identifiantExige(String id) {
        Long valeur = ValidationUtil.identifiantOuNull(id);
        if (valeur == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return valeur;
    }

    private String vue(Model model, Map<String, String> erreurs) {
        model.addAttribute("roles", service.listerAvecNombre());
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("pageTitle", "Rôles");
        model.addAttribute("activePage", "roles");
        return VUE;
    }
}
