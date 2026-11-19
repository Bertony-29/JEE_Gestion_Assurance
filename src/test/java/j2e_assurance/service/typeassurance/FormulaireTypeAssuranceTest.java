package j2e_assurance.service.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.util.ValidationUtil;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contrôle de la saisie d'un type d'assurance : aucune base nécessaire.
 */
class FormulaireTypeAssuranceTest {

    private static FormulaireTypeAssurance saisie(String nom, String prix, String code, String... garanties) {
        return new FormulaireTypeAssurance(nom, "Une description", prix, code, garanties);
    }

    private static Map<String, String> erreursDe(String nom, String prix, String code, String... garanties) {
        return saisie(nom, prix, code, garanties).valider();
    }

    @Test
    void uneSaisieCorrecteNeDonneAucuneErreur() {
        FormulaireTypeAssurance formulaire = saisie("Auto jeune", "450,50", "auto", "1", "2");
        assertTrue(formulaire.valider().isEmpty());
        assertEquals(0, new BigDecimal("450.50").compareTo(formulaire.prixValide()));
        assertEquals("AUTO", formulaire.codeNettoye());
        assertEquals(Set.of(1L, 2L), formulaire.getGarantiesCochees());
    }

    @Test
    void sansGarantieNiCodeLaSaisieResteCorrecte() {
        FormulaireTypeAssurance formulaire = new FormulaireTypeAssurance("Vie", null, "300", "", null);
        assertTrue(formulaire.valider().isEmpty());
        assertTrue(formulaire.getGarantiesCochees().isEmpty());
        assertNull(formulaire.codeNettoye());
        assertNull(formulaire.descriptionNettoyee());
    }

    @Test
    void unNomVideEstRefuse() {
        assertEquals(ValidationUtil.MESSAGE_OBLIGATOIRE, erreursDe("", "10", null).get("nom"));
        assertTrue(erreursDe("   ", "10", null).containsKey("nom"));
        assertTrue(erreursDe(null, "10", null).containsKey("nom"));
    }

    @Test
    void unNomDeCentUnCaracteresEstRefuseEtCentEstAccepte() {
        assertTrue(erreursDe("a".repeat(101), "10", null).containsKey("nom"));
        assertFalse(erreursDe("a".repeat(100), "10", null).containsKey("nom"));
    }

    @Test
    void leNomEstNettoyeDesEspacesDeBord() {
        assertEquals("Auto", saisie("  Auto  ", "10", null).nomNettoye());
    }

    @Test
    void uneDescriptionTropLongueEstRefusee() {
        FormulaireTypeAssurance trop = new FormulaireTypeAssurance("Auto", "d".repeat(2001), "10", null, null);
        FormulaireTypeAssurance limite = new FormulaireTypeAssurance("Auto", "d".repeat(2000), "10", null, null);
        assertTrue(trop.valider().containsKey("description"));
        assertTrue(limite.valider().isEmpty());
    }

    @Test
    void unPrixVideEstRefuse() {
        assertEquals(ValidationUtil.MESSAGE_OBLIGATOIRE, erreursDe("Auto", "", null).get("prixBase"));
        assertTrue(erreursDe("Auto", null, null).containsKey("prixBase"));
        assertTrue(erreursDe("Auto", "  ", null).containsKey("prixBase"));
    }

    @Test
    void unPrixNegatifOuNulEstRefuse() {
        assertTrue(erreursDe("Auto", "-5", null).containsKey("prixBase"));
        assertTrue(erreursDe("Auto", "0", null).containsKey("prixBase"));
        assertTrue(erreursDe("Auto", "0,00", null).containsKey("prixBase"));
    }

    @Test
    void unPrixNonNumeriqueEstRefuse() {
        assertTrue(erreursDe("Auto", "abc", null).containsKey("prixBase"));
        assertTrue(erreursDe("Auto", "12 euros", null).containsKey("prixBase"));
    }

    @Test
    void unPrixAvecTroisDecimalesEstRefuse() {
        assertTrue(erreursDe("Auto", "12.345", null).containsKey("prixBase"));
        assertTrue(erreursDe("Auto", "12,345", null).containsKey("prixBase"));
        assertFalse(erreursDe("Auto", "12.500", null).containsKey("prixBase"));
    }

    @Test
    void unPrixAuDelaDeLaColonneEstRefuse() {
        FormulaireTypeAssurance trop = saisie("Auto", "100000000", null);
        assertTrue(trop.valider().containsKey("prixBase"));
        assertNull(trop.prixValide());
        assertTrue(erreursDe("Auto", "99999999.995", null).containsKey("prixBase"));
        assertTrue(erreursDe("Auto", "100000000.00", null).containsKey("prixBase"));
    }

