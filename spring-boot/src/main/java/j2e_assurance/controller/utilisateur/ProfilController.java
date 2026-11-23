package j2e_assurance.controller.utilisateur;

import j2e_assurance.dto.utilisateur.FormulaireUtilisateur;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.security.Acces;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.utilisateur.UtilisateurService;
import j2e_assurance.util.Flash;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Profil de l'utilisateur connecté (tous les rôles) : consultation et modification de ses informations
 * personnelles ({@code GET} et {@code POST /profil}). Le rôle et l'état du compte ne se modifient pas ici.
 * L'utilisateur vient toujours de la session. Remplace {@code ProfilServlet}.
 */
@Controller
public class ProfilController {

    private static final String VUE = "utilisateur/profil";

    private final UtilisateurService service;
    private final Connexions connexions;

    /**
     * @param service    lecture et modification des comptes
     * @param connexions mise à jour du nom affiché dans l'en-tête
     */
    public ProfilController(UtilisateurService service, Connexions connexions) {
        this.service = service;
        this.connexions = connexions;
    }

    /**
     * Affiche le profil et son formulaire prérempli.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue du profil
     */
    @GetMapping("/profil")
    public String afficher(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi);
        Utilisateur utilisateur = existant(service.trouver(moi.id()));
        return vue(model, utilisateur, FormulaireUtilisateur.depuis(utilisateur), new LinkedHashMap<>());
    }

    /**
     * Valide et enregistre les nouvelles informations, puis met à jour le nom affiché dans l'en-tête.
     *
     * @param moi         utilisateur connecté
     * @param request     requête (lecture des champs du formulaire)
     * @param response    réponse en cours
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers le profil, ou le formulaire avec les erreurs
     */
    @PostMapping("/profil")
    public String modifier(@AuthenticationPrincipal UtilisateurConnecte moi, HttpServletRequest request,
                           HttpServletResponse response, Model model, RedirectAttributes redirection) {
        Acces.exiger(moi);
        Map<String, String> erreurs = new LinkedHashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(request::getParameter, false, erreurs);
        if (erreurs.isEmpty()) {
            try {
                Utilisateur modifie = service.modifierInformations(moi.id(), saisie);
                connexions.mettreAJour(request, response, moi.avecIdentite(modifie.getPrenom(), modifie.getNom()));
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Vos informations ont été enregistrées."));
                return "redirect:/profil";
            } catch (EmailDejaUtiliseException e) {
                erreurs.put("email", e.getMessage());
            }
        }
        return vue(model, existant(service.trouver(moi.id())), saisie, erreurs);
    }

    private static Utilisateur existant(Utilisateur utilisateur) {
        if (utilisateur == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return utilisateur;
    }

    private static String vue(Model model, Utilisateur utilisateur, FormulaireUtilisateur saisie,
                              Map<String, String> erreurs) {
        model.addAttribute("utilisateur", utilisateur);
        model.addAttribute("saisie", saisie);
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("pageTitle", "Mon profil");
        model.addAttribute("activePage", "profil");
        return VUE;
    }
}
