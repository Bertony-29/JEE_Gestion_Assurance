package j2e_assurance.controller.typeassurance;

import j2e_assurance.dto.typeassurance.FormulaireTypeAssurance;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.typeassurance.CalculPrime;
import j2e_assurance.service.typeassurance.RegistreCalculsPrime;
import j2e_assurance.service.typeassurance.TypeAssuranceService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Comparator;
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
 * Gestion des types d'assurance par l'administrateur (remplace {@code TypesAssuranceServlet}, sujet 2.3) : liste,
 * détail avec la prime indicative, création, modification avec les garanties disponibles, activation, suppression.
 * GET : {@code /admin/types-assurance}, {@code /detail?id=}, {@code /nouveau}, {@code /modifier?id=}.
 * POST : {@code /nouveau}, {@code /modifier}, {@code /activer}, {@code /supprimer}. Toute autre adresse sous
 * {@code /admin/types-assurance}, en GET ou en POST : 404. Formulaire refusé : statut 400 et formulaire réaffiché
 * avec les erreurs.
 */
@Controller
public class TypesAssuranceController {

    private static final String RACINE = "/admin/types-assurance";
    private static final String VUES = "typeassurance/";
    private static final String PAGE_ACTIVE = "types-assurance";

    private final TypeAssuranceService service;

    /**
     * @param service règles métier des types d'assurance et des garanties
     */
    public TypesAssuranceController(TypeAssuranceService service) {
        this.service = service;
    }

    /**
     * Liste de tous les types, actifs ou non.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping({RACINE, RACINE + "/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        model.addAttribute("types", service.listerTypes());
        return vue(model, "liste", "Types d'assurance");
    }

    /**
     * Détail d'un type avec ses garanties et sa prime indicative ; identifiant absent, invalide ou inconnu : 404.
     *
     * @param moi   utilisateur connecté
     * @param id    identifiant du type
     * @param model modèle de la vue
     * @return la vue du détail
     */
    @GetMapping(RACINE + "/detail")
    public String detail(@AuthenticationPrincipal UtilisateurConnecte moi,
                         @RequestParam(required = false) String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        TypeAssurance type = typeDemande(id);
        CalculPrime calcul = RegistreCalculsPrime.pour(type);
        List<Garantie> garanties = type.getGaranties().stream()
                .sorted(Comparator.comparing(Garantie::getNom))
                .toList();
        model.addAttribute("type", type);
        model.addAttribute("garanties", garanties);
        model.addAttribute("primeIndicative", calcul.calculer(type));
        model.addAttribute("explicationPrime", calcul.explication());
        model.addAttribute("calculPropre", RegistreCalculsPrime.estConnu(type.getCode()));
        return vue(model, "detail", type.getNom());
    }

    /**
     * Formulaire de création.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue du formulaire vide
     */
    @GetMapping(RACINE + "/nouveau")
    public String afficherNouveau(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        return formulaire(model, null, new FormulaireTypeAssurance(null, null, null, null, null),
                new LinkedHashMap<>());
    }

    /**
     * Formulaire de modification prérempli ; identifiant absent, invalide ou inconnu : 404.
     *
     * @param moi   utilisateur connecté
     * @param id    identifiant du type
     * @param model modèle de la vue
     * @return la vue du formulaire
     */
    @GetMapping(RACINE + "/modifier")
    public String afficherModification(@AuthenticationPrincipal UtilisateurConnecte moi,
                                       @RequestParam(required = false) String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        TypeAssurance type = typeDemande(id);
        return formulaire(model, type.getId(), FormulaireTypeAssurance.depuis(type), new LinkedHashMap<>());
    }

    /**
     * Crée un type puis ouvre son détail ; saisie refusée : statut 400 et formulaire réaffiché.
     *
     * @param moi         utilisateur connecté
     * @param request     requête (champs du formulaire)
     * @param response    réponse en cours
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers le détail, ou le formulaire avec les erreurs
     */
    @PostMapping(RACINE + "/nouveau")
    public String creer(@AuthenticationPrincipal UtilisateurConnecte moi, HttpServletRequest request,
                        HttpServletResponse response, Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        return enregistrer(request, response, model, redirection, null);
    }

    /**
     * Modifie un type puis ouvre son détail ; type inconnu : 404 ; saisie refusée : statut 400 et formulaire
     * réaffiché. L'identifiant se lit par {@code request.getParameter} : le formulaire l'envoie deux fois (adresse
     * et champ caché) et la servlet d'origine gardait la première valeur.
     *
     * @param moi         utilisateur connecté
     * @param request     requête (champs du formulaire)
     * @param response    réponse en cours
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @return la redirection vers le détail, ou le formulaire avec les erreurs
     */
    @PostMapping(RACINE + "/modifier")
    public String modifier(@AuthenticationPrincipal UtilisateurConnecte moi, HttpServletRequest request,
                           HttpServletResponse response, Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        TypeAssurance type = typeDemande(request.getParameter("id"));
        return enregistrer(request, response, model, redirection, type.getId());
    }

