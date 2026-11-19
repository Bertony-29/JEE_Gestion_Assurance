package j2e_assurance.servlet.client;

import j2e_assurance.dao.assistant.ContexteClientDAO;
import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Accueil de l'espace client : contrats (nombre, actifs avec type et échéance), derniers sinistres
 * avec leur statut, prochaines échéances et paiements en retard du client connecté, lus en base.
 * L'identifiant du client vient de la session.
 */
@WebServlet("/espace-client")
public class AccueilClientServlet extends HttpServlet {

    /** Nombre de sinistres affichés sur l'accueil. */
    static final int NB_SINISTRES_ACCUEIL = 5;

    private final ContexteClientDAO contexteDAO = new ContexteClientDAO();

    /**
     * Affiche l'accueil du client connecté.
     *
     * @param request  requête
     * @param response réponse
     * @throws ServletException erreur de la vue
     * @throws IOException      erreur d'écriture
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!SessionUtil.exiger(request, response, SessionUtil.CLIENT)) {
            return;
        }
        ContexteClient contexte = contexteDAO.charger(SessionUtil.utilisateurId(request));
        if (contexte == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        request.setAttribute("pageTitle", "Espace client");
        request.setAttribute("activePage", "accueil");
        request.setAttribute("contexte", contexte);
        request.setAttribute("contratsActifs", contexte.getContratsActifs());
        request.setAttribute("derniersSinistres",
                contexte.getSinistres().stream().limit(NB_SINISTRES_ACCUEIL).toList());
        request.getRequestDispatcher("/WEB-INF/views/client/accueil.jsp").forward(request, response);
    }
}
