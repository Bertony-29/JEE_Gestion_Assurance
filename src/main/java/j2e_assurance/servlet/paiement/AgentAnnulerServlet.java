package j2e_assurance.servlet.paiement;

import j2e_assurance.dao.paiement.PaiementDAO;
import j2e_assurance.util.paiement.SessionP5;
import j2e_assurance.util.paiement.Validateur;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Annulation d'une échéance encore due par un agent : {@code POST /paiements/annuler} avec {@code id}.
 *
 * Réservée aux rôles AGENT et ADMIN. Un paiement PAYE ou déjà ANNULE est refusé avec un message
 * (liste réaffichée, statut 400) ; sinon il passe ANNULE, un message flash est posé et le
 * navigateur est redirigé vers la liste d'origine (POST-redirect-GET).
 * Pas de {@code doGet} : un GET reçoit 405, réponse par défaut de {@link HttpServlet}.
 */
@WebServlet("/paiements/annuler")
public class AgentAnnulerServlet extends HttpServlet {

    private final PaiementDAO paiementDAO = new PaiementDAO();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionP5.exiger(req, resp, "AGENT", "ADMIN")) {
            return;
        }
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long id = Validateur.entierPositif(req.getParameter("id"), "Paiement", erreurs);

        if (erreurs.isEmpty()) {
            try {
                paiementDAO.annuler(id);
                SessionP5.flash(req, "Le paiement n° " + id + " a été annulé.");
                resp.sendRedirect(AgentPaiementsServlet.urlListe(req));
                return;
            } catch (IllegalArgumentException | IllegalStateException e) {
                erreurs.put("", e.getMessage());
            }
        }

        resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        AgentPaiementsServlet.afficher(req, resp, paiementDAO, erreurs);
    }
}
