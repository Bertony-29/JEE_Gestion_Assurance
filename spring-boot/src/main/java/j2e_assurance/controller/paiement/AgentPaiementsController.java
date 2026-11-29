package j2e_assurance.controller.paiement;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.repository.paiement.PaiementRepository;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.paiement.EcheancierService;
import j2e_assurance.service.paiement.PaiementService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Paiements côté agent et administrateur (remplace {@code AgentPaiementsServlet}, {@code AgentEnregistrerServlet},
 * {@code AgentAnnulerServlet} et {@code AgentGenererServlet}).
 *
 * <ul>
 *   <li>{@code GET /paiements?filtre=&contratId=} : sans {@code contratId}, tous les paiements selon le filtre (par
 *       défaut {@code attente}) ; avec {@code contratId}, l'échéancier complet du contrat, et le bouton de génération
 *       s'il n'a aucune échéance due ou payée. Contrat inconnu : 404. La page ne fait que lire : les retards sont
 *       marqués en tâche de fond.</li>
 *   <li>{@code POST /paiements/enregistrer} ({@code id}, {@code mode}, {@code date}) : règlement d'une échéance.</li>
 *   <li>{@code POST /paiements/annuler} ({@code id}) : annulation d'une échéance encore due.</li>
 *   <li>{@code POST /paiements/generer} ({@code contratId}) : génération de l'échéancier d'un contrat ACTIF.</li>
 * </ul>
 *
 * <p>Après une action réussie : message flash et redirection vers la liste d'origine (même filtre, même contrat).
 * Saisie refusée : la liste est réaffichée avec le statut 400 et les messages. Les trois adresses d'action ne
 * répondent qu'en POST : un GET reçoit 405, comme les servlets d'origine.</p>
 */
@Controller
public class AgentPaiementsController {

    private static final String VUE = "paiement/agent-liste";

    /** Format des dates dans les messages, le même que sur la page. */
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PaiementService service;

    /**
     * @param service règles et lectures des paiements
     */
    public AgentPaiementsController(PaiementService service) {
        this.service = service;
    }

    /**
     * Affiche la liste des paiements ou l'échéancier d'un contrat.
     *
     * @param moi       utilisateur connecté
     * @param filtre    filtre de la liste ({@code tout}, {@code effectues}, {@code attente}, {@code echeances})
     * @param contratId contrat de l'échéancier, facultatif
     * @param model     modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping("/paiements")
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String filtre,
                        @RequestParam(required = false) String contratId, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        return afficher(filtre, contratId, new LinkedHashMap<>(), model);
    }

    /**
     * Enregistre le règlement d'une échéance (date ni future, ni antérieure au début du contrat).
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du paiement
     * @param mode        mode de paiement
     * @param date        date du règlement (AAAA-MM-JJ)
     * @param filtre      filtre de la liste d'origine
     * @param contratId   contrat de la liste d'origine, facultatif
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @param response    réponse, pour le statut 400 d'une saisie refusée
     * @return la redirection vers la liste, ou la liste avec les erreurs
     */
    @PostMapping("/paiements/enregistrer")
    public String enregistrer(@AuthenticationPrincipal UtilisateurConnecte moi,
                              @RequestParam(required = false) String id,
                              @RequestParam(required = false) String mode,
                              @RequestParam(required = false) String date,
                              @RequestParam(required = false) String filtre,
                              @RequestParam(required = false) String contratId,
                              Model model, RedirectAttributes redirection, HttpServletResponse response) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long paiementId = ValidationUtil.identifiant(id, "Paiement", erreurs);
        ModePaiement modePaiement = ValidationUtil.enumeration(ModePaiement.class, mode, "Mode de paiement", erreurs);
        LocalDate datePaiement = ValidationUtil.date(date, "Date de paiement", erreurs);
        if (datePaiement != null && paiementId != null) {
            String erreurDate = erreurDatePaiement(datePaiement, debutDuContrat(paiementId), LocalDate.now());
            if (erreurDate != null) {
                erreurs.put("Date de paiement", erreurDate);
            }
        }

        if (erreurs.isEmpty()) {
            try {
                service.payer(paiementId, modePaiement, datePaiement);
                redirection.addFlashAttribute(Flash.ATTRIBUT,
                        Flash.succes("Le paiement n° " + paiementId + " a été enregistré."));
                return "redirect:" + urlListe(filtre, contratId);
            } catch (IllegalArgumentException | IllegalStateException e) {
                erreurs.put("", e.getMessage());
            }
        }

