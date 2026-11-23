package j2e_assurance.dto.contrat;

import j2e_assurance.util.ValidationUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests de la validation de {@link FormulaireContrat}. */
class FormulaireContratTest {

    private static FormulaireContrat formulaire(String client, String type, String debut, String fin,
                                          String prime, String... garanties) {
        return new FormulaireContrat(client, type, debut, fin, prime, garanties);
    }

    private static FormulaireContrat valide() {
        return formulaire("3", "2", "2026-01-01", "2026-12-31", "480.00", "5", "6");
    }

    // ----- validerCreation : cas valide -----

    @Test
    void creationValideDonneLesValeursConverties() {
        FormulaireContrat form = valide();
        assertTrue(form.validerCreation().isEmpty());
        assertEquals(3L, form.getClientIdValeur());
        assertEquals(2L, form.getTypeIdValeur());
        assertEquals(LocalDate.of(2026, 1, 1), form.getDateDebutValeur());
        assertEquals(LocalDate.of(2026, 12, 31), form.getDateFinValeur());
        assertEquals(new BigDecimal("480.00"), form.getPrimeValeur());
        assertEquals(Set.of(5L, 6L), form.getGarantieIdsValeur());
    }

    @Test
    void creationAccepteLaVirguleDecimaleEtLesEspaces() {
        FormulaireContrat form = formulaire(" 3 ", " 2 ", " 2026-01-01 ", " 2026-12-31 ", " 45,08 ", " 5 ");
        assertTrue(form.validerCreation().isEmpty());
        assertEquals(new BigDecimal("45.08"), form.getPrimeValeur());
        assertEquals("3", form.getClientId());
        assertEquals("2026-01-01", form.getDateDebut());
    }

    @Test
    void creationSansGarantieEstRefusee() {
        FormulaireContrat form = new FormulaireContrat("3", "2", "2026-01-01", "2026-12-31", "480", null);
        Map<String, String> erreurs = form.validerCreation();
        assertEquals(1, erreurs.size());
        assertEquals("Choisissez au moins une garantie.", erreurs.get("garantieIds"));
        assertTrue(form.getGarantieIdsValeur().isEmpty());
        assertTrue(form.getGarantieIds().isEmpty());
    }

    @Test
    void garantiesSansDoublon() {
        FormulaireContrat form = formulaire("3", "2", "2026-01-01", "2026-12-31", "480", "5", "5", " 5 ", "6");
        assertTrue(form.validerCreation().isEmpty());
        assertEquals(2, form.getGarantieIdsValeur().size());
        assertEquals(Set.of(5L, 6L), form.getGarantieIdsValeur());
    }

    // ----- validerCreation : erreurs -----

