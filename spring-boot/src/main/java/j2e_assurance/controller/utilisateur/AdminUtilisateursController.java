package j2e_assurance.controller.utilisateur;

import j2e_assurance.dto.utilisateur.FormulaireUtilisateur;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.security.Acces;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.AuthService;
import j2e_assurance.service.utilisateur.RoleService;
import j2e_assurance.service.utilisateur.UtilisateurService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.List;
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
 * Gestion des utilisateurs par l'administrateur (remplace {@code AdminUtilisateursServlet}).
 * <ul>
 *   <li>{@code GET /admin/utilisateurs?q=&role=} : liste, recherche (nom, prénom, email) et filtre par rôle ;</li>
 *   <li>{@code GET|POST /admin/utilisateurs/nouveau} : création d'un compte de n'importe quel rôle ;</li>
 *   <li>{@code GET /admin/utilisateurs/fiche?id=} : fiche avec les formulaires de modification ;</li>
 *   <li>{@code POST /admin/utilisateurs/modifier}, {@code /role}, {@code /etat} : informations, rôle,
 *       activation ou désactivation (jamais de suppression physique) ;</li>
 *   <li>toute autre adresse sous {@code /admin/utilisateurs}, en GET ou en POST : 404.</li>
 * </ul>
 * Garde-fous : un administrateur ne se désactive pas, ne change pas son propre rôle, et le dernier
 * administrateur actif ne peut être ni désactivé ni rétrogradé.
 */
@Controller
public class AdminUtilisateursController {

    private static final String VUE_LISTE = "admin/utilisateurs";
    private static final String VUE_NOUVEAU = "admin/utilisateur-nouveau";
    private static final String VUE_FICHE = "admin/utilisateur-fiche";

    private final UtilisateurService service;
    private final RoleService roleService;
    private final AuthService auth;
    private final Connexions connexions;

    /**
     * @param service     lecture et modification des comptes
     * @param roleService liste des rôles
     * @param auth        création des comptes
     * @param connexions  mise à jour du nom affiché quand l'administrateur modifie son propre compte
     */
    public AdminUtilisateursController(UtilisateurService service, RoleService roleService, AuthService auth,
                                       Connexions connexions) {
        this.service = service;
        this.roleService = roleService;
        this.auth = auth;
        this.connexions = connexions;
    }

    /**
     * Liste des utilisateurs, avec recherche et filtre par rôle (un rôle inconnu est ignoré).
     *
     * @param moi   utilisateur connecté
     * @param q     texte cherché
     * @param role  libellé du rôle filtré
     * @param model modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping({"/admin/utilisateurs", "/admin/utilisateurs/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String q,
                        @RequestParam(required = false) String role, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Map<String, String> erreurs = new LinkedHashMap<>();
        String texte = ValidationUtil.texteFacultatif(q, "q", 100, erreurs);
        List<Role> roles = roleService.lister();
        String roleFiltre = roles.stream().anyMatch(r -> r.getLibelle().equals(role)) ? role : null;
        model.addAttribute("utilisateurs", service.rechercher(texte, roleFiltre));
        model.addAttribute("roles", roles);
        model.addAttribute("q", texte);
        model.addAttribute("roleFiltre", roleFiltre);
        model.addAttribute("erreurs", erreurs);
        poserPage(model, "Utilisateurs");
        return VUE_LISTE;
    }

    /**
     * Formulaire de création d'un compte.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue du formulaire
     */
    @GetMapping("/admin/utilisateurs/nouveau")
    public String afficherNouveau(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        return vueNouveau(model, null, null, new LinkedHashMap<>());
    }

    /**
     * Crée un compte puis ouvre sa fiche ; saisie invalide, email pris ou rôle inconnu : formulaire réaffiché.
     *
     * @param moi         utilisateur connecté
     * @param request     requête (lecture des champs du formulaire)
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers la fiche, ou le formulaire avec les erreurs
     */
    @PostMapping("/admin/utilisateurs/nouveau")
    public String creer(@AuthenticationPrincipal UtilisateurConnecte moi, HttpServletRequest request, Model model,
                        RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Map<String, String> erreurs = new LinkedHashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(request::getParameter, true, erreurs);
        Long roleId = ValidationUtil.identifiant(request.getParameter("roleId"), "roleId", erreurs);
        if (erreurs.isEmpty()) {
            try {
                Long id = auth.creer(saisie.getEmail(), saisie.getMotDePasse(), saisie.getNom(), saisie.getPrenom(),
                        saisie.getTelephone(), saisie.getAdresse(), roleId);
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Le compte a été créé."));
                return redirectionFiche(id);
            } catch (EmailDejaUtiliseException e) {
                erreurs.put("email", e.getMessage());
            } catch (RegleMetierException e) {
                erreurs.put("roleId", e.getMessage());
            }
        }
        return vueNouveau(model, saisie, roleId, erreurs);
    }

    /**
     * Fiche d'un utilisateur ; identifiant absent, invalide ou inconnu : 404.
     *
     * @param moi   utilisateur connecté
     * @param id    identifiant de l'utilisateur
     * @param model modèle de la vue
     * @return la vue de la fiche
     */
    @GetMapping("/admin/utilisateurs/fiche")
    public String fiche(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Utilisateur utilisateur = existant(service.trouver(ValidationUtil.identifiantOuNull(id)));
        return vueFiche(model, moi, utilisateur, FormulaireUtilisateur.depuis(utilisateur), new LinkedHashMap<>());
    }

