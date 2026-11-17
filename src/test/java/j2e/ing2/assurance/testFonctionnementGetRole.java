package j2e.ing2.assurance;

import j2e_assurance.dao.UtilisateurDAO;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;

public class testFonctionnementGetRole {
    public static void main(String[] args) {
        EntityManager em = JPAUtil.getEntityManager();

        try {
            UtilisateurDAO udao = new UtilisateurDAO(em);

            Utilisateur utilisateur = udao.trouverParEmail("alice@ht.com")
                    .orElseThrow();

            em.close();

            System.out.println(utilisateur.getRole().getLibelle());

        } catch (RuntimeException e) {
            e.printStackTrace();
        } finally {
            if (em.isOpen()) {
                em.close();
            }
        }
    }
}
