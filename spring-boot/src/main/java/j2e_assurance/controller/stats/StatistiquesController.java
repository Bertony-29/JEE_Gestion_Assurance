package j2e_assurance.controller.stats;

import j2e_assurance.repository.stats.StatsRepository;
import j2e_assurance.repository.stats.TableauDeBord;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Tableau de bord statistique ({@code GET /statistiques}, remplace {@code StatistiquesServlet}) : statistiques
 * clients, contrats et financières (sujet, section 2.8). Accessible aux rôles AGENT et ADMIN.
 *
 * <p>L'administrateur voit en plus les quatre indicateurs de performance (I1 à I4) et la prime moyenne par type : ils
 * ne sont calculés et posés que pour lui. Les séries des graphiques sont posées en texte JSON, que la vue place
 * dans des blocs {@code <script type="application/json">} lus par {@code statistiques.js}.</p>
 */
@Controller
public class StatistiquesController {

    private static final String VUE = "stats/statistiques";

    private final StatsRepository stats;

    /**
     * @param stats requêtes du tableau de bord
     */
    public StatistiquesController(StatsRepository stats) {
        this.stats = stats;
    }

    /**
     * Calcule et affiche le tableau de bord.
     *
     * @param moi   utilisateur connecté
     * @param model modèle de la vue
     * @return la vue des statistiques
     */
    @GetMapping("/statistiques")
    public String statistiques(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        boolean estAdmin = UtilisateurConnecte.ADMIN.equals(moi.role());
        TableauDeBord tableau = stats.tableauDeBord();
        if (estAdmin) {
            stats.ajouterIndicateurs(tableau);
            model.addAttribute("jsonPrimeType", TableauDeBord.enJson(tableau.getPrimeMoyenneParType()));
        }
        poserAttributs(model, tableau);
        model.addAttribute("estAdmin", estAdmin);
        model.addAttribute("pageTitle", "Statistiques");
        model.addAttribute("activePage", "statistiques");
        return VUE;
    }

    /**
     * Pose le tableau de bord et les séries au format JSON dans le modèle de la vue.
     *
     * @param model   modèle de la vue
     * @param tableau résultats calculés par {@link StatsRepository}
     */
    static void poserAttributs(Model model, TableauDeBord tableau) {
        model.addAttribute("tableau", tableau);
        model.addAttribute("jsonNouveauxClients", TableauDeBord.enJson(tableau.getNouveauxClientsParMois()));
        model.addAttribute("jsonClientsType", TableauDeBord.enJson(tableau.getClientsParType()));
        model.addAttribute("jsonContratsStatut", TableauDeBord.enJson(tableau.getContratsParStatut()));
        model.addAttribute("jsonContratsMois", TableauDeBord.enJson(tableau.getContratsParMois()));
        model.addAttribute("jsonEncaisseMois", TableauDeBord.enJson(tableau.getEncaisseParMois()));
        model.addAttribute("jsonPaiementsStatut", TableauDeBord.enJson(tableau.getMontantsParStatutPaiement()));
        model.addAttribute("jsonContratsType", TableauDeBord.enJson(tableau.getContratsParType()));
        model.addAttribute("jsonIndemnisationsMois", TableauDeBord.enJson(tableau.getIndemnisationsParMois()));
    }
}
