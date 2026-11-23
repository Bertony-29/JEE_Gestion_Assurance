package j2e_assurance.servlet.stats;

import j2e_assurance.dao.stats.StatsDAO;
import j2e_assurance.dao.stats.TableauDeBord;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Tableau de bord statistique ({@code GET /statistiques}) : statistiques clients, contrats et
 * financières (sujet, section 2.8). Accessible aux rôles AGENT et ADMIN.
 *
 * L'administrateur voit en plus les quatre indicateurs de performance (I1 à I4) et la prime
 * moyenne par type : ils ne sont calculés et posés que pour lui.
 */
@WebServlet("/statistiques")
public class StatistiquesServlet extends HttpServlet {

    static final String VUE = "/WEB-INF/views/stats/statistiques.jsp";

    private final StatsDAO statsDAO = new StatsDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT, SessionUtil.ADMIN)) {
            return;
        }
        boolean estAdmin = SessionUtil.ADMIN.equals(SessionUtil.role(req));
        TableauDeBord tableau = statsDAO.tableauDeBord();
        if (estAdmin) {
            statsDAO.ajouterIndicateurs(tableau);
            req.setAttribute("jsonPrimeType", TableauDeBord.enJson(tableau.getPrimeMoyenneParType()));
        }
        poserAttributs(req, tableau);
        req.setAttribute("estAdmin", estAdmin);
        req.setAttribute("pageTitle", "Statistiques");
        req.setAttribute("activePage", "statistiques");
        req.getRequestDispatcher(VUE).forward(req, resp);
    }

    /**
     * Pose le tableau de bord et les séries au format JSON en attributs de requête, pour la JSP.
     *
     * @param req     requête en cours
     * @param tableau résultats calculés par {@link StatsDAO}
     */
    static void poserAttributs(HttpServletRequest req, TableauDeBord tableau) {
        req.setAttribute("tableau", tableau);
        req.setAttribute("jsonNouveauxClients", TableauDeBord.enJson(tableau.getNouveauxClientsParMois()));
        req.setAttribute("jsonClientsType", TableauDeBord.enJson(tableau.getClientsParType()));
        req.setAttribute("jsonContratsStatut", TableauDeBord.enJson(tableau.getContratsParStatut()));
        req.setAttribute("jsonContratsMois", TableauDeBord.enJson(tableau.getContratsParMois()));
        req.setAttribute("jsonEncaisseMois", TableauDeBord.enJson(tableau.getEncaisseParMois()));
        req.setAttribute("jsonPaiementsStatut", TableauDeBord.enJson(tableau.getMontantsParStatutPaiement()));
        req.setAttribute("jsonContratsType", TableauDeBord.enJson(tableau.getContratsParType()));
        req.setAttribute("jsonIndemnisationsMois", TableauDeBord.enJson(tableau.getIndemnisationsParMois()));
    }
}
