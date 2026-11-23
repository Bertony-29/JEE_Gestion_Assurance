package j2e_assurance.controller.utilisateur;

import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.utilisateur.UtilisateurService;
import j2e_assurance.util.ValidationUtil;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * Consultation des clients par l'agent (remplace {@code AgentClientsServlet}) : {@code GET /agent/clients?q=}
 * (liste et recherche par nom, prénom ou email) et {@code GET /agent/clients/fiche?id=} (fiche, avec le lien vers
 * ses contrats). Un identifiant qui n'est pas celui d'un client donne 404, comme toute autre adresse sous
 * {@code /agent/clients} en GET ; les autres méthodes reçoivent 405, comme la servlet qui n'avait que {@code doGet}.
 */
@Controller
public class AgentClientsController {

    private final UtilisateurService service;

    /**
     * @param service lecture des clients
     */
    public AgentClientsController(UtilisateurService service) {
        this.service = service;
    }

    /**
     * Liste des clients, avec recherche.
     *
     * @param moi   utilisateur connecté
     * @param q     texte cherché
     * @param model modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping({"/agent/clients", "/agent/clients/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String q, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        Map<String, String> erreurs = new LinkedHashMap<>();
        String texte = ValidationUtil.texteFacultatif(q, "q", 100, erreurs);
        model.addAttribute("clients", service.rechercher(texte, UtilisateurConnecte.CLIENT));
        model.addAttribute("q", texte);
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("pageTitle", "Clients");
        model.addAttribute("activePage", "clients");
        return "agent/clients";
    }

    /**
     * Fiche d'un client ; identifiant absent, invalide, inconnu ou qui n'est pas un client : 404.
     *
     * @param moi   utilisateur connecté
     * @param id    identifiant du client
     * @param model modèle de la vue
     * @return la vue de la fiche
     */
    @GetMapping("/agent/clients/fiche")
    public String fiche(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        Utilisateur client = service.trouverClient(ValidationUtil.identifiantOuNull(id));
        if (client == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("client", client);
        model.addAttribute("pageTitle", "Client " + client.getPrenom() + " " + client.getNom());
        model.addAttribute("activePage", "clients");
        return "agent/client-fiche";
    }

    /**
     * Toute autre adresse sous {@code /agent/clients} en GET : 404.
     */
    @GetMapping("/agent/clients/**")
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
