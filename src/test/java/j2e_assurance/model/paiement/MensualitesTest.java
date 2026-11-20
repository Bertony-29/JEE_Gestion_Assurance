package j2e_assurance.model.paiement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de l'échéancier : nombre de mensualités (une par mois couvert,
 * {@link Paiement#nombreMensualites}), montant dû sur la période ({@link Paiement#montantDu})
 * et découpage en mensualités ({@link Paiement#calculerMensualites}).
 */
class MensualitesTest {

    private static BigDecimal somme(List<BigDecimal> montants) {
        return montants.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ----- Découpage -----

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
            assertEquals(new BigDecimal("51.66"), montants.get(i));
        }
        assertEquals(new BigDecimal("51.74"), montants.get(11));
    }

    @Test
    void petitMontantSurBeaucoupDeMoisLaDerniereResteLaPlusGrande() {
        List<BigDecimal> montants = Paiement.calculerMensualites(new BigDecimal("1.25"), 120);
        assertEquals(120, montants.size());
        for (int i = 0; i < 119; i++) {
            assertEquals(new BigDecimal("0.01"), montants.get(i));
        }
        assertEquals(new BigDecimal("0.06"), montants.get(119));
        assertEquals(0, somme(montants).compareTo(new BigDecimal("1.25")));
    }

    @Test
    void montantInferieurAUnCentimeParMoisRefuse() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Paiement.calculerMensualites(new BigDecimal("0.90"), 120));
        assertTrue(e.getMessage().contains("au moins 1 centime par mois"), e.getMessage());
    }

    @Test
    void primeOuNombreDeMoisInvalides() {
        assertThrows(IllegalArgumentException.class, () -> Paiement.calculerMensualites(null, 12));
        assertThrows(IllegalArgumentException.class, () -> Paiement.calculerMensualites(BigDecimal.ZERO, 12));
        assertThrows(IllegalArgumentException.class, () -> Paiement.calculerMensualites(new BigDecimal("100"), 0));
    }

    // ----- Nombre de mensualités : une par mois couvert -----

    @ParameterizedTest(name = "du {0} au {1} : {2} mensualités")
    @CsvSource({
            "2027-01-01, 2027-12-31, 12",  // un an moins un jour
            "2027-01-01, 2028-01-01, 12",  // un an pile
            "2027-01-15, 2027-04-15, 3",   // trois mois pile
            "2027-01-15, 2027-04-20, 4",   // le quatrième mois est commencé, il est dû entier
            "2027-01-01, 2027-01-11, 1",   // moins d'un mois
            "2027-01-01, 2029-01-01, 24",  // deux ans
            "2027-01-31, 2027-04-30, 3",   // début un 31 : échéances 31/01, 28/02, 31/03
            "2027-01-31, 2027-05-01, 4",   // un jour de plus entame un quatrième mois
            "2027-01-31, 2027-02-28, 1"    // du 31/01 au 28/02 : un seul mois
    })
    void uneMensualiteParMoisCouvert(LocalDate debut, LocalDate fin, int attendu) {
        assertEquals(attendu, Paiement.nombreMensualites(debut, fin));
    }

    @Test
    void datesInvalidesRefusees() {
        LocalDate jour = LocalDate.of(2027, 1, 1);
        assertThrows(IllegalArgumentException.class, () -> Paiement.nombreMensualites(jour, jour));
        assertThrows(IllegalArgumentException.class, () -> Paiement.nombreMensualites(jour, jour.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> Paiement.nombreMensualites(null, jour));
        assertThrows(IllegalArgumentException.class, () -> Paiement.nombreMensualites(jour, null));
    }

    // ----- Montant dû sur la période : prime annuelle x mois / 12 -----

    @ParameterizedTest(name = "prime {0} sur {1} mois : {2}")
    @CsvSource({
            "541.00, 12, 541.00",   // un an : exactement la prime
            "620.00, 24, 1240.00",  // deux ans : le double
            "600.00, 3, 150.00",    // trois mois : le quart
            "100.00, 1, 8.33",      // un mois, arrondi au centime
            "100.00, 7, 58.33"
    })
    void montantDuProportionnelAuxMoisCouverts(String prime, int nbMois, String attendu) {
        assertEquals(new BigDecimal(attendu), Paiement.montantDu(new BigDecimal(prime), nbMois));
    }

    @Test
    void montantDuInvalide() {
        assertThrows(IllegalArgumentException.class, () -> Paiement.montantDu(null, 12));
        assertThrows(IllegalArgumentException.class, () -> Paiement.montantDu(BigDecimal.ZERO, 12));
        assertThrows(IllegalArgumentException.class, () -> Paiement.montantDu(new BigDecimal("100"), 0));
    }

    @Test
    void contratDeTroisMoisSommeExacteEgaleAuQuartDeLaPrime() {
        LocalDate debut = LocalDate.of(2027, 1, 15);
        int nbMois = Paiement.nombreMensualites(debut, debut.plusMonths(3));
        BigDecimal du = Paiement.montantDu(new BigDecimal("541.00"), nbMois);
        List<BigDecimal> montants = Paiement.calculerMensualites(du, nbMois);
        assertEquals(3, montants.size());
        assertEquals(new BigDecimal("135.25"), du);
        assertEquals(0, somme(montants).compareTo(du));
    }
}
