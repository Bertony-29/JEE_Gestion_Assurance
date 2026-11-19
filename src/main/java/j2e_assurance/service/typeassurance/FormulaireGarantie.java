package j2e_assurance.service.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.util.ValidationUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Saisie du formulaire d'une garantie : garde les valeurs brutes pour le réaffichage
 * et les contrôle sans base (l'unicité du nom est vérifiée par le service).
 */
public class FormulaireGarantie {

    /** Longueur maximale du nom (colonne nom de garanties). */
    public static final int NOM_MAX = 100;
    /** Longueur maximale de la description. */
    public static final int DESCRIPTION_MAX = 2000;

    private final String nom;
    private final String description;

    /**
     * @param nom nom saisi
     * @param description description saisie, éventuellement vide
     */
    public FormulaireGarantie(String nom, String description) {
        this.nom = nom;
        this.description = description;
    }

    /**
     * Formulaire prérempli avec une garantie existante (modification).
     *
     * @param garantie garantie à modifier
     * @return le formulaire prérempli
     */
    public static FormulaireGarantie depuis(Garantie garantie) {
        return new FormulaireGarantie(garantie.getNom(), garantie.getDescription());
    }

    /**
     * Contrôle la saisie.
     *
     * @return les erreurs par champ (nom, description), vide si la saisie est correcte
     */
    public Map<String, String> valider() {
        Map<String, String> erreurs = new LinkedHashMap<>();
        ValidationUtil.texte(nom, "nom", NOM_MAX, erreurs);
        ValidationUtil.texteFacultatif(description, "description", DESCRIPTION_MAX, erreurs);
        return erreurs;
    }

    /** @return le nom sans espaces de bord */
    public String nomNettoye() {
        return nom == null ? null : nom.trim();
    }

    /** @return la description sans espaces de bord, ou null si elle est vide */
    public String descriptionNettoyee() {
        return ValidationUtil.estVide(description) ? null : description.trim();
    }

    /** @return le nom saisi */
    public String getNom() {
        return nom;
    }

    /** @return la description saisie */
    public String getDescription() {
        return description;
    }
}
