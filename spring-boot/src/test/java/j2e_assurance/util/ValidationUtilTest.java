package j2e_assurance.util;

import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.security.UtilisateurConnecte;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Contrôle commun des saisies. */
class ValidationUtilTest {

    @Test
    void texteObligatoireEtBorne() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals("Dupont", ValidationUtil.texte("  Dupont ", "nom", 10, erreurs));
        assertTrue(erreurs.isEmpty());

        assertNull(ValidationUtil.texte("   ", "nom", 10, erreurs));
        assertEquals(ValidationUtil.MESSAGE_OBLIGATOIRE, erreurs.get("nom"));

        assertNull(ValidationUtil.texte("abcdefghijk", "prenom", 10, erreurs));
        assertTrue(erreurs.containsKey("prenom"));
    }

    @Test
    void texteFacultatifVideSansErreur() {
        Map<String, String> erreurs = new HashMap<>();
        assertNull(ValidationUtil.texteFacultatif(null, "adresse", 5, erreurs));
        assertNull(ValidationUtil.texteFacultatif("  ", "adresse", 5, erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.texteFacultatif("trop long", "adresse", 5, erreurs));
        assertTrue(erreurs.containsKey("adresse"));
    }

    @Test
    void entierDansSesBornes() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals(12, ValidationUtil.entier(" 12 ", "duree", 1, 60, erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.entier("0", "a", 1, 60, erreurs));
        assertNull(ValidationUtil.entier("61", "b", 1, 60, erreurs));
        assertNull(ValidationUtil.entier("douze", "c", 1, 60, erreurs));
        assertNull(ValidationUtil.entier("", "d", 1, 60, erreurs));
        assertEquals(4, erreurs.size());
    }

    @Test
    void decimalStrictementPositifADeuxDecimales() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals(new BigDecimal("45.08"), ValidationUtil.decimalPositif("45,08", "montant", erreurs));
        assertEquals(new BigDecimal("10.50"), ValidationUtil.decimalPositif("10.50", "prime", erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.decimalPositif("0", "a", erreurs));
        assertNull(ValidationUtil.decimalPositif("-3", "b", erreurs));
        assertNull(ValidationUtil.decimalPositif("1.234", "c", erreurs));
        assertNull(ValidationUtil.decimalPositif("abc", "d", erreurs));
        assertEquals(4, erreurs.size());
    }

    @Test
    void dateAuFormatIso() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals(LocalDate.of(2026, 11, 29), ValidationUtil.date("2026-11-29", "debut", erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.date("29/11/2026", "a", erreurs));
        assertNull(ValidationUtil.date("2026-02-30", "b", erreurs));
        assertNull(ValidationUtil.date(null, "c", erreurs));
        assertEquals(3, erreurs.size());
    }

    @Test
    void decimalBorneParLaColonneNumeric12Virgule2() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals(new BigDecimal("9999999999.99"),
                ValidationUtil.decimalPositif("9999999999,99", "montant", erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.decimalPositif("10000000000", "a", erreurs));
        assertNull(ValidationUtil.decimalPositif("100000000000", "b", erreurs));
        assertNull(ValidationUtil.decimalPositif("1E+20", "c", erreurs));
        assertNull(ValidationUtil.decimalPositif("1e2", "d", erreurs));
        assertEquals(4, erreurs.size());
        assertTrue(erreurs.get("a").contains("9 999 999 999,99"), erreurs.get("a"));
    }

    @Test
    void dateDontLAnneeEstHorsBornesRefusee() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals(LocalDate.of(1900, 1, 1), ValidationUtil.date("1900-01-01", "a", erreurs));
        assertEquals(LocalDate.of(2200, 12, 31), ValidationUtil.date("2200-12-31", "b", erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.date("+10000000-01-01", "c", erreurs));
        assertNull(ValidationUtil.date("1899-12-31", "d", erreurs));
        assertNull(ValidationUtil.date("2201-01-01", "e", erreurs));
        assertEquals(3, erreurs.size());
        assertTrue(erreurs.get("c").contains("1900") && erreurs.get("c").contains("2200"), erreurs.get("c"));
    }

    @Test
    void emailBienForme() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals("alice@exemple.fr", ValidationUtil.email(" alice@exemple.fr ", "email", erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.email("alice", "a", erreurs));
        assertNull(ValidationUtil.email("alice@exemple", "b", erreurs));
        assertNull(ValidationUtil.email("a b@exemple.fr", "c", erreurs));
        assertNull(ValidationUtil.email("", "d", erreurs));
        assertEquals(4, erreurs.size());
    }

    @Test
    void valeurDEnumeration() {
        Map<String, String> erreurs = new HashMap<>();
        StatutContrat premier = StatutContrat.values()[0];
        assertEquals(premier, ValidationUtil.enumeration(StatutContrat.class, premier.name(), "statut", erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.enumeration(StatutContrat.class, "INCONNU", "statut", erreurs));
        assertTrue(erreurs.containsKey("statut"));
    }

    @Test
    void valeurDansUneListeFermee() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals("tout", ValidationUtil.dansListe(" tout ", "filtre", erreurs, "tout", "attente"));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.dansListe("autre", "filtre", erreurs, "tout", "attente"));
        assertEquals("Valeur non autorisée.", erreurs.get("filtre"));
        erreurs.clear();
        assertNull(ValidationUtil.dansListe(null, "filtre", erreurs, "tout"));
        assertEquals(ValidationUtil.MESSAGE_OBLIGATOIRE, erreurs.get("filtre"));
    }

    @Test
    void identifiantStrictementPositif() {
        Map<String, String> erreurs = new HashMap<>();
        assertEquals(7L, ValidationUtil.identifiant("7", "id", erreurs));
        assertTrue(erreurs.isEmpty());
        assertNull(ValidationUtil.identifiant("0", "a", erreurs));
        assertNull(ValidationUtil.identifiant("x", "b", erreurs));
        assertNull(ValidationUtil.identifiant(null, "c", erreurs));
        assertEquals(3, erreurs.size());

        assertEquals(3L, ValidationUtil.identifiantOuNull(" 3 "));
        assertNull(ValidationUtil.identifiantOuNull("-1"));
        assertNull(ValidationUtil.identifiantOuNull("abc"));
        assertNull(ValidationUtil.identifiantOuNull(null));
    }

    @Test
    void accueilSelonLeRole() {
        assertEquals("/admin", UtilisateurConnecte.accueil("ADMIN"));
        assertEquals("/agent", UtilisateurConnecte.accueil("AGENT"));
        assertEquals("/espace-client", UtilisateurConnecte.accueil("CLIENT"));
        assertEquals("/connexion", UtilisateurConnecte.accueil(null));
    }
}
