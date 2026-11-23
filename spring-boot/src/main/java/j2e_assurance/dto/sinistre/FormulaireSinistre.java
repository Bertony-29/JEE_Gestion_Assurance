package j2e_assurance.dto.sinistre;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Données du formulaire de déclaration d'un sinistre,
 * avec une validation indépendante de la servlet.
 *
 * Tous les champs sont conservés sous forme de texte, tels que saisis,
 * pour pouvoir réafficher le formulaire en cas d'erreur.
 */
public class FormulaireSinistre {

    /**
     * Types de sinistre acceptés.
     */
    public static final List<String> TYPES = List.of(
            "ACCIDENT", "VOL", "INCENDIE", "DEGATS_DES_EAUX", "BRIS_DE_GLACE", "AUTRE");

    /**
     * Montant le plus élevé qu'accepte une colonne {@code NUMERIC(12,2)} (montant estimé,
     * montant d'indemnisation).
     */
    public static final BigDecimal MONTANT_MAX = new BigDecimal("9999999999.99");

    /** Message d'un montant au-delà de {@link #MONTANT_MAX}. */
    public static final String MESSAGE_MONTANT_MAX = "Le montant ne peut pas dépasser 9 999 999 999,99 €.";

    private final String contratId;
    private final String dateSinistre;
    private final String typeSinistre;
    private final String description;
    private final String montantEstime;

    public FormulaireSinistre(String contratId, String dateSinistre, String typeSinistre,
                        String description, String montantEstime) {
        this.contratId = nettoyer(contratId);
        this.dateSinistre = nettoyer(dateSinistre);
        this.typeSinistre = nettoyer(typeSinistre);
        this.description = nettoyer(description);
        this.montantEstime = nettoyer(montantEstime);
    }

    /**
     * Vérifie la saisie.
     *
     * @return les erreurs par champ ; une map vide si tout est valide
     */
    public Map<String, String> valider() {
        Map<String, String> erreurs = new LinkedHashMap<>();

        try {
            if (Long.parseLong(contratId) <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            erreurs.put("contratId", "Choisissez un contrat.");
        }

        try {
            LocalDate date = LocalDate.parse(dateSinistre);
            if (date.isAfter(LocalDate.now())) {
                erreurs.put("dateSinistre", "La date du sinistre ne peut pas être dans le futur.");
            }
        } catch (DateTimeParseException exception) {
            erreurs.put("dateSinistre", "Saisissez une date valide.");
        }

        if (!TYPES.contains(typeSinistre)) {
            erreurs.put("typeSinistre", "Choisissez un type de sinistre valide.");
        }

        if (description.length() < 10 || description.length() > 2000) {
            erreurs.put("description", "La description doit contenir entre 10 et 2000 caractères.");
        }

        try {
            BigDecimal montant = getMontantEstimeValeur();
            if (montant.signum() <= 0 || montant.scale() > 2) {
                erreurs.put("montantEstime", "Le montant doit être positif avec au maximum 2 décimales.");
            } else if (montant.compareTo(MONTANT_MAX) > 0) {
                erreurs.put("montantEstime", MESSAGE_MONTANT_MAX);
            }
        } catch (NumberFormatException exception) {
            erreurs.put("montantEstime", "Saisissez un montant valide, par exemple 350,00.");
        }

        return erreurs;
    }

    public String getContratId() { return contratId; }
    public String getDateSinistre() { return dateSinistre; }
    public String getTypeSinistre() { return typeSinistre; }
    public String getDescription() { return description; }
    public String getMontantEstime() { return montantEstime; }

    /**
     * Ces méthodes ne doivent être appelées qu'après une validation réussie.
     */
    public Long getContratIdValeur() { return Long.valueOf(contratId); }
    public LocalDate getDateSinistreValeur() { return LocalDate.parse(dateSinistre); }
    public BigDecimal getMontantEstimeValeur() { return new BigDecimal(montantEstime.replace(',', '.')); }

    private static String nettoyer(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }
}