package j2e_assurance.service.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Calcul de la prime indicative et registre des calculs : aucune base nécessaire.
 */
class CalculPrimeTest {

    /** Type sans base de données : l'id des garanties est fixé à la main (leur égalité en dépend). */
    private static TypeAssurance type(String prix, String code, int nbGaranties) {
        TypeAssurance type = new TypeAssurance("Type de test", null, prix == null ? null : new BigDecimal(prix));
        type.setCode(code);
        for (long i = 1; i <= nbGaranties; i++) {
            Garantie garantie = new Garantie("Garantie " + i, null);
            garantie.setId(i);
            type.ajouterGarantie(garantie);
        }
        return type;
    }

    @Test
    void unCodeAbsentDonneLeCalculParDefaut() {
        assertInstanceOf(CalculPrimeParDefaut.class, RegistreCalculsPrime.pour((String) null));
        assertNull(RegistreCalculsPrime.pour((String) null).code());
    }

    @Test
    void unCodeInconnuOuVideDonneLeCalculParDefaut() {
        assertEquals(CalculPrimeParDefaut.class, RegistreCalculsPrime.pour("INCONNU").getClass());
        assertEquals(CalculPrimeParDefaut.class, RegistreCalculsPrime.pour("").getClass());
        assertEquals(CalculPrimeParDefaut.class, RegistreCalculsPrime.pour("auto").getClass());
    }

    @Test
    void leRegistreDonneLaMemeInstanceParDefautPourTousLesCodesInconnus() {
        assertSame(RegistreCalculsPrime.pour("X1"), RegistreCalculsPrime.pour("X2"));
    }

    @Test
    void lesCinqCodesDonnentLeurClasse() {
        assertEquals(CalculPrimeAutomobile.class, RegistreCalculsPrime.pour("AUTO").getClass());
        assertEquals(CalculPrimeHabitation.class, RegistreCalculsPrime.pour("HABITATION").getClass());
        assertEquals(CalculPrimeSante.class, RegistreCalculsPrime.pour("SANTE").getClass());
        assertEquals(CalculPrimeVoyage.class, RegistreCalculsPrime.pour("VOYAGE").getClass());
        assertEquals(CalculPrimeProfessionnelle.class, RegistreCalculsPrime.pour("PROFESSIONNELLE").getClass());
    }

    @Test
    void chaqueCalculAnnonceLeCodeQuiLeSert() {
        for (String code : new String[] {"AUTO", "HABITATION", "SANTE", "VOYAGE", "PROFESSIONNELLE"}) {
            assertEquals(code, RegistreCalculsPrime.pour(code).code());
        }
    }

    @Test
    void estConnuNeReconnaitQueLesCinqCodes() {
        for (String code : new String[] {"AUTO", "HABITATION", "SANTE", "VOYAGE", "PROFESSIONNELLE"}) {
            assertTrue(RegistreCalculsPrime.estConnu(code), code);
        }
        assertFalse(RegistreCalculsPrime.estConnu(null));
        assertFalse(RegistreCalculsPrime.estConnu(""));
        assertFalse(RegistreCalculsPrime.estConnu("INCONNU"));
        assertFalse(RegistreCalculsPrime.estConnu("auto"));
    }

    @Test
    void leRegistreChoisitLeCalculParLeCodeDuType() {
        assertEquals(CalculPrimeSante.class, RegistreCalculsPrime.pour(type("100", "SANTE", 0)).getClass());
        assertEquals(CalculPrimeParDefaut.class, RegistreCalculsPrime.pour(type("100", null, 0)).getClass());
    }

    @Test
    void calculParDefautPrixCentEtDeuxGaranties() {
        BigDecimal prime = new CalculPrimeParDefaut().calculer(type("100", null, 2));
        assertEquals(new BigDecimal("120.00"), prime);
    }

    @Test
    void calculAutoPrixCentEtDeuxGaranties() {
        BigDecimal prime = RegistreCalculsPrime.pour("AUTO").calculer(type("100", "AUTO", 2));
        assertEquals(new BigDecimal("165.00"), prime);
    }

    @ParameterizedTest(name = "{0} : prix 100 et 2 garanties donnent {1}")
    @CsvSource({
            "AUTO, 165.00",
            "HABITATION, 130.00",
            "SANTE, 170.00",
            "VOYAGE, 110.00",
            "PROFESSIONNELLE, 205.00"
    })
    void calculDesCinqTypes(String code, String attendu) {
        BigDecimal prime = RegistreCalculsPrime.pour(code).calculer(type("100", code, 2));
        assertEquals(new BigDecimal(attendu), prime);
    }

    @Test
    void laPrimeEstToujoursAuCentime() {
        BigDecimal prime = new CalculPrimeParDefaut().calculer(type("100", null, 0));
        assertEquals(2, prime.scale());
        assertEquals(new BigDecimal("100.00"), prime);
    }

    @Test
    void laPrimeEstArrondieAuCentimeParLeHaut() {
        // 0.30 x 1.15 = 0.345 : arrondi à 0.35 (demi vers le haut), pas à 0.34
        assertEquals(new BigDecimal("0.35"), RegistreCalculsPrime.pour("AUTO").calculer(type("0.30", "AUTO", 0)));
        // 10.01 x 1.15 = 11.5115 : arrondi à 11.51
        assertEquals(new BigDecimal("11.51"), RegistreCalculsPrime.pour("AUTO").calculer(type("10.01", "AUTO", 0)));
        // 10.03 x 1.15 = 11.5345 : arrondi à 11.53
        assertEquals(new BigDecimal("11.53"), RegistreCalculsPrime.pour("AUTO").calculer(type("10.03", "AUTO", 0)));
    }

    @Test
    void unPrixNullEstTraiteCommeZero() {
        assertEquals(new BigDecimal("20.00"), new CalculPrimeParDefaut().calculer(type(null, null, 2)));
        assertEquals(new BigDecimal("0.00"), new CalculPrimeParDefaut().calculer(type(null, null, 0)));
    }

    @Test
    void chaqueGarantieAjouteSonSupplement() {
        TypeAssurance type = type("200", "VOYAGE", 0);
        CalculPrime calcul = RegistreCalculsPrime.pour("VOYAGE");
        assertEquals(new BigDecimal("180.00"), calcul.calculer(type));
        Garantie garantie = new Garantie("Annulation", null);
        garantie.setId(99L);
        type.ajouterGarantie(garantie);
        assertEquals(new BigDecimal("190.00"), calcul.calculer(type));
    }

    @Test
    void lExplicationDeChaqueCalculEstNonVide() {
        assertFalse(new CalculPrimeParDefaut().explication().isBlank());
        for (String code : new String[] {"AUTO", "HABITATION", "SANTE", "VOYAGE", "PROFESSIONNELLE"}) {
            assertFalse(RegistreCalculsPrime.pour(code).explication().isBlank(), code);
        }
    }

    @Test
    void lExplicationDonneLeCoefficientEtLeSupplement() {
        String explication = RegistreCalculsPrime.pour("AUTO").explication();
        assertTrue(explication.contains("1.15"), explication);
        assertTrue(explication.contains("25.00"), explication);
    }
}
