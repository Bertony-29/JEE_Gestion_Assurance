package j2e_assurance.controller.typeassurance;

import j2e_assurance.dto.typeassurance.FormulaireGarantie;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.typeassurance.TypeAssuranceService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Gestion des garanties par l'agent et l'administrateur (remplace {@code GarantiesServlet}, sujet 2.4) : liste,
 * création, modification, suppression refusée si un type d'assurance ou un contrat l'utilise.
 * GET : {@code /garanties}, {@code /nouveau}, {@code /modifier?id=}. POST : {@code /nouveau}, {@code /modifier},
 * {@code /supprimer}. Toute autre adresse sous {@code /garanties}, en GET ou en POST : 404. Formulaire refusé :
 * statut 400 et formulaire réaffiché avec les erreurs.
 */
@Controller
public class GarantiesController {

    private static final String RACINE = "/garanties";
    private static final String VUES = "garantie/";
    private static final String PAGE_ACTIVE = "garanties";

    private final TypeAssuranceService service;

    /**
     * @param service règles métier des types d'assurance et des garanties
     */
    public GarantiesController(TypeAssuranceService service) {
        this.service = service;
    }

    /**
     * Liste des garanties.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping({RACINE, RACINE + "/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        model.addAttribute("garanties", service.listerGaranties());
        return vue(model, "liste", "Garanties");
    }

    /**
     * Formulaire de création.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue du formulaire vide
     */
    @GetMapping(RACINE + "/nouveau")
    public String afficherNouvelle(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        return formulaire(model, null, new FormulaireGarantie(null, null), new LinkedHashMap<>());
    }

    /**
     * Formulaire de modification prérempli ; identifiant absent, invalide ou inconnu : 404.
     *
     * @param moi   utilisateur connecté
     * @param id    identifiant de la garantie
     * @param model modèle de la vue
     * @return la vue du formulaire
     */
    @GetMapping(RACINE + "/modifier")
    public String afficherModification(@AuthenticationPrincipal UtilisateurConnecte moi,
                                       @RequestParam(required = false) String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Garantie garantie = garantieDemandee(id);
        return formulaire(model, garantie.getId(), FormulaireGarantie.depuis(garantie), new LinkedHashMap<>());
    }

    /**
     * Crée une garantie puis revient à la liste ; saisie refusée : statut 400 et formulaire réaffiché.
     *
     * @param moi         utilisateur connecté
     * @param request     requête (champs du formulaire)
     * @param response    réponse en cours
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers la liste, ou le formulaire avec les erreurs
     */
    @PostMapping(RACINE + "/nouveau")
    public String creer(@AuthenticationPrincipal UtilisateurConnecte moi, HttpServletRequest request,
                        HttpServletResponse response, Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        return enregistrer(request, response, model, redirection, null);
    }

    /**
     * Modifie une garantie puis revient à la liste ; garantie inconnue : 404 ; saisie refusée : statut 400 et
     * formulaire réaffiché. L'identifiant se lit par {@code request.getParameter} : le formulaire l'envoie deux
     * fois (adresse et champ caché) et la servlet d'origine gardait la première valeur.
     *
     * @param moi         utilisateur connecté
     * @param request     requête (champs du formulaire)
     * @param response    réponse en cours
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers la liste, ou le formulaire avec les erreurs
     */
    @PostMapping(RACINE + "/modifier")
    public String modifier(@AuthenticationPrincipal UtilisateurConnecte moi, HttpServletRequest request,
                           HttpServletResponse response, Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Garantie garantie = garantieDemandee(request.getParameter("id"));
        return enregistrer(request, response, model, redirection, garantie.getId());
    }

    /**
     * Supprime une garantie ; inconnue : 404 ; proposée par un type ou couverte par un contrat : message sur la
     * liste.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant de la garantie
     * @param redirection message flash de la page suivante
     * @return la redirection vers la liste
     */
    @PostMapping(RACINE + "/supprimer")
    public String supprimer(@AuthenticationPrincipal UtilisateurConnecte moi,
                            @RequestParam(required = false) String id, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Long identifiant = ValidationUtil.identifiantOuNull(id);
        TypeAssuranceService.Suppression issue = identifiant == null
                ? TypeAssuranceService.Suppression.INTROUVABLE : service.supprimerGarantie(identifiant);
        switch (issue) {
            case INTROUVABLE -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            case UTILISEE -> redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur("Cette garantie est proposée"
                    + " par un type d'assurance ou couverte par un contrat : suppression impossible."));
            case SUPPRIMEE -> redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Garantie supprimée."));
        }
        return "redirect:" + RACINE;
    }

    /**
     * Toute autre adresse sous {@code /garanties} : 404, en GET comme en POST (sans ce point d'entrée, Spring
     * répondrait 405 à un POST sur une adresse connue seulement en GET).
     */
    @RequestMapping(value = RACINE + "/**", method = {RequestMethod.GET, RequestMethod.POST})
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private String enregistrer(HttpServletRequest request, HttpServletResponse response, Model model,
                               RedirectAttributes redirection, Long id) {
        FormulaireGarantie saisie = new FormulaireGarantie(request.getParameter("nom"),
                request.getParameter("description"));
        Map<String, String> erreurs = saisie.valider();
        Long enregistree = erreurs.isEmpty() ? service.enregistrerGarantie(id, saisie, erreurs) : null;
        if (enregistree == null) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return formulaire(model, id, saisie, erreurs);
        }
        redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes(id == null ? "Garantie créée." : "Garantie modifiée."));
        return "redirect:" + RACINE;
    }

    /** Garantie désignée par l'identifiant reçu ; 404 s'il est absent, invalide ou inconnu. */
    private Garantie garantieDemandee(String id) {
        Long identifiant = ValidationUtil.identifiantOuNull(id);
        Garantie garantie = identifiant == null ? null : service.trouverGarantie(identifiant);
        if (garantie == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return garantie;
    }

    private String formulaire(Model model, Long garantieId, FormulaireGarantie saisie, Map<String, String> erreurs) {
        model.addAttribute("garantieId", garantieId);
        model.addAttribute("formulaire", saisie);
        model.addAttribute("erreurs", erreurs);
        return vue(model, "formulaire", garantieId == null ? "Nouvelle garantie" : "Modifier la garantie");
    }

    private static String vue(Model model, String vue, String titre) {
        model.addAttribute("pageTitle", titre);
        model.addAttribute("activePage", PAGE_ACTIVE);
        return VUES + vue;
    }
}
