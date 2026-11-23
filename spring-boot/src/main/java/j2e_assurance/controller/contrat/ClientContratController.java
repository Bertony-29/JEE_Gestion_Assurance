package j2e_assurance.controller.contrat;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.contrat.ContratService;
import j2e_assurance.util.ValidationUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/**
 * Contrats du client connecté, en lecture seule (remplace {@code ClientContratServlet}) :
 * GET {@code /espace-client/contrats} (ses contrats) et GET {@code /espace-client/contrats/{id}} (détail et
 * garanties). Le client vient de la session ; le contrat d'un autre client, un identifiant illisible ou toute autre
 * adresse en GET donnent 404. Les autres méthodes reçoivent 405, comme la servlet qui n'avait que {@code doGet}.
 */
@Controller
public class ClientContratController {

    private final ContratService service;

    /**
     * @param service lecture des contrats
     */
    public ClientContratController(ContratService service) {
        this.service = service;
    }

    /**
     * Contrats du client connecté, les plus récents d'abord.
     *
     * @param moi   client connecté
     * @param model modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping({"/espace-client/contrats", "/espace-client/contrats/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        model.addAttribute("contrats", service.contratsDuClient(moi.id()));
        return afficher(model, "contrat/client-liste", "Mes contrats");
    }

    /**
     * Fiche d'un contrat du client connecté ; contrat d'un autre client, inconnu ou identifiant illisible : 404.
     *
     * @param moi   client connecté
     * @param id    identifiant du contrat
     * @param model modèle de la vue
     * @return la vue de la fiche
     */
    @GetMapping("/espace-client/contrats/{id}")
    public String detail(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        Long contratId = ValidationUtil.identifiantOuNull(id);
        Contrat contrat = contratId == null ? null : service.detailPourClient(contratId, moi.id()).orElse(null);
        if (contrat == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("contrat", contrat);
        return afficher(model, "contrat/client-detail", "Contrat " + contrat.getNumero());
    }

    /**
     * Toute autre adresse sous {@code /espace-client/contrats} en GET : 404.
     */
    @GetMapping("/espace-client/contrats/**")
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private static String afficher(Model model, String vue, String titre) {
        model.addAttribute("pageTitle", titre);
        model.addAttribute("activePage", "contrats");
        return vue;
    }
}
