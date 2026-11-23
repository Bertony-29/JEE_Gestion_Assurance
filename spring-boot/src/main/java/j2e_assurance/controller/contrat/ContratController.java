package j2e_assurance.controller.contrat;

import j2e_assurance.dto.contrat.FormulaireContrat;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.contrat.ContratIntrouvableException;
import j2e_assurance.service.contrat.ContratService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Gestion des contrats côté agence (remplace {@code ContratServlet}). L'agent consulte, crée, modifie, change le
 * statut, renouvelle et gère les garanties ; l'administrateur consulte seulement (toute écriture : 403). Adresses :
 * GET {@code /contrats} (filtres {@code q}, {@code statut}, {@code typeId}, {@code clientId}),
 * GET et POST {@code /contrats/nouveau}, GET {@code /contrats/{id}},
 * GET et POST {@code /contrats/{id}/modifier} et {@code /contrats/{id}/renouveler},
 * POST {@code /contrats/{id}/activer|suspendre|reprendre|resilier|expirer},
 * POST {@code /contrats/{id}/garanties/ajouter|retirer} (paramètre {@code garantieId}).
 * Ordre des contrôles repris de la servlet : en GET, contrat absent (404) avant rôle insuffisant (403) ; en POST,
 * rôle d'agent exigé avant tout. Toute autre adresse sous {@code /contrats} en GET ou POST : 404.
 */
@Controller
public class ContratController {

    private static final String VUE_LISTE = "contrat/liste";
    private static final String VUE_DETAIL = "contrat/detail";
    private static final String VUE_FORMULAIRE = "contrat/formulaire";
    private static final String VUE_RENOUVELLEMENT = "contrat/renouvellement";

    private final ContratService service;

    /**
     * @param service règles métier des contrats
     */
    public ContratController(ContratService service) {
        this.service = service;
    }

    // ----- Lectures -----

    /**
     * Liste des contrats, avec recherche et filtres ; un filtre invalide est signalé et ignoré.
     *
     * @param moi      utilisateur connecté
     * @param q        texte cherché (numéro, nom ou prénom du client)
     * @param statut   statut exact
     * @param typeId   identifiant du type d'assurance
     * @param clientId identifiant du client
     * @param model    modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping({"/contrats", "/contrats/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String q, @RequestParam(required = false) String statut,
                        @RequestParam(required = false) String typeId,
                        @RequestParam(required = false) String clientId, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Map<String, String> erreurs = new LinkedHashMap<>();
        String terme = ValidationUtil.texteFacultatif(q, "q", 100, erreurs);
        StatutContrat statutChoisi = ValidationUtil.estVide(statut) ? null
                : ValidationUtil.enumeration(StatutContrat.class, statut, "statut", erreurs);
        Long typeIdChoisi = filtreIdentifiant(typeId, "typeId", erreurs);
        Long clientIdChoisi = filtreIdentifiant(clientId, "clientId", erreurs);

        model.addAttribute("contrats", service.rechercher(terme, statutChoisi, typeIdChoisi, clientIdChoisi));
        model.addAttribute("q", q);
        model.addAttribute("statutChoisi", statutChoisi == null ? "" : statutChoisi.name());
        model.addAttribute("typeIdChoisi", typeIdChoisi);
        model.addAttribute("clientIdChoisi", clientIdChoisi);
        model.addAttribute("statuts", StatutContrat.values());
        model.addAttribute("types", service.tousLesTypes());
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("peutEcrire", estAgent(moi));
        return afficher(model, VUE_LISTE, "Contrats");
    }

    /**
     * Formulaire de création (agent seulement), avec le client présélectionné si {@code clientId} est donné.
     *
     * @param moi      utilisateur connecté
     * @param clientId client présélectionné
     * @param model    modèle de la vue
     * @return la vue du formulaire
     */
    @GetMapping("/contrats/nouveau")
    public String afficherCreation(@AuthenticationPrincipal UtilisateurConnecte moi,
                                   @RequestParam(required = false) String clientId, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        return afficherFormulaire(model, null,
                new FormulaireContrat(clientId, null, null, null, null, null), new LinkedHashMap<>());
    }

