package j2e_assurance.service.contrat;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Nouvel essai d'une création de contrat quand le numéro tiré est pris au même moment (sans base).
 */
class ContratServiceNumeroTest {

    private static ConstraintViolationException violation(String contrainte) {
        return new ConstraintViolationException("doublon", new SQLException("doublon", "23505"), contrainte);
    }

    @Test
    void unNumeroPrisEntreTempsDonneUnNouvelEssai() {
        AtomicInteger essais = new AtomicInteger();
        String resultat = ContratService.avecNouvelEssaiSiNumeroPris(() -> {
            if (essais.incrementAndGet() == 1) {
                throw violation("contrats_numero_key");
            }
            return "cree";
        });
        assertEquals("cree", resultat);
        assertEquals(2, essais.get());
    }

    @Test
    void uneAutreViolationNEstPasRejouee() {
        AtomicInteger essais = new AtomicInteger();
        assertThrows(ConstraintViolationException.class, () -> ContratService.avecNouvelEssaiSiNumeroPris(() -> {
            essais.incrementAndGet();
            throw violation("contrats_contrat_precedent_id_key");
        }));
        assertEquals(1, essais.get());
    }

    @Test
    void lesEssaisSontBornes() {
        AtomicInteger essais = new AtomicInteger();
        assertThrows(ConstraintViolationException.class, () -> ContratService.avecNouvelEssaiSiNumeroPris(() -> {
            essais.incrementAndGet();
            throw violation("contrats_numero_key");
        }));
        assertEquals(ContratService.ESSAIS_NUMERO, essais.get());
    }
}
