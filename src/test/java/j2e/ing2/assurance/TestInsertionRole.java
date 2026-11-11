package j2e.ing2.assurance;

import j2e_assurance.model.utilisateur.Role;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;

public class TestInsertionRole {

    public static void main(String[] args) {
        EntityManagerFactory emf = null;
        EntityManager em = null;
        EntityTransaction et = null;

        try{
            String mdp = System.getenv("SUPABASE_MOT_DE_PASSE");
            if(mdp == null || mdp.isBlank()){
                throw new IllegalStateException("La variable SUPABASE_MOT_DE_PASSE n'est pas définie.");
            }

            Map<String, Object> proprietes = new HashMap<>();
            proprietes.put("jakarta.persistence.jdbc.password",mdp);

            emf = Persistence.createEntityManagerFactory("connexionSupabase", proprietes);
            em = emf.createEntityManager();
            et = em.getTransaction();
            et.begin();
            Role role = new Role();
            role.setLibelle("Touriste");
            em.persist(role);

            et.commit();
            System.out.println("Rôle CLIENT enregistré avec succès !");
        } catch (Exception e){
            if (et != null && et.isActive()) {
                et.rollback(); // Annulation en cas d'erreur
            }
            System.err.println("Echec de l'ajout de la donnée");
            e.printStackTrace();
        } finally {
            if (em != null && em.isOpen()){
            em.close();
            }
            if(emf != null && emf.isOpen()){
                emf.close();
                System.out.println("EntityManagerFactory fermé.");

            }

        }

        }

    }