    /**
     * Active ou désactive un type ; {@code actif} autre que true ou false : 400 ; type inconnu : 404.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du type
     * @param actif       {@code true} ou {@code false}
     * @param redirection message flash de la page suivante
     * @return la redirection vers le détail
     */
    @PostMapping(RACINE + "/activer")
    public String activer(@AuthenticationPrincipal UtilisateurConnecte moi,
                          @RequestParam(required = false) String id,
                          @RequestParam(required = false) String actif, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Long identifiant = ValidationUtil.identifiantOuNull(id);
        if (!"true".equals(actif) && !"false".equals(actif)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paramètre actif attendu : true ou false.");
        }
        if (identifiant == null || !service.changerActivation(identifiant, Boolean.parseBoolean(actif))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        redirection.addFlashAttribute(Flash.ATTRIBUT,
                Flash.succes("true".equals(actif) ? "Type d'assurance activé." : "Type d'assurance désactivé."));
        return redirectionDetail(identifiant);
    }

    /**
     * Supprime un type ; inconnu : 404 ; utilisé par un contrat : message sur son détail.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du type
     * @param redirection message flash de la page suivante
     * @return la redirection vers la liste, ou vers le détail si le type est utilisé
     */
    @PostMapping(RACINE + "/supprimer")
    public String supprimer(@AuthenticationPrincipal UtilisateurConnecte moi,
                            @RequestParam(required = false) String id, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.ADMIN);
        Long identifiant = ValidationUtil.identifiantOuNull(id);
        TypeAssuranceService.Suppression issue = identifiant == null
                ? TypeAssuranceService.Suppression.INTROUVABLE : service.supprimerType(identifiant);
        switch (issue) {
            case INTROUVABLE -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            case UTILISEE -> {
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur("Ce type d'assurance est utilisé par au"
                        + " moins un contrat : suppression impossible. Vous pouvez le désactiver."));
                return redirectionDetail(identifiant);
            }
            case SUPPRIMEE -> redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Type d'assurance supprimé."));
        }
        return "redirect:" + RACINE;
    }

    /**
     * Toute autre adresse sous {@code /admin/types-assurance} : 404, en GET comme en POST (sans ce point d'entrée,
     * Spring répondrait 405 à un POST sur une adresse connue seulement en GET).
     */
    @RequestMapping(value = RACINE + "/**", method = {RequestMethod.GET, RequestMethod.POST})
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private String enregistrer(HttpServletRequest request, HttpServletResponse response, Model model,
                               RedirectAttributes redirection, Long id) {
        FormulaireTypeAssurance saisie = new FormulaireTypeAssurance(request.getParameter("nom"),
                request.getParameter("description"), request.getParameter("prixBase"), request.getParameter("code"),
                request.getParameterValues("garanties"));
        Map<String, String> erreurs = saisie.valider();
        Long enregistre = erreurs.isEmpty() ? service.enregistrerType(id, saisie, erreurs) : null;
        if (enregistre == null) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return formulaire(model, id, saisie, erreurs);
        }
        redirection.addFlashAttribute(Flash.ATTRIBUT,
                Flash.succes(id == null ? "Type d'assurance créé." : "Type d'assurance modifié."));
        return redirectionDetail(enregistre);
    }

    /** Type désigné par l'identifiant reçu ; 404 s'il est absent, invalide ou inconnu. */
    private TypeAssurance typeDemande(String id) {
        Long identifiant = ValidationUtil.identifiantOuNull(id);
        TypeAssurance type = identifiant == null ? null : service.trouverType(identifiant);
        if (type == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return type;
    }

    private String formulaire(Model model, Long typeId, FormulaireTypeAssurance saisie, Map<String, String> erreurs) {
        model.addAttribute("typeId", typeId);
        model.addAttribute("formulaire", saisie);
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("garanties", service.listerGaranties());
        return vue(model, "formulaire", typeId == null ? "Nouveau type d'assurance" : "Modifier le type d'assurance");
    }

    private static String vue(Model model, String vue, String titre) {
        model.addAttribute("pageTitle", titre);
        model.addAttribute("activePage", PAGE_ACTIVE);
        return VUES + vue;
    }

    private static String redirectionDetail(Long id) {
        return "redirect:" + RACINE + "/detail?id=" + id;
    }
}