    /**
     * Fiche d'un contrat ; identifiant illisible ou inconnu : 404.
     *
     * @param moi   utilisateur connecté
     * @param id    identifiant du contrat
     * @param model modèle de la vue
     * @return la vue de la fiche
     */
    @GetMapping("/contrats/{id}")
    public String detail(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Contrat contrat = exigerContrat(id);
        Contrat renouvellement = service.renouvellementDe(contrat.getId()).orElse(null);
        StatutContrat statut = contrat.getStatut();
        model.addAttribute("contrat", contrat);
        model.addAttribute("garantiesDisponibles", service.garantiesDisponibles(contrat));
        model.addAttribute("renouvellement", renouvellement);
        model.addAttribute("peutEcrire", estAgent(moi));
        model.addAttribute("peutExpirer", statut == StatutContrat.ACTIF && contrat.getDateFin().isBefore(LocalDate.now()));
        model.addAttribute("peutRenouveler", renouvellement == null
                && (statut == StatutContrat.ACTIF || statut == StatutContrat.EXPIRE));
        return afficher(model, VUE_DETAIL, "Contrat " + contrat.getNumero());
    }

    /**
     * Formulaire de modification d'un contrat en attente ; un contrat dans un autre statut renvoie à sa fiche avec
     * un message. Contrat absent (404) vérifié avant le rôle (403).
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du contrat
     * @param model       modèle de la vue
     * @param redirection message pour la page suivante
     * @return la vue du formulaire, ou la redirection vers la fiche
     */
    @GetMapping("/contrats/{id}/modifier")
    public String afficherModification(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                                       Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Contrat contrat = exigerContrat(id);
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        if (contrat.isModifiable()) {
            return afficherFormulaire(model, contrat, formulaireDepuis(contrat), new LinkedHashMap<>());
        }
        redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur("Seul un contrat en attente peut être modifié."));
        return redirigerDetail(contrat.getId());
    }

    /**
     * Formulaire de renouvellement d'un contrat actif ou expiré ; un contrat dans un autre statut renvoie à sa fiche
     * avec un message. Contrat absent (404) vérifié avant le rôle (403).
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du contrat
     * @param model       modèle de la vue
     * @param redirection message pour la page suivante
     * @return la vue du formulaire, ou la redirection vers la fiche
     */
    @GetMapping("/contrats/{id}/renouveler")
    public String afficherRenouvellement(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                                         Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Contrat contrat = exigerContrat(id);
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        if (contrat.getStatut() == StatutContrat.ACTIF || contrat.getStatut() == StatutContrat.EXPIRE) {
            return afficherRenouvellement(model, contrat, formulaireRenouvellement(contrat), new LinkedHashMap<>());
        }
        redirection.addFlashAttribute(Flash.ATTRIBUT,
                Flash.erreur("Seul un contrat actif ou expiré peut être renouvelé."));
        return redirigerDetail(contrat.getId());
    }

    // ----- Écritures -----

    /**
     * Création d'un contrat ; saisie refusée : formulaire réaffiché avec les messages.
     *
     * @param moi         utilisateur connecté
     * @param request     requête (champs du formulaire, dont {@code garantieIds} multiple)
     * @param model       modèle de la vue
     * @param redirection message pour la page suivante
     * @return la redirection vers la fiche du contrat créé, ou le formulaire
     */
    @PostMapping("/contrats/nouveau")
    public String creer(@AuthenticationPrincipal UtilisateurConnecte moi, HttpServletRequest request, Model model,
                        RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        FormulaireContrat form = lireFormulaire(request);
        Map<String, String> erreurs = form.validerCreation();
        if (erreurs.isEmpty()) {
            try {
                Contrat contrat = service.creer(form.getClientIdValeur(), form.getTypeIdValeur(),
                        form.getDateDebutValeur(), form.getDateFinValeur(), form.getPrimeValeur(),
                        form.getGarantieIdsValeur());
                redirection.addFlashAttribute(Flash.ATTRIBUT,
                        Flash.succes("Contrat " + contrat.getNumero() + " créé (en attente)."));
                return redirigerDetail(contrat.getId());
            } catch (RegleMetierException e) {
                erreurs.put("global", message(e));
            }
        }
        return afficherFormulaire(model, null, form, erreurs);
    }

    /**
     * Modification des dates et de la prime ; saisie ou règle refusée : formulaire réaffiché.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du contrat
     * @param request     requête (champs du formulaire et {@code version})
     * @param model       modèle de la vue
     * @param redirection message pour la page suivante
     * @return la redirection vers la fiche, ou le formulaire
     */
    @PostMapping("/contrats/{id}/modifier")
    public String modifier(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                           HttpServletRequest request, Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        Long contratId = identifiantOu404(id);
        FormulaireContrat form = lireFormulaire(request);
        Map<String, String> erreurs = form.validerPeriodeEtPrime();
        if (erreurs.isEmpty()) {
            try {
                service.modifier(contratId, lireVersion(request), form.getDateDebutValeur(), form.getDateFinValeur(),
                        form.getPrimeValeur());
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Contrat modifié."));
                return redirigerDetail(contratId);
            } catch (RegleMetierException e) {
                erreurs.put("global", message(e));
            }
        }
        Contrat contrat = service.detail(contratId).orElseThrow(ContratController::introuvable);
        return afficherFormulaire(model, contrat, form, erreurs);
    }

    /**
     * Renouvellement ; saisie ou règle refusée : formulaire réaffiché.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du contrat à renouveler
     * @param request     requête (champs du formulaire et {@code version})
     * @param model       modèle de la vue
     * @param redirection message pour la page suivante
     * @return la redirection vers la fiche du nouveau contrat, ou le formulaire
     */
    @PostMapping("/contrats/{id}/renouveler")
    public String renouveler(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                             HttpServletRequest request, Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        Long contratId = identifiantOu404(id);
        FormulaireContrat form = lireFormulaire(request);
        Map<String, String> erreurs = form.validerPeriodeEtPrime();
        if (erreurs.isEmpty()) {
            try {
                Contrat nouveau = service.renouveler(contratId, lireVersion(request), form.getDateDebutValeur(),
                        form.getDateFinValeur(), form.getPrimeValeur());
                redirection.addFlashAttribute(Flash.ATTRIBUT,
                        Flash.succes("Contrat renouvelé : nouveau contrat " + nouveau.getNumero() + " (en attente)."));
                return redirigerDetail(nouveau.getId());
            } catch (RegleMetierException e) {
                erreurs.put("global", message(e));
            }
        }
        Contrat contrat = service.detail(contratId).orElseThrow(ContratController::introuvable);
        return afficherRenouvellement(model, contrat, form, erreurs);
    }

    /**
     * Changement de statut ; le résultat (succès ou refus) est montré sur la fiche.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du contrat
     * @param action      activer, suspendre, reprendre, resilier ou expirer
     * @param version     version lue dans la page (absente ou illisible : pas de contrôle)
     * @param redirection message pour la page suivante
     * @return la redirection vers la fiche
     */
    @PostMapping("/contrats/{id}/{action:activer|suspendre|reprendre|resilier|expirer}")
    public String changerStatut(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                                @PathVariable String action, @RequestParam(required = false) String version,
                                RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        Long contratId = identifiantOu404(id);
        Long versionLue = lireVersion(version);
        try {
            String message = switch (action) {
                case "activer" -> {
                    Contrat active = service.activer(contratId, versionLue);
                    int nb = Paiement.nombreMensualites(active.getDateDebut(), active.getDateFin());
                    yield "Contrat activé : échéancier de " + nb + (nb > 1 ? " mensualités" : " mensualité")
                            + " créé.";
                }
                case "suspendre" -> {
                    service.suspendre(contratId, versionLue);
                    yield "Contrat suspendu.";
                }
                case "reprendre" -> {
                    service.reprendre(contratId, versionLue);
                    yield "Contrat repris : il est de nouveau actif.";
                }
                case "resilier" -> {
                    service.resilier(contratId, versionLue);
                    yield "Contrat résilié : les échéances non payées sont annulées"
                            + " (aucune pour un contrat encore en attente).";
                }
                default -> {
                    service.expirer(contratId, versionLue, LocalDate.now());
                    yield "Contrat expiré.";
                }
            };
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes(message));
        } catch (RegleMetierException e) {
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur(message(e)));
        }
        return redirigerDetail(contratId);
    }

    /**
     * Ajout ou retrait d'une garantie ; le résultat est montré sur la fiche.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du contrat
     * @param operation   ajouter ou retirer
     * @param garantieId  garantie choisie
     * @param version     version lue dans la page (absente ou illisible : pas de contrôle)
     * @param redirection message pour la page suivante
     * @return la redirection vers la fiche
     */
    @PostMapping("/contrats/{id}/garanties/{operation:ajouter|retirer}")
    public String changerGarantie(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                                  @PathVariable String operation, @RequestParam(required = false) String garantieId,
                                  @RequestParam(required = false) String version, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        Long contratId = identifiantOu404(id);
        Long garantie = ValidationUtil.identifiant(garantieId, "garantieId", new LinkedHashMap<>());
        if (garantie == null) {
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur("Choisissez une garantie."));
        } else {
            try {
                if ("ajouter".equals(operation)) {
                    service.ajouterGarantie(contratId, lireVersion(version), garantie);
                    redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Garantie ajoutée au contrat."));
                } else {
                    service.retirerGarantie(contratId, lireVersion(version), garantie);
                    redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Garantie retirée du contrat."));
                }
            } catch (RegleMetierException e) {
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.erreur(message(e)));
            }
        }
        return redirigerDetail(contratId);
    }

    /**
     * Toute autre adresse sous {@code /contrats} en GET ou POST : 404, comme la servlet.
     */
    @RequestMapping(value = "/contrats/**", method = {RequestMethod.GET, RequestMethod.POST})
    public void inconnue() {
        throw introuvable();
    }

    // ----- Outils -----

    private String afficherFormulaire(Model model, Contrat contrat, FormulaireContrat form,
                                      Map<String, String> erreurs) {
        model.addAttribute("mode", contrat == null ? "creation" : "modification");
        model.addAttribute("contrat", contrat);
        model.addAttribute("form", form);
        model.addAttribute("erreurs", erreurs);
        if (contrat == null) {
            model.addAttribute("clients", service.clientsActifs());
            model.addAttribute("types", service.typesActifs());
        }
        return afficher(model, VUE_FORMULAIRE,
                contrat == null ? "Nouveau contrat" : "Modifier le contrat " + contrat.getNumero());
    }

    private String afficherRenouvellement(Model model, Contrat contrat, FormulaireContrat form,
                                          Map<String, String> erreurs) {
        model.addAttribute("contrat", contrat);
        model.addAttribute("form", form);
        model.addAttribute("erreurs", erreurs);
        return afficher(model, VUE_RENOUVELLEMENT, "Renouveler le contrat " + contrat.getNumero());
    }

    private static String afficher(Model model, String vue, String titre) {
        model.addAttribute("pageTitle", titre);
        model.addAttribute("activePage", "contrats");
        return vue;
    }

    private static boolean estAgent(UtilisateurConnecte moi) {
        return UtilisateurConnecte.AGENT.equals(moi.role());
    }

    private Contrat exigerContrat(String id) {
        Long contratId = ValidationUtil.identifiantOuNull(id);
        Contrat contrat = contratId == null ? null : service.detail(contratId).orElse(null);
        if (contrat == null) {
            throw introuvable();
        }
        return contrat;
    }

    private static Long identifiantOu404(String id) {
        Long contratId = ValidationUtil.identifiantOuNull(id);
        if (contratId == null) {
            throw introuvable();
        }
        return contratId;
    }

    private static ResponseStatusException introuvable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    /**
     * Message d'un refus à montrer à l'agent. Un contrat introuvable n'en est pas un : il devient un 404.
     */
    private static String message(RegleMetierException e) {
        if (e instanceof ContratIntrouvableException) {
            throw introuvable();
        }
        return e.getMessage();
    }

    private static FormulaireContrat lireFormulaire(HttpServletRequest request) {
        return new FormulaireContrat(request.getParameter("clientId"), request.getParameter("typeId"),
                request.getParameter("dateDebut"), request.getParameter("dateFin"), request.getParameter("prime"),
                request.getParameterValues("garantieIds"));
    }

    private static FormulaireContrat formulaireDepuis(Contrat contrat) {
        return new FormulaireContrat(String.valueOf(contrat.getClient().getId()),
                String.valueOf(contrat.getTypeAssuranceId()), contrat.getDateDebut().toString(),
                contrat.getDateFin().toString(), contrat.getPrime().toPlainString(), null);
    }

    private static FormulaireContrat formulaireRenouvellement(Contrat contrat) {
        LocalDate debut = contrat.getDateFin().plusDays(1);
        return new FormulaireContrat(null, null, debut.toString(), debut.plusYears(1).minusDays(1).toString(),
                contrat.getPrime().toPlainString(), null);
    }

    private static Long lireVersion(HttpServletRequest request) {
        return lireVersion(request.getParameter("version"));
    }

    /** Version cachée du formulaire ; absente ou illisible : pas de contrôle (le verrou JPA reste actif). */
    private static Long lireVersion(String valeur) {
        if (ValidationUtil.estVide(valeur)) {
            return null;
        }
        try {
            return Long.valueOf(valeur.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long filtreIdentifiant(String valeur, String champ, Map<String, String> erreurs) {
        return ValidationUtil.estVide(valeur) ? null : ValidationUtil.identifiant(valeur, champ, erreurs);
    }

    private static String redirigerDetail(Long id) {
        return "redirect:/contrats/" + id;
    }
}
