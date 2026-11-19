package j2e_assurance.service.utilisateur;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Validation des libellés de rôle et rôles protégés, sans base de données. */
class RoleServiceTest {

    @Test
    void libelleEnMinusculesEstMisEnMajuscules() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals("EXPERT", RoleService.validerLibelle("expert", "libelle", erreurs));
        assertEquals("EXPERT_2", RoleService.validerLibelle("  expert_2 ", "libelle", erreurs));
        assertTrue(erreurs.isEmpty());
    }

    @Test
    void libelleInvalideEstRefuse() {
        String[] invalides = {null, "", "   ", "A", "É", "ÉQUIPE", "CHEF EQUIPE", "1ABC", "_ABC", "A-B", "A".repeat(51)};
        for (String libelle : invalides) {
            Map<String, String> erreurs = new HashMap<>();
            assertNull(RoleService.validerLibelle(libelle, "libelle", erreurs), String.valueOf(libelle));
            assertTrue(erreurs.containsKey("libelle"), String.valueOf(libelle));
        }
    }

    @Test
    void libelleDeLaLongueurLimiteEstAccepte() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals("AB", RoleService.validerLibelle("ab", "libelle", erreurs));
        assertEquals("A".repeat(50), RoleService.validerLibelle("a".repeat(50), "libelle", erreurs));
        assertTrue(erreurs.isEmpty());
    }

    @Test
    void lesTroisRolesDeBaseSontProteges() {
        assertTrue(RoleService.estProtege("CLIENT"));
        assertTrue(RoleService.estProtege("AGENT"));
        assertTrue(RoleService.estProtege("ADMIN"));
    }

    @Test
    void unAutreRoleNEstPasProtege() {
        assertFalse(RoleService.estProtege("EXPERT"));
        assertFalse(RoleService.estProtege("client"));
    }
}
