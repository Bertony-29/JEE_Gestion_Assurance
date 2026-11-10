package j2e_assurance.servlet.client;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Affiche l'espace client. Les valeurs sont temporaires jusqu'à la livraison
 * des DAO des contrats, sinistres et paiements.
 */
@WebServlet("/espace-client")
public class AccueilClientServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", "Espace client");
        request.setAttribute("activePage", "accueil");
        request.setAttribute("roleUtilisateur", "CLIENT");
        request.setAttribute("prenomClient", "Ryan");
        request.setAttribute("nombreContratsActifs", 2);
        request.setAttribute("nombreSinistresEnCours", 1);
        request.setAttribute("prochaineEcheance", "15 décembre 2026");
        request.setAttribute("montantEcheance", "89,90 €");

        request.getRequestDispatcher("/WEB-INF/views/client/accueil.jsp")
                .forward(request, response);
    }
}
