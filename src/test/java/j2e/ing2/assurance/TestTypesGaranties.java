package j2e.ing2.assurance;

import j2e_assurance.dao.GarantieDAO;
import j2e_assurance.dao.TypeAssuranceDAO;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;

/**
 * Test manuel du module P2 : affiche les types d'assurance et leurs garanties.
 * Lancer après avoir exécuté sql/02_types_garanties.sql dans Supabase.
 * Comme TestConnexionJPA, il lit le mot de passe dans SUPABASE_MOT_DE_PASSE.
 */
public class TestTypesGaranties {

    public static void main(String[] args) {
        String motDePasse = System.getenv("SUPABASE_MOT_DE_PASSE");
        if (motDePasse == null || motDePasse.isBlank()) {
            throw new IllegalStateException("La variable SUPABASE_MOT_DE_PASSE n'est pas définie.");
        }
        Map<String, Object> proprietes = new HashMap<>();
        proprietes.put("jakarta.persistence.jdbc.password", motDePasse);

        EntityManagerFactory emf = Persistence.createEntityManagerFactory("connexionSupabase", proprietes);
        EntityManager em = emf.createEntityManager();
        try {
            TypeAssuranceDAO typeDAO = new TypeAssuranceDAO(em);
            GarantieDAO garantieDAO = new GarantieDAO(em);

            System.out.println("=== Garanties ===");
            for (Garantie g : garantieDAO.trouverToutesTriees()) {
                System.out.println("- " + g.getNom());
            }

            System.out.println("\n=== Types d'assurance actifs ===");
            for (TypeAssurance t : typeDAO.trouverActifs()) {
                System.out.println(t.getNom() + " (" + t.getPrixBase() + " €)");
                for (Garantie g : t.getGaranties()) {
                    System.out.println("    • " + g.getNom());
                }
            }
            System.out.println("\nTest P2 réussi !");
        } finally {
            em.close();
            emf.close();
        }
    }
}
