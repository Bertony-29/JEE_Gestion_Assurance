package j2e.ing2.assurance;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class TestConnexionJPA {

    public static void main(String[] args){

        EntityManagerFactory emf = null;
        EntityManager em = null;

        try{
            System.out.println("Tentative de connexion à la base de données...");
            String motDePasse = System.getenv("SUPABASE_MOT_DE_PASSE");
            if(motDePasse == null || motDePasse.isBlank()){
                throw new IllegalStateException("La variable SUPABASE_MOT_DE_PASSE n'est pas définie.");
            }

            Map<String, Object> proprietes = new HashMap<>();
            proprietes.put("jakarta.persistence.jdbc.password",motDePasse);

            emf = Persistence.createEntityManagerFactory("connexionSupabase",proprietes);
            em = emf.createEntityManager();
            em.createNativeQuery("SELECT 1").getSingleResult();
            System.out.println("Connexion JPA réussie !");

        } catch(Exception e ){
            System.err.println("Echec de la connexion JPA !!");
            e.printStackTrace();

        } finally {
            if (em != null && em.isOpen()){
                em.close();
            }
            if(emf != null && emf.isOpen()){
                System.out.println("EntityManagerFactory fermé.");
            }
        }
    }
}
