package j2e_assurance.servlet.paiement;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.ModePaiement;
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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Enregistrement d'un règlement par un agent : {@code POST /paiements/enregistrer}
 * avec {@code id}, {@code mode} et {@code date} (date du règlement, pas dans le futur).
 *
 * Réservé aux rôles AGENT et ADMIN. En cas d'erreur, la liste est réaffichée (statut 400) avec les
 * messages et la saisie ; sinon le paiement passe PAYE, un message flash est posé et le navigateur
 * est redirigé vers la liste d'origine (POST-redirect-GET).
 * Pas de {@code doGet} : un GET reçoit 405, réponse par défaut de {@link HttpServlet}.
 */
@WebServlet("/paiements/enregistrer")
public class AgentEnregistrerServlet extends HttpServlet {

    /** Format des dates dans les messages, le même que sur la page. */
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PaiementService paiementService = new PaiementService();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT, SessionUtil.ADMIN)) {
            return;
        }
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long id = ValidationUtil.identifiant(req.getParameter("id"), "Paiement", erreurs);
        ModePaiement mode = ValidationUtil.enumeration(ModePaiement.class, req.getParameter("mode"),
                "Mode de paiement", erreurs);
        LocalDate date = ValidationUtil.date(req.getParameter("date"), "Date de paiement", erreurs);
        if (date != null && id != null) {
            String erreurDate = erreurDatePaiement(date, debutDuContrat(id), LocalDate.now());
            if (erreurDate != null) {
                erreurs.put("Date de paiement", erreurDate);
            }
        }

        if (erreurs.isEmpty()) {
            try {
                paiementService.payer(id, mode, date);
                SessionUtil.flash(req, SessionUtil.SUCCES, "Le paiement n° " + id + " a été enregistré.");
                resp.sendRedirect(AgentPaiementsServlet.urlListe(req));
                return;
            } catch (IllegalArgumentException | IllegalStateException e) {
                erreurs.put("", e.getMessage());
            }
        }

        req.setAttribute("ligneEnErreur", id);
        resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        AgentPaiementsServlet.afficher(req, resp, paiementService, erreurs);
    }

    /**
     * Règle de la date saisie par l'agent : ni dans le futur, ni avant le début du contrat
     * (ce qui écarte aussi les années que la base ne sait pas ranger).
     *
     * @param date         date saisie
     * @param debutContrat début du contrat de l'échéance, ou {@code null} si l'échéance est introuvable
     * @param aujourdHui   date du jour
     * @return le message d'erreur, ou {@code null} si la date est acceptée
     */
    static String erreurDatePaiement(LocalDate date, LocalDate debutContrat, LocalDate aujourdHui) {
        if (date.isAfter(aujourdHui)) {
            return "La date de paiement ne peut pas être dans le futur.";
        }
        if (debutContrat != null && date.isBefore(debutContrat)) {
            return "La date de paiement ne peut pas précéder le début du contrat ("
                    + debutContrat.format(FORMAT_DATE) + ").";
        }
        return null;
    }

    /** Début du contrat de l'échéance, ou {@code null} si l'échéance ou son contrat est introuvable. */
    private LocalDate debutDuContrat(Long paiementId) {
        Paiement paiement = paiementService.trouverParId(paiementId);
        Contrat contrat = paiement == null ? null : paiementService.chargerContrat(paiement.getContrat().getId());
        return contrat == null ? null : contrat.getDateDebut();
    }
}
