package j2e_assurance.service.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.util.ValidationUtil;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Saisie du formulaire d'un type d'assurance : valeurs brutes pour le réaffichage,
 * contrôle sans base (l'unicité du nom et du code et l'existence des garanties
 * cochées sont vérifiées par le service).
 */
public class FormulaireTypeAssurance {

    /** Longueur maximale du nom (colonne nom de types_assurance). */
    public static final int NOM_MAX = 100;
    /** Longueur maximale de la description. */
    public static final int DESCRIPTION_MAX = 2000;
    /** Plus grand prix de base accepté par la colonne NUMERIC(10, 2). */
    public static final BigDecimal PRIX_MAX = new BigDecimal("99999999.99");
    /** Forme d'un code : une lettre majuscule puis lettres, chiffres ou soulignés, 30 caractères au plus. */
    private static final Pattern FORME_CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,29}");

    private final String nom;
    private final String description;
    private final String prixBase;
    private final String code;
    private final int nbGarantiesSaisies;
    private final Set<Long> garantiesCochees = new LinkedHashSet<>();
    private BigDecimal prixValide;

    /**
     * @param nom nom saisi
     * @param description description saisie, éventuellement vide
     * @param prixBase prix de base saisi (virgule ou point)
     * @param code code saisi, éventuellement vide
     * @param garanties identifiants des garanties cochées, éventuellement null
     */
    public FormulaireTypeAssurance(String nom, String description, String prixBase, String code,
                                   String[] garanties) {
        this.nom = nom;
        this.description = description;
        this.prixBase = prixBase;
        this.code = code;
        String[] saisies = garanties == null ? new String[0] : garanties;
        this.nbGarantiesSaisies = saisies.length;
        for (String brut : saisies) {
            Long id = ValidationUtil.identifiantOuNull(brut);
            if (id != null) {
                garantiesCochees.add(id);
            }
        }
    }

    /**
     * Formulaire prérempli avec un type existant (modification).
     *
     * @param type type à modifier
     * @return le formulaire prérempli
     */
    public static FormulaireTypeAssurance depuis(TypeAssurance type) {
        String[] ids = type.getGaranties().stream()
                .map(Garantie::getId)
                .map(String::valueOf)
                .toArray(String[]::new);
        String prix = type.getPrixBase() == null ? null : type.getPrixBase().toPlainString();
        return new FormulaireTypeAssurance(type.getNom(), type.getDescription(), prix, type.getCode(), ids);
    }

    /**
     * Contrôle la saisie.
     *
     * @return les erreurs par champ (nom, description, prixBase, code, garanties), vide si elle est correcte
     */
    public Map<String, String> valider() {
        Map<String, String> erreurs = new LinkedHashMap<>();
        ValidationUtil.texte(nom, "nom", NOM_MAX, erreurs);
        ValidationUtil.texteFacultatif(description, "description", DESCRIPTION_MAX, erreurs);
        prixValide = ValidationUtil.decimalPositif(prixBase, "prixBase", erreurs);
        if (prixValide != null && prixValide.compareTo(PRIX_MAX) > 0) {
            erreurs.put("prixBase", "Le prix de base ne peut pas dépasser 99 999 999,99.");
            prixValide = null;
        }
        String codeNettoye = codeNettoye();
        if (codeNettoye != null && !FORME_CODE.matcher(codeNettoye).matches()) {
            erreurs.put("code", "Le code commence par une lettre et ne contient que des lettres, des chiffres"
                    + " ou des soulignés (30 caractères au plus).");
        }
        if (garantiesCochees.size() != nbGarantiesSaisies) {
            erreurs.put("garanties", "Une garantie cochée est invalide.");
        }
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

    /** @return le code en majuscules sans espaces de bord, ou null s'il est vide */
    public String codeNettoye() {
        return ValidationUtil.estVide(code) ? null : code.trim().toUpperCase(Locale.ROOT);
    }

    /** @return le prix de base contrôlé par {@link #valider()}, ou null s'il est invalide */
    public BigDecimal prixValide() {
        return prixValide;
    }

    /** @return les identifiants des garanties cochées (pour cocher les cases au réaffichage) */
    public Set<Long> getGarantiesCochees() {
        return garantiesCochees;
    }

    /** @return le nom saisi */
    public String getNom() {
        return nom;
    }

    /** @return la description saisie */
    public String getDescription() {
        return description;
    }

    /** @return le prix de base saisi */
    public String getPrixBase() {
        return prixBase;
    }

    /** @return le code saisi */
    public String getCode() {
        return code;
    }
}