        model.addAttribute("ligneEnErreur", paiementId);
        model.addAttribute("modeSaisi", mode);
        model.addAttribute("dateSaisie", date);
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        return afficher(filtre, contratId, erreurs, model);
    }

    /**
     * Annule une échéance encore due ; un paiement PAYE ou déjà ANNULE est refusé avec un message.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du paiement
     * @param filtre      filtre de la liste d'origine
     * @param contratId   contrat de la liste d'origine, facultatif
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @param response    réponse, pour le statut 400 d'un refus
     * @return la redirection vers la liste, ou la liste avec les erreurs
     */
    @PostMapping("/paiements/annuler")
    public String annuler(@AuthenticationPrincipal UtilisateurConnecte moi,
                          @RequestParam(required = false) String id,
                          @RequestParam(required = false) String filtre,
                          @RequestParam(required = false) String contratId,
                          Model model, RedirectAttributes redirection, HttpServletResponse response) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long paiementId = ValidationUtil.identifiant(id, "Paiement", erreurs);

        if (erreurs.isEmpty()) {
            try {
                service.annuler(paiementId);
                redirection.addFlashAttribute(Flash.ATTRIBUT,
                        Flash.succes("Le paiement n° " + paiementId + " a été annulé."));
                return "redirect:" + urlListe(filtre, contratId);
            } catch (IllegalArgumentException | IllegalStateException e) {
                erreurs.put("", e.getMessage());
            }
        }

        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        return afficher(filtre, contratId, erreurs, model);
    }

    /**
     * Génère l'échéancier d'un contrat (une mensualité par mois couvert). Contrat inconnu : 404. Deux refus,
     * affichés comme une erreur (statut 400) : le contrat a déjà un échéancier, payé ou dû, ou il n'est pas ACTIF.
     *
     * @param moi         utilisateur connecté
     * @param contratId   identifiant du contrat
     * @param filtre      filtre de la liste d'origine
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @param response    réponse, pour le statut 400 d'un refus
     * @return la redirection vers l'échéancier, ou la liste avec les erreurs
     */
    @PostMapping("/paiements/generer")
    public String generer(@AuthenticationPrincipal UtilisateurConnecte moi,
                          @RequestParam(required = false) String contratId,
                          @RequestParam(required = false) String filtre,
                          Model model, RedirectAttributes redirection, HttpServletResponse response) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long id = ValidationUtil.identifiant(contratId, "Contrat", erreurs);
        if (!erreurs.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return afficher(filtre, contratId, erreurs, model);
        }

        Contrat contrat = service.chargerContrat(id);
        if (contrat == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        try {
            List<Paiement> crees = service.genererEcheances(contrat);
            if (!crees.isEmpty()) {
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes(crees.size()
                        + " échéances ont été générées pour le contrat " + contrat.getNumero() + "."));
                return "redirect:" + urlListe(filtre, contratId);
            }
            erreurs.put("", "Le contrat " + contrat.getNumero()
                    + " a déjà un échéancier (échéances payées ou dues) : rien n'a été généré.");
        } catch (IllegalStateException e) {
            erreurs.put("", e.getMessage());
        }

        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        return afficher(filtre, contratId, erreurs, model);
    }

    /**
     * Règle de la date saisie par l'agent : ni dans le futur, ni avant le début du contrat (ce qui écarte aussi les
     * années que la base ne sait pas ranger).
     *
     * @param date         date saisie
     * @param debutContrat début du contrat de l'échéance, ou {@code null} si l'échéance est introuvable
     * @param aujourdHui   date du jour
     * @return le message d'erreur, ou {@code null} si la date est acceptée
     */
    static String erreurDatePaiement(LocalDate date, LocalDate debutContrat, LocalDate aujourdHui) {
        if (date.isAfter(aujourdHui)) {
            return "La date de paiement ne peut pas être dans le futur.";
        }
        if (debutContrat != null && date.isBefore(debutContrat)) {
            return "La date de paiement ne peut pas précéder le début du contrat ("
                    + debutContrat.format(FORMAT_DATE) + ").";
        }
        return null;
    }

    /**
     * Prépare et affiche la liste agent, aussi après une action refusée. Contrat inconnu : 404.
     *
     * @param erreurs erreurs à afficher en haut de la page (vide si aucune)
     */
    private String afficher(String filtreRecu, String contratIdRecu, Map<String, String> erreurs, Model model) {
        String filtre = PaiementService.lireFiltre(filtreRecu, PaiementRepository.FILTRE_ATTENTE);
        Long contratId = lireContratId(contratIdRecu, erreurs);

        Contrat contrat = null;
        if (contratId != null) {
            contrat = service.chargerContrat(contratId);
            if (contrat == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
        }
        List<Paiement> paiements = service.trouverPourAgent(filtre, contratId);
        boolean peutGenerer = contrat != null
                && EcheancierService.peutRecevoirEcheances(contrat)
                && paiements.stream().allMatch(p -> p.getStatut() == StatutPaiement.ANNULE);

        model.addAttribute("filtre", filtre);
        model.addAttribute("contrat", contrat);
        model.addAttribute("paiements", paiements);
        model.addAttribute("totaux", EcheancierService.totaux(paiements));
        model.addAttribute("peutGenerer", peutGenerer);
        model.addAttribute("modes", ModePaiement.values());
        model.addAttribute("aujourdhui", LocalDate.now().toString());
        model.addAttribute("nomsTypes", service.nomsTypesAssurance());
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("pageTitle", contrat == null ? "Paiements" : "Échéancier du contrat " + contrat.getNumero());
        model.addAttribute("activePage", "paiements");
        return VUE;
    }

    /**
     * Lit le paramètre facultatif {@code contratId}.
     *
     * @param erreurs reçoit un message si la valeur est saisie mais invalide
     * @return l'identifiant, ou {@code null} s'il est absent ou invalide
     */
    private static Long lireContratId(String valeur, Map<String, String> erreurs) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        return ValidationUtil.identifiant(valeur, "Contrat", erreurs);
    }

    /**
     * Adresse de retour après une action réussie : la liste avec le même filtre et le même contrat, construite
     * uniquement à partir de valeurs validées.
     */
    private static String urlListe(String filtreRecu, String contratIdRecu) {
        Long contratId = lireContratId(contratIdRecu, new HashMap<>());
        String filtre = PaiementService.lireFiltre(filtreRecu, PaiementRepository.FILTRE_ATTENTE);
        return "/paiements?filtre=" + filtre + (contratId != null ? "&contratId=" + contratId : "");
    }

    /** Début du contrat de l'échéance, ou {@code null} si l'échéance ou son contrat est introuvable. */
    private LocalDate debutDuContrat(Long paiementId) {
        Paiement paiement = service.trouverParId(paiementId);
        Contrat contrat = paiement == null ? null : service.chargerContrat(paiement.getContrat().getId());
        return contrat == null ? null : contrat.getDateDebut();
    }
}
