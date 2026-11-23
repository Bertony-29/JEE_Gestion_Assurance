package j2e_assurance.dto.utilisateur;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lecture et validation de la saisie d'un utilisateur, sans base de données. */
class FormulaireUtilisateurTest {

    private static Map<String, String> valide() {
        Map<String, String> p = new HashMap<>();
        p.put("nom", "Dupont");
        p.put("prenom", "Jean");
        p.put("email", "Jean.Dupont@Exemple.FR");
        p.put("telephone", "06 12 34 56 78");
        p.put("adresse", "12 rue des Lilas, 75010 Paris");
        p.put("motDePasse", "motdepasse1");
        p.put("confirmation", "motdepasse1");
        return p;
    }

    private static Map<String, String> lire(Map<String, String> parametres, boolean avecMotDePasse) {
        Map<String, String> erreurs = new HashMap<>();
        FormulaireUtilisateur.lire(parametres::get, avecMotDePasse, erreurs);
        return erreurs;
    }

    @Test
    void saisieCompleteValideEtEmailEnMinuscules() {
        Map<String, String> erreurs = new HashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(valide()::get, true, erreurs);
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertEquals("Dupont", saisie.getNom());
        assertEquals("Jean", saisie.getPrenom());
        assertEquals("jean.dupont@exemple.fr", saisie.getEmail());
        assertEquals("06 12 34 56 78", saisie.getTelephone());
        assertEquals("12 rue des Lilas, 75010 Paris", saisie.getAdresse());
        assertEquals("motdepasse1", saisie.getMotDePasse());
    }

    @Test
    void chaqueChampManquantEstSignale() {
        for (String champ : new String[] {"nom", "prenom", "email", "motDePasse"}) {
            Map<String, String> parametres = valide();
            parametres.remove(champ);
            Map<String, String> erreurs = lire(parametres, true);
            assertTrue(erreurs.containsKey(champ), "champ " + champ + " manquant non signalé : " + erreurs);
            assertEquals(1, erreurs.size(), "champ " + champ + " : " + erreurs);
        }
    }

    @Test
    void telephoneEtAdresseAbsentsOuVidesSontAcceptesEtRangesNull() {
        Map<String, String> parametres = valide();
        parametres.remove("telephone");
        parametres.put("adresse", "   ");
        Map<String, String> erreurs = new HashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(parametres::get, true, erreurs);
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertNull(saisie.getTelephone());
        assertNull(saisie.getAdresse());

        parametres.put("telephone", "");
        parametres.put("adresse", "");
        erreurs.clear();
        saisie = FormulaireUtilisateur.lire(parametres::get, true, erreurs);
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertNull(saisie.getTelephone());
        assertNull(saisie.getAdresse());
    }

    @Test
    void telephoneInvalideResteGardeTelQuelPourReafficherEtAdresseTropLongueRefusee() {
        Map<String, String> parametres = valide();
        parametres.put("telephone", " 0612 ");
        parametres.put("adresse", "x".repeat(256));
        Map<String, String> erreurs = new HashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(parametres::get, true, erreurs);
        assertTrue(erreurs.containsKey("telephone"));
        assertTrue(erreurs.containsKey("adresse"));
        assertEquals("0612", saisie.getTelephone());
    }

    @Test
    void champBlancEstSignale() {
        Map<String, String> parametres = valide();
        parametres.put("nom", "   ");
        assertTrue(lire(parametres, true).containsKey("nom"));
    }

    @Test
    void emailInvalideEstRefuse() {
        for (String email : new String[] {"pas-un-email", "a@b", "@exemple.fr", "jean@", "jean dupont@exemple.fr"}) {
            Map<String, String> parametres = valide();
            parametres.put("email", email);
            assertTrue(lire(parametres, true).containsKey("email"), email);
        }
    }

    @Test
    void emailInvalideEstGardeTelQuelPourReafficher() {
        Map<String, String> parametres = valide();
        parametres.put("email", " Pas-Un-Email ");
        Map<String, String> erreurs = new HashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(parametres::get, true, erreurs);
        assertEquals("Pas-Un-Email", saisie.getEmail());
    }

    @Test
    void telephoneInvalideEstRefuse() {
        for (String telephone : new String[] {"abcdefghij", "06 12 34 AB 78", "061234567", "+3361234", "0612345678901234"}) {
            Map<String, String> parametres = valide();
            parametres.put("telephone", telephone);
            assertTrue(lire(parametres, true).containsKey("telephone"), telephone);
        }
    }

    @Test
    void telephoneValideEstAccepte() {
        for (String telephone : new String[] {"06 12 34 56 78", "+33612345678", "06.12.34.56.78", "0612345678"}) {
            Map<String, String> parametres = valide();
            parametres.put("telephone", telephone);
            assertFalse(lire(parametres, true).containsKey("telephone"), telephone);
        }
    }

    @Test
    void motDePasseDeSeptCaracteresRefuseHuitAccepte() {
        Map<String, String> parametres = valide();
        parametres.put("motDePasse", "abcdefg");
        parametres.put("confirmation", "abcdefg");
        assertTrue(lire(parametres, true).containsKey("motDePasse"));

        parametres.put("motDePasse", "abcdefgh");
        parametres.put("confirmation", "abcdefgh");
        assertTrue(lire(parametres, true).isEmpty());
    }

    @Test
    void confirmationDifferenteEstSignaleeSousConfirmation() {
        Map<String, String> parametres = valide();
        parametres.put("confirmation", "autrechose1");
        Map<String, String> erreurs = lire(parametres, true);
        assertTrue(erreurs.containsKey("confirmation"));
        assertFalse(erreurs.containsKey("motDePasse"));
    }

    @Test
    void motDePasseDePlusDe72OctetsEstRefuse() {
        Map<String, String> parametres = valide();
        String soixanteTreize = "a".repeat(73);
        parametres.put("motDePasse", soixanteTreize);
        parametres.put("confirmation", soixanteTreize);
        assertTrue(lire(parametres, true).containsKey("motDePasse"));

        String soixanteDouze = "a".repeat(72);
        parametres.put("motDePasse", soixanteDouze);
        parametres.put("confirmation", soixanteDouze);
        assertTrue(lire(parametres, true).isEmpty());
    }

    @Test
    void laLimiteSeMesureEnOctetsEtNonEnCaracteres() {
        // 40 caractères mais 80 octets en UTF-8
        String accentue = "é".repeat(40);
        Map<String, String> parametres = valide();
        parametres.put("motDePasse", accentue);
        parametres.put("confirmation", accentue);
        assertTrue(lire(parametres, true).containsKey("motDePasse"));
    }

    @Test
    void sansMotDePasseOnNeLExigePas() {
        Map<String, String> parametres = valide();
        parametres.remove("motDePasse");
        parametres.remove("confirmation");
        Map<String, String> erreurs = new HashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(parametres::get, false, erreurs);
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertNull(saisie.getMotDePasse());
    }

    @Test
    void sansMotDePasseUnMotDePasseFourniEstIgnore() {
        Map<String, String> parametres = valide();
        parametres.put("motDePasse", "court");
        Map<String, String> erreurs = new HashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(parametres::get, false, erreurs);
        assertTrue(erreurs.isEmpty());
        assertNull(saisie.getMotDePasse());
    }
}
