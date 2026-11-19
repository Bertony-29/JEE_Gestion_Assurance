package j2e_assurance.service.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.util.ValidationUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contrôle de la saisie d'une garantie : aucune base nécessaire.
 */
class FormulaireGarantieTest {

    @Test
    void uneSaisieCorrecteNeDonneAucuneErreur() {
        assertTrue(new FormulaireGarantie("Vol", "Vol du bien assuré").valider().isEmpty());
    }

    @Test
    void laDescriptionEstFacultative() {
        assertTrue(new FormulaireGarantie("Vol", null).valider().isEmpty());
        assertTrue(new FormulaireGarantie("Vol", "   ").valider().isEmpty());
    }

    @Test
    void unNomVideEstRefuse() {
        assertEquals(ValidationUtil.MESSAGE_OBLIGATOIRE, new FormulaireGarantie("", null).valider().get("nom"));
        assertTrue(new FormulaireGarantie("  ", null).valider().containsKey("nom"));
        assertTrue(new FormulaireGarantie(null, null).valider().containsKey("nom"));
    }

    @Test
    void unNomDeCentUnCaracteresEstRefuseEtCentEstAccepte() {
        assertTrue(new FormulaireGarantie("a".repeat(101), null).valider().containsKey("nom"));
        assertTrue(new FormulaireGarantie("a".repeat(100), null).valider().isEmpty());
    }

    @Test
    void uneDescriptionTropLongueEstRefusee() {
        assertTrue(new FormulaireGarantie("Vol", "d".repeat(2001)).valider().containsKey("description"));
        assertTrue(new FormulaireGarantie("Vol", "d".repeat(2000)).valider().isEmpty());
    }

    @Test
    void lesValeursSontNettoyeesDesEspacesDeBord() {
        FormulaireGarantie formulaire = new FormulaireGarantie("  Vol  ", "  texte  ");
        assertEquals("Vol", formulaire.nomNettoye());
        assertEquals("texte", formulaire.descriptionNettoyee());
    }

    @Test
    void uneDescriptionVideDevientNull() {
        assertNull(new FormulaireGarantie("Vol", "   ").descriptionNettoyee());
        assertNull(new FormulaireGarantie("Vol", null).descriptionNettoyee());
        assertNull(new FormulaireGarantie(null, null).nomNettoye());
    }

    @Test
    void depuisUneGarantiePrerempliLeFormulaire() {
        FormulaireGarantie formulaire = FormulaireGarantie.depuis(new Garantie("Incendie", "Feu et explosion"));
        assertEquals("Incendie", formulaire.getNom());
        assertEquals("Feu et explosion", formulaire.getDescription());
        assertTrue(formulaire.valider().isEmpty());
    }
}
