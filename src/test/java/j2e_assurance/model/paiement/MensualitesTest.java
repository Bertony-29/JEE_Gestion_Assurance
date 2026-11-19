package j2e_assurance.model.paiement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests du découpage d'une prime annuelle en 12 mensualités ({@link Paiement#calculerMensualites}).
 */
class MensualitesTest {

    private static BigDecimal somme(List<BigDecimal> montants) {
        return montants.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @ParameterizedTest
    @ValueSource(strings = {"540.00", "541.00", "620.00"})
    void douzeLignesDontLaSommeFaitLaPrime(String valeur) {
        BigDecimal prime = new BigDecimal(valeur);
        List<BigDecimal> montants = Paiement.calculerMensualites(prime, 12);
        assertEquals(12, montants.size());
        assertEquals(0, somme(montants).compareTo(prime), "somme exacte pour " + valeur);
        montants.forEach(m -> assertEquals(2, m.scale(), "montant au centime"));
    }

    @Test
    void primeDivisibleDonneDouzeMontantsEgaux() {
        List<BigDecimal> montants = Paiement.calculerMensualites(new BigDecimal("540.00"), 12);
        montants.forEach(m -> assertEquals(new BigDecimal("45.00"), m));
    }

    @Test
    void laDouziemeAbsorbeLEcart541() {
        List<BigDecimal> montants = Paiement.calculerMensualites(new BigDecimal("541.00"), 12);
        for (int i = 0; i < 11; i++) {
            assertEquals(new BigDecimal("45.08"), montants.get(i));
        }
        assertEquals(new BigDecimal("45.12"), montants.get(11));
    }

    @Test
    void laDouziemeAbsorbeLEcart620() {
        List<BigDecimal> montants = Paiement.calculerMensualites(new BigDecimal("620.00"), 12);
        for (int i = 0; i < 11; i++) {
            assertEquals(new BigDecimal("51.67"), montants.get(i));
        }
        assertEquals(new BigDecimal("51.63"), montants.get(11));
    }

    @Test
    void primeOuNombreDeMoisInvalides() {
        assertThrows(IllegalArgumentException.class, () -> Paiement.calculerMensualites(null, 12));
        assertThrows(IllegalArgumentException.class, () -> Paiement.calculerMensualites(BigDecimal.ZERO, 12));
        assertThrows(IllegalArgumentException.class, () -> Paiement.calculerMensualites(new BigDecimal("100"), 0));
    }
}