    /**
     * Modifie les informations d'un compte ; utilisateur inconnu : 404 ; saisie invalide : fiche réaffichée.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant de l'utilisateur
     * @param request     requête (lecture des champs du formulaire)
     * @param response    réponse en cours
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers la fiche, ou la fiche avec les erreurs
     */
    @PostMapping("/admin/utilisateurs/modifier")
    public String modifier(@AuthenticationPrincipal UtilisateurConnecte moi,
                           @RequestParam(required = false) String id, HttpServletRequest request,
                           HttpServletResponse response, Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Utilisateur utilisateur = existant(service.trouver(ValidationUtil.identifiantOuNull(id)));
        Map<String, String> erreurs = new LinkedHashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(request::getParameter, false, erreurs);
        if (erreurs.isEmpty()) {
            try {
                Utilisateur modifie = service.modifierInformations(utilisateur.getId(), saisie);
                if (modifie.getId().equals(moi.id())) {
                    connexions.mettreAJour(request, response,
                            moi.avecIdentite(modifie.getPrenom(), modifie.getNom()));
                }
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Les informations ont été enregistrées."));
                return redirectionFiche(utilisateur.getId());
            } catch (EmailDejaUtiliseException e) {
                erreurs.put("email", e.getMessage());
            }
        }
        return vueFiche(model, moi, utilisateur, saisie, erreurs);
    }

    /**
     * Change le rôle d'un compte ; utilisateur inconnu : 404 ; refus d'un garde-fou : message sur la fiche.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant de l'utilisateur
     * @param roleId      identifiant du nouveau rôle
     * @param redirection message flash de la page suivante
     * @return la redirection vers la fiche
     */
    @PostMapping("/admin/utilisateurs/role")
    public String changerRole(@AuthenticationPrincipal UtilisateurConnecte moi,
                              @RequestParam(required = false) String id,
                              @RequestParam(required = false) String roleId, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Long cible = cibleExistante(id);
        Long nouveauRole = ValidationUtil.identifiantOuNull(roleId);
        try {
            if (nouveauRole == null) {
                throw new RegleMetierException("Choisissez un rôle.");
            }
            service.changerRole(moi.id(), cible, nouveauRole);
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Le rôle a été changé."));
        } catch (RegleMetierException e) {
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur(e.getMessage()));
        }
        return redirectionFiche(cible);
    }

    /**
     * Active ou désactive un compte ; utilisateur inconnu : 404 ; état invalide ou refus d'un garde-fou : message
     * sur la fiche.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant de l'utilisateur
     * @param actif       {@code true} ou {@code false}
     * @param redirection message flash de la page suivante
     * @return la redirection vers la fiche
     */
    @PostMapping("/admin/utilisateurs/etat")
    public String changerEtat(@AuthenticationPrincipal UtilisateurConnecte moi,
                              @RequestParam(required = false) String id,
                              @RequestParam(required = false) String actif, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Long cible = cibleExistante(id);
        try {
            if (!"true".equals(actif) && !"false".equals(actif)) {
                throw new RegleMetierException("État demandé invalide.");
            }
            boolean activer = Boolean.parseBoolean(actif);
            service.changerEtat(moi.id(), cible, activer);
            redirection.addFlashAttribute(Flash.ATTRIBUT,
                    Flash.succes(activer ? "Le compte a été activé." : "Le compte a été désactivé."));
        } catch (RegleMetierException e) {
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur(e.getMessage()));
        }
        return redirectionFiche(cible);
    }

    /**
     * Toute autre adresse sous {@code /admin/utilisateurs} : 404, en GET comme en POST (sans ce point d'entrée,
     * Spring répondrait 405 à un POST sur une adresse connue seulement en GET).
     */
    @RequestMapping(value = "/admin/utilisateurs/**", method = {RequestMethod.GET, RequestMethod.POST})
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private Long cibleExistante(String id) {
        Long cible = ValidationUtil.identifiantOuNull(id);
        if (cible == null || service.trouver(cible) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return cible;
    }

    private static Utilisateur existant(Utilisateur utilisateur) {
        if (utilisateur == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return utilisateur;
    }

    private String vueNouveau(Model model, FormulaireUtilisateur saisie, Long roleId, Map<String, String> erreurs) {
        model.addAttribute("saisie", saisie);
        model.addAttribute("roleId", roleId);
        model.addAttribute("roles", roleService.lister());
        model.addAttribute("erreurs", erreurs);
        poserPage(model, "Nouvel utilisateur");
        return VUE_NOUVEAU;
    }

    private String vueFiche(Model model, UtilisateurConnecte moi, Utilisateur utilisateur,
                            FormulaireUtilisateur saisie, Map<String, String> erreurs) {
        model.addAttribute("utilisateur", utilisateur);
        model.addAttribute("saisie", saisie);
        model.addAttribute("roles", roleService.lister());
        model.addAttribute("soiMeme", utilisateur.getId().equals(moi.id()));
        model.addAttribute("erreurs", erreurs);
        poserPage(model, "Utilisateur " + utilisateur.getPrenom() + " " + utilisateur.getNom());
        return VUE_FICHE;
    }

    private static String redirectionFiche(Long id) {
        return "redirect:/admin/utilisateurs/fiche?id=" + id;
    }

    private static void poserPage(Model model, String titre) {
        model.addAttribute("pageTitle", titre);
        model.addAttribute("activePage", "utilisateurs");
    }
}