    @Test
    void champsVidesDonnentUneErreurObligatoireParChamp() {
        FormulaireContrat form = new FormulaireContrat(null, "", "  ", null, "", null);
        Map<String, String> erreurs = form.validerCreation();
        for (String champ : List.of("clientId", "typeId", "dateDebut", "dateFin", "prime")) {
            assertEquals(ValidationUtil.MESSAGE_OBLIGATOIRE, erreurs.get(champ), champ);
        }
        assertEquals("Choisissez au moins une garantie.", erreurs.get("garantieIds"));
        assertEquals(6, erreurs.size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-3", "abc", "1.5", "99999999999999999999"})
    void identifiantsInvalidesSontRefuses(String valeur) {
        FormulaireContrat form = formulaire(valeur, valeur, "2026-01-01", "2026-12-31", "480", "5");
        Map<String, String> erreurs = form.validerCreation();
        assertTrue(erreurs.containsKey("clientId"), "clientId pour " + valeur);
        assertTrue(erreurs.containsKey("typeId"), "typeId pour " + valeur);
        assertNull(form.getClientIdValeur());
        assertNull(form.getTypeIdValeur());
    }

    @Test
    void garantieInvalideDonneUneErreurSurGarantieIds() {
        FormulaireContrat form = formulaire("3", "2", "2026-01-01", "2026-12-31", "480", "5", "x");
        Map<String, String> erreurs = form.validerCreation();
        assertTrue(erreurs.containsKey("garantieIds"));
        assertEquals(1, erreurs.size());
        assertEquals(Set.of(5L), form.getGarantieIdsValeur());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13-01", "2026-02-30", "01/01/2026", "demain", "2026-1-1"})
    void datesMalFormeesSontRefusees(String valeur) {
        FormulaireContrat form = formulaire("3", "2", valeur, valeur, "480", "5");
        Map<String, String> erreurs = form.validerCreation();
        assertTrue(erreurs.containsKey("dateDebut"), "dateDebut pour " + valeur);
        assertTrue(erreurs.containsKey("dateFin"), "dateFin pour " + valeur);
        assertNull(form.getDateDebutValeur());
        assertNull(form.getDateFinValeur());
    }

    @Test
    void finAvantDebutEstRefuseeSurDateFin() {
        FormulaireContrat form = formulaire("3", "2", "2026-12-31", "2026-01-01", "480", "5");
        Map<String, String> erreurs = form.validerCreation();
        assertEquals(1, erreurs.size());
        assertTrue(erreurs.containsKey("dateFin"));
        assertNull(form.getDateFinValeur());
        assertEquals(LocalDate.of(2026, 12, 31), form.getDateDebutValeur());
    }

    @Test
    void finEgaleAuDebutEstRefusee() {
        FormulaireContrat form = formulaire("3", "2", "2026-06-01", "2026-06-01", "480", "5");
        assertTrue(form.validerCreation().containsKey("dateFin"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "-45,08", "12.345", "12,345", "abc", "1e2x", "10000000000.00"})
    void primesInvalidesSontRefusees(String valeur) {
        FormulaireContrat form = formulaire("3", "2", "2026-01-01", "2026-12-31", valeur, "5");
        Map<String, String> erreurs = form.validerCreation();
        assertEquals(1, erreurs.size(), "erreurs pour " + valeur);
        assertTrue(erreurs.containsKey("prime"), "prime pour " + valeur);
        assertNull(form.getPrimeValeur());
    }

    @Test
    void primeAuMaximumEstAcceptee() {
        FormulaireContrat form = formulaire("3", "2", "2026-01-01", "2026-12-31", "9999999999.99", "5");
        assertTrue(form.validerCreation().isEmpty());
        assertEquals(new BigDecimal("9999999999.99"), form.getPrimeValeur());
    }

    @Test
    void primeAvecZerosFinauxEstAcceptee() {
        FormulaireContrat form = formulaire("3", "2", "2026-01-01", "2026-12-31", "12.500", "5");
        assertTrue(form.validerCreation().isEmpty());
    }

    // ----- validerPeriodeEtPrime -----

    @Test
    void periodeEtPrimeValidesNeControlentNiClientNiType() {
        FormulaireContrat form = new FormulaireContrat(null, null, "2026-01-01", "2026-12-31", "480", null);
        assertTrue(form.validerPeriodeEtPrime().isEmpty());
        assertEquals(LocalDate.of(2026, 1, 1), form.getDateDebutValeur());
        assertEquals(new BigDecimal("480"), form.getPrimeValeur());
        assertNull(form.getClientIdValeur());
    }

    @Test
    void periodeEtPrimeInvalidesDonnentLesErreursDeChamp() {
        FormulaireContrat form = formulaire(null, null, "2026-12-31", "2026-01-01", "0");
        Map<String, String> erreurs = form.validerPeriodeEtPrime();
        assertEquals(2, erreurs.size());
        assertTrue(erreurs.containsKey("dateFin"));
        assertTrue(erreurs.containsKey("prime"));
    }

    @Test
    void periodeEtPrimeVidesSontObligatoires() {
        Map<String, String> erreurs = new FormulaireContrat(null, null, null, null, null, null).validerPeriodeEtPrime();
        assertEquals(3, erreurs.size());
        assertTrue(erreurs.keySet().containsAll(Set.of("dateDebut", "dateFin", "prime")));
    }

    // ----- estCochee -----

    @Test
    void estCocheeRepereLesGarantiesSaisies() {
        FormulaireContrat form = formulaire("3", "2", "2026-01-01", "2026-12-31", "480", "5", " 6 ");
        assertTrue(form.estCochee(5L));
        assertTrue(form.estCochee(6L));
        assertFalse(form.estCochee(7L));
        assertFalse(form.estCochee(null));
    }

    @Test
    void estCocheeSansGarantieSaisieEstFaux() {
        assertFalse(new FormulaireContrat("3", "2", "2026-01-01", "2026-12-31", "480", null).estCochee(5L));
    }

    @Test
    void estCocheeFonctionneAvantValidation() {
        FormulaireContrat form = formulaire("3", "2", "x", "y", "z", "5");
        assertTrue(form.estCochee(5L));
        assertTrue(form.getGarantieIdsValeur().isEmpty());
    }
}
