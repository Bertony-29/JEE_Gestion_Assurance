package j2e_assurance.servlet.paiement;

import j2e_assurance.dao.paiement.PaiementDAO;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.service.paiement.PaiementService;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Règlement d'une échéance par le client connecté (simulation) :
 * {@code POST /espace-client/paiements/payer} avec {@code id} et {@code mode}.
 *
 * Le paiement doit porter sur un contrat du client de la session, sinon 403. En cas d'erreur, la
 * liste est réaffichée (statut 400) avec les messages et la saisie ; sinon le paiement passe PAYE
 * à la date du jour, un message flash est posé et le navigateur est redirigé (POST-redirect-GET).
 * Pas de {@code doGet} : un GET reçoit 405, réponse par défaut de {@link HttpServlet}.
 */
@WebServlet("/espace-client/paiements/payer")
public class ClientPayerServlet extends HttpServlet {

    private final PaiementService paiementService = new PaiementService();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.CLIENT)) {
            return;
        }
        Long clientId = SessionUtil.utilisateurId(req);

        Map<String, String> erreurs = new LinkedHashMap<>();
        Long id = ValidationUtil.identifiant(req.getParameter("id"), "Paiement", erreurs);
        ModePaiement mode = ValidationUtil.enumeration(ModePaiement.class, req.getParameter("mode"),
                "Mode de paiement", erreurs);

        if (id != null && !paiementService.appartientAuClient(id, clientId)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if (erreurs.isEmpty()) {
            try {
                paiementService.payer(id, mode, LocalDate.now());
                SessionUtil.flash(req, SessionUtil.SUCCES, "Votre paiement a bien été enregistré.");
                resp.sendRedirect(req.getContextPath() + "/espace-client/paiements?filtre="
                        + PaiementDAO.lireFiltre(req.getParameter("filtre"), PaiementDAO.FILTRE_TOUT));
                return;
            } catch (IllegalArgumentException | IllegalStateException e) {
                erreurs.put("", e.getMessage());
            }
        }

        req.setAttribute("ligneEnErreur", id);
        resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        ClientPaiementsServlet.afficher(req, resp, paiementService, erreurs);
    }
}