    @Test
    void lePrixMaximalEstAccepte() {
        FormulaireTypeAssurance formulaire = saisie("Auto", "99999999.99", null);
        assertTrue(formulaire.valider().isEmpty());
        assertEquals(0, FormulaireTypeAssurance.PRIX_MAX.compareTo(formulaire.prixValide()));
    }

    @Test
    void laVirguleEstAccepteeCommeSeparateurDecimal() {
        FormulaireTypeAssurance formulaire = saisie("Auto", "450,50", null);
        assertTrue(formulaire.valider().isEmpty());
        assertEquals(0, new BigDecimal("450.50").compareTo(formulaire.prixValide()));
    }

    @Test
    void lePrixValideEstNullTantQueLaSaisieEstInvalide() {
        FormulaireTypeAssurance formulaire = saisie("Auto", "abc", null);
        formulaire.valider();
        assertNull(formulaire.prixValide());
    }

    @Test
    void leCodeEstFacultatif() {
        assertFalse(erreursDe("Auto", "10", null).containsKey("code"));
        assertFalse(erreursDe("Auto", "10", "").containsKey("code"));
        assertFalse(erreursDe("Auto", "10", "   ").containsKey("code"));
        assertNull(saisie("Auto", "10", "  ").codeNettoye());
    }

    @Test
    void leCodeEstMisEnMajuscules() {
        assertEquals("AUTO", saisie("Auto", "10", "auto").codeNettoye());
        assertEquals("A_B1", saisie("Auto", "10", " a_b1 ").codeNettoye());
        assertFalse(erreursDe("Auto", "10", "auto").containsKey("code"));
    }

    @Test
    void leCodeDeFormeInvalideEstRefuse() {
        assertTrue(erreursDe("Auto", "10", "1A").containsKey("code"));
        assertTrue(erreursDe("Auto", "10", "A-B").containsKey("code"));
        assertTrue(erreursDe("Auto", "10", "A B").containsKey("code"));
        assertTrue(erreursDe("Auto", "10", "A".repeat(31)).containsKey("code"));
    }

    @Test
    void leCodeDeTrenteCaracteresEstAccepte() {
        assertFalse(erreursDe("Auto", "10", "A".repeat(30)).containsKey("code"));
        assertFalse(erreursDe("Auto", "10", "A").containsKey("code"));
    }

    @Test
    void uneGarantieCocheeNonNumeriqueEstRefusee() {
        assertTrue(erreursDe("Auto", "10", null, "1", "abc").containsKey("garanties"));
    }

    @Test
    void uneGarantieCocheeNegativeOuNulleOuVideEstRefusee() {
        assertTrue(erreursDe("Auto", "10", null, "-4").containsKey("garanties"));
        assertTrue(erreursDe("Auto", "10", null, "0").containsKey("garanties"));
        assertTrue(erreursDe("Auto", "10", null, "").containsKey("garanties"));
    }

    @Test
    void lesGarantiesValidesNeDonnentPasDErreur() {
        assertFalse(erreursDe("Auto", "10", null, "3", "7", "12").containsKey("garanties"));
    }

    @Test
    void depuisUnTypePrerempliLeFormulaire() {
        TypeAssurance type = new TypeAssurance("Auto", "Voitures", new BigDecimal("450.50"));
        type.setCode("AUTO");
        for (long id : new long[] {4L, 9L}) {
            Garantie garantie = new Garantie("G" + id, null);
            garantie.setId(id);
            type.ajouterGarantie(garantie);
        }
        FormulaireTypeAssurance formulaire = FormulaireTypeAssurance.depuis(type);
        assertEquals("Auto", formulaire.getNom());
        assertEquals("Voitures", formulaire.getDescription());
        assertEquals("450.50", formulaire.getPrixBase());
        assertEquals("AUTO", formulaire.getCode());
        assertEquals(Set.of(4L, 9L), formulaire.getGarantiesCochees());
        assertTrue(formulaire.valider().isEmpty());
    }

    @Test
    void depuisUnTypeSansPrixNiCodeNeLeveAucuneErreur() {
        FormulaireTypeAssurance formulaire = FormulaireTypeAssurance.depuis(new TypeAssurance());
        assertNull(formulaire.getPrixBase());
        assertNull(formulaire.getCode());
        assertTrue(formulaire.getGarantiesCochees().isEmpty());
    }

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
}
