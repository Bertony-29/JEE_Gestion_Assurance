package j2e_assurance.controller.client;

import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.repository.assistant.ContexteClientRepository;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * Accueil de l'espace client : contrats (nombre, actifs avec type et échéance), derniers sinistres
 * avec leur statut, prochaines échéances et paiements en retard du client connecté, lus en base.
 * L'identifiant du client vient de la session. Remplace {@code AccueilClientServlet}.
 */
@Controller
public class AccueilClientController {

    /** Nombre de sinistres affichés sur l'accueil. */
    static final int NB_SINISTRES_ACCUEIL = 5;

    private final ContexteClientRepository contextes;

    /**
     * @param contextes lecture des contrats, sinistres et échéances du client
     */
    public AccueilClientController(ContexteClientRepository contextes) {
        this.contextes = contextes;
    }

    /**
     * Affiche l'accueil du client connecté.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue {@code client/accueil}
     */
    @GetMapping("/espace-client")
    public String afficher(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        ContexteClient contexte = contextes.charger(moi.id());
        if (contexte == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("pageTitle", "Espace client");
        model.addAttribute("activePage", "accueil");
        model.addAttribute("contexte", contexte);
        model.addAttribute("contratsActifs", contexte.getContratsActifs());
        model.addAttribute("derniersSinistres",
                contexte.getSinistres().stream().limit(NB_SINISTRES_ACCUEIL).toList());
        return "client/accueil";
    }
}
