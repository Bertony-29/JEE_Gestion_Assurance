package j2e_assurance.service.typeassurance;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lecture de l'état SQL d'une erreur de base, qui choisit le message d'un refus : aucune base nécessaire.
 */
class TypeAssuranceServiceTest {

    @Test
    void etatSqlTrouveLEtatDansLaChaineDesCauses() {
        Throwable erreur = new RuntimeException("jpa",
                new RuntimeException("hibernate", new SQLException("x", "23503")));
        assertEquals("23503", TypeAssuranceService.etatSql(erreur));
        assertEquals("23505", TypeAssuranceService.etatSql(new SQLException("x", "23505")));
    }

    @Test
    void etatSqlRenvoieNullSansSqlException() {
        assertNull(TypeAssuranceService.etatSql(new RuntimeException("a", new IllegalStateException("b"))));
        assertNull(TypeAssuranceService.etatSql(new RuntimeException("seul")));
        assertNull(TypeAssuranceService.etatSql(null));
    }

    @Test
    void etatSqlIgnoreUneSqlExceptionSansEtat() {
        assertNull(TypeAssuranceService.etatSql(new SQLException("sans état")));
    }

    @Test
    void refusParCleEtrangereReconnaitLesClesNoActionEtRestrict() {
        assertTrue(TypeAssuranceService.refusParCleEtrangere("23503"));
        assertTrue(TypeAssuranceService.refusParCleEtrangere("23001"));
        assertFalse(TypeAssuranceService.refusParCleEtrangere("23505"));
        assertFalse(TypeAssuranceService.refusParCleEtrangere(null));
    }
}
