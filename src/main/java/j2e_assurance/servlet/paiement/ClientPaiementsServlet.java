package j2e_assurance.servlet.paiement;

import j2e_assurance.dao.paiement.PaiementDAO;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.util.paiement.SessionP5;
import j2e_assurance.util.paiement.Validateur;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Page « Mes paiements » du client connecté : {@code GET /espace-client/paiements?filtre=}.
 *
 * Réservée au rôle CLIENT. L'identifiant du client vient toujours de la session, jamais d'un
 * paramètre. Les retards sont mis à jour avant la lecture, puis la liste filtrée et ses totaux
 * sont affichés par {@code client-liste.jsp}.
 */
@WebServlet("/espace-client/paiements")
public class ClientPaiementsServlet extends HttpServlet {

    static final String VUE = "/WEB-INF/views/paiement/client-liste.jsp";

    private final PaiementDAO paiementDAO = new PaiementDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionP5.exiger(req, resp, "CLIENT")) {
            return;
        }
        afficher(req, resp, paiementDAO, new LinkedHashMap<>());
    }

    /**
     * Prépare et affiche la liste du client connecté. Aussi appelée par {@link ClientPayerServlet}
     * pour réafficher la page avec les erreurs de saisie.
     *
     * @param erreurs erreurs à afficher en haut de la page (vide si aucune)
     */
    static void afficher(HttpServletRequest req, HttpServletResponse resp, PaiementDAO paiementDAO,
                         Map<String, String> erreurs) throws ServletException, IOException {
        Long clientId = SessionP5.utilisateurId(req);
        paiementDAO.marquerRetards(LocalDate.now());
        String filtre = lireFiltre(req);
        List<Paiement> paiements = paiementDAO.findByClient(clientId, filtre);

        req.setAttribute("filtre", filtre);
        req.setAttribute("paiements", paiements);
        req.setAttribute("totaux", PaiementDAO.totaux(paiements));
        req.setAttribute("modes", ModePaiement.values());
        req.setAttribute("nomsTypes", paiementDAO.nomsTypesAssurance());
        req.setAttribute("erreurs", erreurs);
        SessionP5.poserLayout(req, "Mes paiements", "paiements");
        req.getRequestDispatcher(VUE).forward(req, resp);
    }

    /**
     * Lit le paramètre {@code filtre} contre la liste blanche ; absent ou inconnu : {@code tout}.
     */
    static String lireFiltre(HttpServletRequest req) {
        String filtre = Validateur.dansListe(req.getParameter("filtre"), "filtre", new HashMap<>(),
                PaiementDAO.FILTRES);
        return filtre != null ? filtre : PaiementDAO.FILTRE_TOUT;
    }
}
