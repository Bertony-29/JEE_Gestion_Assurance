package j2e_assurance.service.utilisateur;

import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Garde-fous de l'administration des comptes (changement d'état et de rôle), sans base de données. */
class GardeFousAdminTest {

    private static final Long ADMIN_CONNECTE = 1L;

    private static Utilisateur utilisateur(Long id, String role, boolean actif) {
        Utilisateur u = new Utilisateur("Nom", "Prenom");
        try {
            Field champ = Utilisateur.class.getDeclaredField("id");
            champ.setAccessible(true);
            champ.set(u, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        u.setRole(new Role(role));
        if (!actif) {
            u.desactiver();
        }
        return u;
    }

    // changement d'état

    @Test
    void desactiverSoiMemeEstRefuse() {
        Utilisateur soi = utilisateur(ADMIN_CONNECTE, "ADMIN", true);
        assertThrows(RegleMetierException.class,
                () -> UtilisateurService.verifierChangementEtat(ADMIN_CONNECTE, soi, false, 3));
    }

    @Test
    void desactiverLeDernierAdminActifEstRefuse() {
        Utilisateur autre = utilisateur(2L, "ADMIN", true);
        assertThrows(RegleMetierException.class,
                () -> UtilisateurService.verifierChangementEtat(ADMIN_CONNECTE, autre, false, 1));
    }

    @Test
    void desactiverUnAdminQuandIlYEnADeuxActifsEstAccepte() {
        Utilisateur autre = utilisateur(2L, "ADMIN", true);
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementEtat(ADMIN_CONNECTE, autre, false, 2));
    }

    @Test
    void activerEstToujoursAccepte() {
        Utilisateur soi = utilisateur(ADMIN_CONNECTE, "ADMIN", true);
        Utilisateur dernier = utilisateur(2L, "ADMIN", true);
        Utilisateur inactif = utilisateur(3L, "CLIENT", false);
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementEtat(ADMIN_CONNECTE, soi, true, 1));
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementEtat(ADMIN_CONNECTE, dernier, true, 1));
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementEtat(ADMIN_CONNECTE, inactif, true, 0));
    }

    @Test
    void desactiverUnClientEstAccepteMemeAvecUnSeulAdmin() {
        Utilisateur client = utilisateur(3L, "CLIENT", true);
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementEtat(ADMIN_CONNECTE, client, false, 1));
    }

    // changement de rôle

    @Test
    void changerSonPropreRoleEstRefuse() {
        Utilisateur soi = utilisateur(ADMIN_CONNECTE, "ADMIN", true);
        assertThrows(RegleMetierException.class,
                () -> UtilisateurService.verifierChangementRole(ADMIN_CONNECTE, soi, "AGENT", 3));
    }

    @Test
    void retrograderLeDernierAdminActifEstRefuse() {
        Utilisateur autre = utilisateur(2L, "ADMIN", true);
        assertThrows(RegleMetierException.class,
                () -> UtilisateurService.verifierChangementRole(ADMIN_CONNECTE, autre, "AGENT", 1));
    }

    @Test
    void retrograderUnAdminParmiDeuxEstAccepte() {
        Utilisateur autre = utilisateur(2L, "ADMIN", true);
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementRole(ADMIN_CONNECTE, autre, "AGENT", 2));
    }

    @Test
    void changerLeRoleDUnClientEstAccepte() {
        Utilisateur client = utilisateur(3L, "CLIENT", true);
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementRole(ADMIN_CONNECTE, client, "AGENT", 1));
    }

    @Test
    void garderLeRoleAdminDuDernierAdminEstAccepte() {
        Utilisateur autre = utilisateur(2L, "ADMIN", true);
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementRole(ADMIN_CONNECTE, autre, "ADMIN", 1));
    }

    @Test
    void retrograderUnAdminInactifEstAccepteMemeSiUnSeulAdminActif() {
        Utilisateur inactif = utilisateur(4L, "ADMIN", false);
        assertDoesNotThrow(() -> UtilisateurService.verifierChangementRole(ADMIN_CONNECTE, inactif, "CLIENT", 1));
    }
}
