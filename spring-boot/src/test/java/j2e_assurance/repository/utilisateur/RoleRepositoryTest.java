package j2e_assurance.repository.utilisateur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.support.BaseLocale;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Les trois rôles insérés par sql/01_utilisateurs.sql existent sur la base de test.
 * Ignoré sans base de test (voir {@link BaseLocale}).
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@BaseLocale
class RoleRepositoryTest {

    @Autowired
    private RoleRepository roles;

    @Test
    void lesTroisRolesExistent() {
        for (String libelle : new String[] {"CLIENT", "AGENT", "ADMIN"}) {
            assertEquals(libelle, roles.trouverParLibelle(libelle).orElseThrow().getLibelle());
        }
    }

    @Test
    void unRoleInconnuEstAbsent() {
        assertTrue(roles.trouverParLibelle("INCONNU").isEmpty());
    }
}
