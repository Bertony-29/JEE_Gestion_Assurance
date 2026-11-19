package j2e_assurance.servlet.auth;

import j2e_assurance.dao.utilisateur.UtilisateurDAO;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Servlet implementation class ServletLogin
 */
@WebServlet("/inscription")
public class InscriptionServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    /**
     * @see HttpServlet#HttpServlet()
     */
    public InscriptionServlet() {
        super();
        // TODO Auto-generated constructor stub
    }

    /**
     * @see HttpServlet#doGet(HttpServletRequest request, HttpServletResponse response)
     */
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // TODO Auto-generated method stub
        request.getRequestDispatcher("/WEB-INF/views/auth/inscription.jsp").forward(request, response);
    }

    /**
     * @see HttpServlet#doPost(HttpServletRequest request, HttpServletResponse response)
     */
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // TODO Auto-generated method stub
        String nom = request.getParameter("nom");
        String prenom = request.getParameter("prenom");
        String email = request.getParameter("email");
        String motDePasse = request.getParameter("motDePasse");
        String telephone = request.getParameter("telephone");
        String adresse = request.getParameter("adresse");

        try{
            AuthService authService = new AuthService();
            authService.inscrire(email,motDePasse,nom,prenom,telephone,adresse);
            response.sendRedirect(request.getContextPath()+"/connexion");
        } catch (IllegalArgumentException e){
            e.printStackTrace();
            request.setAttribute("erreurInfos", "Renseignez vos informations!!!");
            request.getRequestDispatcher("/WEB-INF/views/auth/inscription.jsp").forward(request, response);
        } catch (EmailDejaUtiliseException e){
            e.printStackTrace();
            request.setAttribute("erreurEmail", "Email déjà utilisé!!!");
            request.getRequestDispatcher("/WEB-INF/views/auth/inscription.jsp").forward(request, response);
        } catch (Exception e){
            e.printStackTrace();
            request.setAttribute("erreurTechnique", "Erreur coté serveur!!!");
            request.getRequestDispatcher("/WEB-INF/views/auth/inscription.jsp").forward(request, response);
        }
    }

}

