package j2e_assurance.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;

public class JPAUtil {
    private static String motDePasse = System.getenv("SUPABASE_MOT_DE_PASSE");
    private static EntityManagerFactory entityManagerFactory;

    private JPAUtil(){}

    public static EntityManagerFactory getEntityManagerFactory() {
        if(motDePasse == null || motDePasse.isBlank()){
            throw new IllegalStateException("La variable SUPABASE_MOT_DE_PASSE n'est pas définie.");
        }
        Map<String, Object> proprietes = new HashMap<>();
        proprietes.put("jakarta.persistence.jdbc.password",motDePasse);
        if(entityManagerFactory == null || !entityManagerFactory.isOpen()){
            entityManagerFactory = Persistence.createEntityManagerFactory("connexionSupabase",proprietes);
        }
        return entityManagerFactory;
    }

    public static void fermerEntityManagerFactory() {
        if (entityManagerFactory != null) {
            entityManagerFactory.close();
        }
        return;
    }

    public static EntityManager getEntityManager() {
        return getEntityManagerFactory().createEntityManager();
    }


}
