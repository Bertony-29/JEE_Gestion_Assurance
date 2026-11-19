package j2e_assurance.service.utilisateur;

import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.persistence.BaseDeTest;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Création, renommage et suppression des rôles sur la base de test.
 * Les rôles {@code TEST_P1_*} et les comptes {@code test-p1-*} créés sont supprimés à la fin.
 * Ignoré sans base de test.
 */
class RoleServiceBaseTest extends BaseDeTest {

    private final RoleService service = new RoleService();

    @AfterAll
    static void nettoyer() {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            em.createQuery("delete from Utilisateur u where u.email like 'test-p1-%'").executeUpdate();
            em.createQuery("delete from Role r where r.libelle like 'TEST_P1_%'").executeUpdate();
            transaction.commit();
        } finally {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            em.close();
        }
    }

    private static String libelleUnique() {
        return "TEST_P1_" + System.nanoTime();
    }

    private Long idDe(String libelle) {
        return service.lister().stream().filter(r -> r.getLibelle().equals(libelle)).map(Role::getId)
                .findFirst().orElseThrow(() -> new IllegalStateException("Rôle absent : " + libelle));
    }

    private boolean existe(String libelle) {
        return service.lister().stream().anyMatch(r -> r.getLibelle().equals(libelle));
    }

    @Test
    void creerRenommerPuisSupprimerUnRole() {
        String libelle = libelleUnique();
        service.creer(libelle);
        assertTrue(existe(libelle));

        String nouveau = libelleUnique();
        service.renommer(idDe(libelle), nouveau);
        assertFalse(existe(libelle));
        assertTrue(existe(nouveau));

        service.supprimer(idDe(nouveau));
        assertFalse(existe(nouveau));
    }

    @Test
    void doublonEstRefuse() {
        String libelle = libelleUnique();
        service.creer(libelle);
        assertThrows(RegleMetierException.class, () -> service.creer(libelle));
        assertThrows(RegleMetierException.class, () -> service.creer("CLIENT"));
    }

    @Test
    void renommerVersUnLibelleDejaPrisEstRefuse() {
        String premier = libelleUnique();
        service.creer(premier);
        String second = libelleUnique();
        service.creer(second);
        assertThrows(RegleMetierException.class, () -> service.renommer(idDe(second), premier));
    }

    @Test
    void renommerOuSupprimerUnRoleProtegeEstRefuse() {
        for (String protege : new String[] {"CLIENT", "AGENT", "ADMIN"}) {
            Long id = idDe(protege);
            assertThrows(RegleMetierException.class, () -> service.renommer(id, libelleUnique()), protege);
            assertThrows(RegleMetierException.class, () -> service.supprimer(id), protege);
            assertTrue(existe(protege));
        }
    }

    @Test
    void renommerVersUnLibelleReserveEstRefuse() {
        String libelle = libelleUnique();
        service.creer(libelle);
        assertThrows(RegleMetierException.class, () -> service.renommer(idDe(libelle), "ADMIN"));
    }

    @Test
    void roleInconnuEstRefuse() {
        assertThrows(RegleMetierException.class, () -> service.supprimer(Long.MAX_VALUE));
        assertThrows(RegleMetierException.class, () -> service.renommer(Long.MAX_VALUE, libelleUnique()));
    }

    @Test
    void supprimerUnRoleAttribueEstRefuse() {
        String libelle = libelleUnique();
        service.creer(libelle);
        Long roleId = idDe(libelle);
        new AuthService().creer("test-p1-" + System.nanoTime() + "@exemple.fr", "motdepasse-p1",
                "NomTestP1", "PrenomTestP1", null, null, roleId);

        assertThrows(RegleMetierException.class, () -> service.supprimer(roleId));
        assertTrue(existe(libelle));

        RoleService.RoleResume resume = service.listerAvecNombre().stream()
                .filter(r -> r.getLibelle().equals(libelle)).findFirst().orElseThrow();
        assertEquals(1, resume.getNombreUtilisateurs());
        assertFalse(resume.isSupprimable());
    }

    @Test
    void listerAvecNombreContientClientAvecAuMoinsUnUtilisateur() {
        List<RoleService.RoleResume> resumes = service.listerAvecNombre();
        RoleService.RoleResume client = resumes.stream().filter(r -> r.getLibelle().equals("CLIENT"))
                .findFirst().orElseThrow();
        assertTrue(client.getNombreUtilisateurs() >= 1);
        assertTrue(client.isProtege());
        assertFalse(client.isSupprimable());
    }
}
