package j2e_assurance.servlet;

import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.AuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.PrintWriter;

@WebServlet("/connexion")
public class ConnexionServlet extends HttpServlet{
    private static final long serialVersionUID = 1L;

    /**
     * @see HttpServlet#HttpServlet()
     */
    public ConnexionServlet() {
        super();
        // TODO Auto-generated constructor stub
    }

    /**
     * @see HttpServlet#doGet(HttpServletRequest request, HttpServletResponse response)
     */
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // TODO Auto-generated method stub
        request.getRequestDispatcher("/WEB-INF/views/auth/connexion.jsp").forward(request,response);
    }

    /**
     * @see HttpServlet#doPost(HttpServletRequest request, HttpServletResponse response)
     */
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // TODO Auto-generated method stub

        String email = request.getParameter("email");
        String motDePasse = request.getParameter("motDePasse");
        try{
            AuthService authService = new AuthService();
            Utilisateur utilisateur = authService.authentifier(email, motDePasse);
            HttpSession session = request.getSession();
            request.changeSessionId();
            session.setAttribute("utilisateurId", utilisateur.getId());
            session.setAttribute("role", utilisateur.getRole().getLibelle());
            request.setAttribute("nom", utilisateur.getNom());
            switch(utilisateur.getRole().getLibelle()){
                case "ADMIN":
                    request.getRequestDispatcher("/WEB-INF/views/client/adminAccueil.jsp").forward(request, response);                    break;
                case "AGENT":
                    request.getRequestDispatcher("/WEB-INF/views/client/agentAccueil.jsp").forward(request, response);
                    break;
                case "CLIENT":
                    request.getRequestDispatcher("/WEB-INF/views/client/clientAccueil.jsp").forward(request, response);                    break;
                default:
                    session.invalidate();
                    throw new IllegalStateException("Role non valide !!!");
            }
            return;
        } catch (AuthentificationException e) {
            e.printStackTrace();
            request.setAttribute("erreurI", "Identifiants incorrects");
            request.getRequestDispatcher("/WEB-INF/views/auth/connexion.jsp").forward(request, response);

        } catch (IllegalArgumentException e) {
            e.printStackTrace();
            request.setAttribute("erreurV", "Renseignez vos identifiants !!!");
            request.getRequestDispatcher("/WEB-INF/views/auth/connexion.jsp").forward(request, response);
        } catch (IllegalStateException e){
            e.printStackTrace();
            request.setAttribute("erreurR", "Role non valide !!! Retour à la page de connexion.");
            request.getRequestDispatcher("/WEB-INF/views/auth/connexion.jsp").forward(request, response);
        }

    }

}
