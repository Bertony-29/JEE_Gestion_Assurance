package j2e_assurance.repository.paiement;

import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.support.BaseLocale;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Vérifie le mapping contre la base de test : le démarrage de la couche JPA échoue (en {@code validate}) si une
 * entité ne peut pas être reliée aux tables, puis la table {@code paiements} doit contenir le jeu de démonstration.
 * Suppose que {@code sql/05_paiements.sql} a été exécuté. Ignoré sans base de test (voir {@link BaseLocale}).
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@BaseLocale
class MappingBaseTest {

    @Autowired
    private EntityManager em;

    @Test
    void leMappingEstValideEtLaTablePaiementsEstRemplie() {
        Number nb = (Number) em.createNativeQuery("SELECT COUNT(*) FROM paiements").getSingleResult();
        assertTrue(nb.longValue() > 0, "la table paiements doit contenir le jeu de démonstration");
    }
}
