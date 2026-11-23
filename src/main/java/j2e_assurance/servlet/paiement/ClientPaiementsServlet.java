package j2e_assurance.servlet.paiement;

import j2e_assurance.dao.paiement.PaiementDAO;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.service.paiement.PaiementService;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Page « Mes paiements » du client connecté : {@code GET /espace-client/paiements?filtre=}.
 *
 * Réservée au rôle CLIENT. L'identifiant du client vient toujours de la session, jamais d'un
 * paramètre. La page ne fait que lire : les retards sont marqués en tâche de fond par
 * {@link MarquageRetardsListener}. La liste filtrée et ses totaux sont affichés par
 * {@code client-liste.jsp}.
 */
@WebServlet("/espace-client/paiements")
public class ClientPaiementsServlet extends HttpServlet {

    static final String VUE = "/WEB-INF/views/paiement/client-liste.jsp";

    private final PaiementService paiementService = new PaiementService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.CLIENT)) {
            return;
        }
        afficher(req, resp, paiementService, new LinkedHashMap<>());
    }

    /**
     * Prépare et affiche la liste du client connecté. Aussi appelée par {@link ClientPayerServlet}
     * pour réafficher la page avec les erreurs de saisie.
     *
     * @param erreurs erreurs à afficher en haut de la page (vide si aucune)
     */
    static void afficher(HttpServletRequest req, HttpServletResponse resp, PaiementService paiementService,
                         Map<String, String> erreurs) throws ServletException, IOException {
        Long clientId = SessionUtil.utilisateurId(req);
        String filtre = PaiementDAO.lireFiltre(req.getParameter("filtre"), PaiementDAO.FILTRE_TOUT);
        List<Paiement> paiements = paiementService.trouverParClient(clientId, filtre);

        req.setAttribute("filtre", filtre);
        req.setAttribute("paiements", paiements);
        req.setAttribute("totaux", PaiementService.totaux(paiements));
        req.setAttribute("modes", ModePaiement.values());
        req.setAttribute("nomsTypes", paiementService.nomsTypesAssurance());
        req.setAttribute("erreurs", erreurs);
        req.setAttribute("pageTitle", "Mes paiements");
        req.setAttribute("activePage", "paiements");
        req.getRequestDispatcher(VUE).forward(req, resp);
    }
}
