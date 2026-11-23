package j2e_assurance.servlet.paiement;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.service.paiement.PaiementService;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Génération de l'échéancier d'un contrat par un agent : {@code POST /paiements/generer}
 * avec {@code contratId}.
 *
 * Réservée aux rôles AGENT et ADMIN. Crée les mensualités du contrat (une par mois couvert), puis redirige vers son
 * échéancier avec un message de réussite (POST-redirect-GET). Contrat inconnu : 404.
 * Deux refus, affichés comme une erreur (liste réaffichée, statut 400) : le contrat a déjà un
 * échéancier, payé ou dû (garde anti-doublon du DAO), ou il n'est pas ACTIF (garde de statut du DAO).
 * Pas de {@code doGet} : un GET reçoit 405, réponse par défaut de {@link HttpServlet}.
 */
@WebServlet("/paiements/generer")
public class AgentGenererServlet extends HttpServlet {

    private final PaiementService paiementService = new PaiementService();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT, SessionUtil.ADMIN)) {
            return;
        }
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long contratId = ValidationUtil.identifiant(req.getParameter("contratId"), "Contrat", erreurs);
        if (!erreurs.isEmpty()) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            AgentPaiementsServlet.afficher(req, resp, paiementService, erreurs);
            return;
        }

        Contrat contrat = paiementService.chargerContrat(contratId);
        if (contrat == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            List<Paiement> crees = paiementService.genererEcheances(contrat);
            if (!crees.isEmpty()) {
                SessionUtil.flash(req, SessionUtil.SUCCES, crees.size() + " échéances ont été générées pour le contrat "
                        + contrat.getNumero() + ".");
                resp.sendRedirect(AgentPaiementsServlet.urlListe(req));
                return;
            }
            erreurs.put("", "Le contrat " + contrat.getNumero()
                    + " a déjà un échéancier (échéances payées ou dues) : rien n'a été généré.");
        } catch (IllegalStateException e) {
            erreurs.put("", e.getMessage());
        }

        resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        AgentPaiementsServlet.afficher(req, resp, paiementService, erreurs);
    }
}
