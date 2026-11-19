package j2e_assurance.dao.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.persistence.BaseDeTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lecture des types d'assurance et des garanties sur la base de test (script sql/02 joué).
 * Ignoré sans base de test (voir {@link BaseDeTest}).
 */
class TypeAssuranceDAOBaseTest extends BaseDeTest {

    @Test
    void lesTypesActifsChargentLeursGaranties() {
        try (EntityManager em = nouvelEntityManager()) {
            List<TypeAssurance> actifs = new TypeAssuranceDAO(em).trouverActifs();
            assertNotNull(actifs);
            for (TypeAssurance type : actifs) {
                type.getGaranties().forEach(garantie -> assertNotNull(garantie.getNom()));
                assertEquals(type.getId(), new TypeAssuranceDAO(em).trouverParNom(type.getNom()).getId());
            }
        }
    }

    @Test
    void lesGarantiesSontRetrouveesParLeurNom() {
        try (EntityManager em = nouvelEntityManager()) {
            GarantieDAO dao = new GarantieDAO(em);
            for (Garantie garantie : dao.trouverToutesTriees()) {
                assertTrue(dao.nomExisteDeja(garantie.getNom()));
            }
        }
    }
}
