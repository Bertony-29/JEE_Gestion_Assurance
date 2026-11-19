package j2e_assurance.dao.utilisateur;

import j2e_assurance.persistence.BaseDeTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Les trois rôles insérés par sql/01_utilisateurs.sql existent sur la base de test.
 * Ignoré sans base de test (voir {@link BaseDeTest}).
 */
class RoleDAOBaseTest extends BaseDeTest {

    @Test
    void lesTroisRolesExistent() {
        try (EntityManager em = nouvelEntityManager()) {
            RoleDAO dao = new RoleDAO(em);
            for (String libelle : new String[] {"CLIENT", "AGENT", "ADMIN"}) {
                assertEquals(libelle, dao.trouverParLibelle(libelle).orElseThrow().getLibelle());
            }
        }
    }

    @Test
    void unRoleInconnuEstAbsent() {
        try (EntityManager em = nouvelEntityManager()) {
            assertTrue(new RoleDAO(em).trouverParLibelle("INCONNU").isEmpty());
        }
    }
}
