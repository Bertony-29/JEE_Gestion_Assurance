package j2e_assurance.servlet.auth;

import j2e_assurance.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Déconnexion ({@code POST /deconnexion}, bouton de l'en-tête) : invalide la session puis redirige vers
 * la connexion avec un message. Aucune déconnexion en GET.
 */
@WebServlet("/deconnexion")
public class DeconnexionServlet extends HttpServlet{
    private static final long serialVersionUID = 1L;

    /**
     * Invalide la session en cours et redirige vers {@code /connexion}.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);

        if(session != null) {
            session.invalidate();
        }
        SessionUtil.flash(request, SessionUtil.SUCCES, "Vous êtes déconnecté.");
        response.sendRedirect(request.getContextPath()+"/connexion");
    }

}
