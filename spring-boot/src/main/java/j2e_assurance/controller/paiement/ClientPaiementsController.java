package j2e_assurance.controller.paiement;

import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.repository.paiement.PaiementRepository;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.paiement.EcheancierService;
import j2e_assurance.service.paiement.PaiementService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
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
 * Page « Mes paiements » du client connecté (remplace {@code ClientPaiementsServlet} et {@code ClientPayerServlet}) :
 * {@code GET /espace-client/paiements?filtre=} (par défaut {@code tout}) et {@code POST /espace-client/paiements/payer}
 * ({@code id}, {@code mode}), règlement simulé à la date du jour.
 *
 * <p>L'identifiant du client vient toujours de la session, jamais d'un paramètre ; un paiement d'un autre client
 * reçoit 403. Saisie refusée : la liste est réaffichée avec le statut 400 et les messages ; règlement accepté :
 * message flash et redirection (POST-redirect-GET). La page ne fait que lire : les retards sont marqués en tâche de
 * fond. {@code GET /espace-client/paiements/payer} reçoit 405, comme la servlet d'origine.</p>
 */
@Controller
public class ClientPaiementsController {

    private static final String VUE = "paiement/client-liste";

    private final PaiementService service;

    /**
     * @param service règles et lectures des paiements
     */
    public ClientPaiementsController(PaiementService service) {
        this.service = service;
    }

    /**
     * Affiche les paiements du client connecté.
     *
     * @param moi    utilisateur connecté
     * @param filtre filtre de la liste ({@code tout}, {@code effectues}, {@code attente}, {@code echeances})
     * @param model  modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping("/espace-client/paiements")
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String filtre, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        return afficher(moi, filtre, new LinkedHashMap<>(), model);
    }

    /**
     * Règle une échéance du client connecté à la date du jour.
     *
     * @param moi         utilisateur connecté
     * @param id          identifiant du paiement
     * @param mode        mode de paiement
     * @param filtre      filtre de la liste d'origine
     * @param model       modèle de la vue
     * @param redirection message flash de la page suivante
     * @param response    réponse, pour le statut 400 d'une saisie refusée
     * @return la redirection vers la liste, ou la liste avec les erreurs
     */
    @PostMapping("/espace-client/paiements/payer")
    public String payer(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String id,
                        @RequestParam(required = false) String mode,
                        @RequestParam(required = false) String filtre,
                        Model model, RedirectAttributes redirection, HttpServletResponse response) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long paiementId = ValidationUtil.identifiant(id, "Paiement", erreurs);
        ModePaiement modePaiement = ValidationUtil.enumeration(ModePaiement.class, mode, "Mode de paiement", erreurs);

        if (paiementId != null && !service.appartientAuClient(paiementId, moi.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        if (erreurs.isEmpty()) {
            try {
                service.payer(paiementId, modePaiement, LocalDate.now());
                redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Votre paiement a bien été enregistré."));
                return "redirect:/espace-client/paiements?filtre="
                        + PaiementService.lireFiltre(filtre, PaiementRepository.FILTRE_TOUT);
            } catch (IllegalArgumentException | IllegalStateException e) {
                erreurs.put("", e.getMessage());
            }
        }

        model.addAttribute("ligneEnErreur", paiementId);
        model.addAttribute("modeSaisi", mode);
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        return afficher(moi, filtre, erreurs, model);
    }

    /**
     * Prépare et affiche la liste du client connecté, aussi après un règlement refusé.
     *
     * @param erreurs erreurs à afficher en haut de la page (vide si aucune)
     */
    private String afficher(UtilisateurConnecte moi, String filtreRecu, Map<String, String> erreurs, Model model) {
        String filtre = PaiementService.lireFiltre(filtreRecu, PaiementRepository.FILTRE_TOUT);
        List<Paiement> paiements = service.trouverParClient(moi.id(), filtre);

        model.addAttribute("filtre", filtre);
        model.addAttribute("paiements", paiements);
        model.addAttribute("totaux", EcheancierService.totaux(paiements));
        model.addAttribute("modes", ModePaiement.values());
        model.addAttribute("nomsTypes", service.nomsTypesAssurance());
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("pageTitle", "Mes paiements");
        model.addAttribute("activePage", "paiements");
        return VUE;
    }
}
