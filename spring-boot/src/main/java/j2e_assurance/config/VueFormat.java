package j2e_assurance.config;

import j2e_assurance.security.Connexions;
import j2e_assurance.security.UtilisateurConnecte;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Aides d'affichage des vues Thymeleaf, appelées par le nom du bean : {@code th:text="${@vue.date(contrat.dateDebut)}"}.
 *
 * <p>Elles remplacent la balise {@code ga:date} et les {@code fmt:} de la version J2EE avec les mêmes formats
 * ({@code dd/MM/yyyy}, {@code dd/MM/yyyy 'à' HH:mm}, {@code #,##0.00 €} avec les symboles français, dont le séparateur
 * de milliers U+202F). Une valeur absente donne une chaîne vide, comme avant.</p>
 */
@Component("vue")
public class VueFormat {

    private static final Locale FRANCAIS = Locale.FRANCE;
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter JOUR_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    /**
     * Date au format français : {@code 20/11/2026} pour un jour, {@code 20/11/2026 à 14:05} pour un jour et une heure.
     * Accepte {@link LocalDate}, {@link LocalDateTime}, {@link java.sql.Date} et {@link java.sql.Timestamp} (SQL natif).
     *
     * @param valeur date à afficher, ou {@code null}
     * @return le texte, ou une chaîne vide
     */
    public String date(Object valeur) {
        Object date = valeur;
        if (date instanceof java.sql.Timestamp horodatage) {
            date = horodatage.toLocalDateTime();
        } else if (date instanceof java.sql.Date jour) {
            date = jour.toLocalDate();
        }
        if (date instanceof LocalDateTime jourHeure) {
            return jourHeure.format(JOUR_HEURE);
        }
        if (date instanceof LocalDate jour) {
            return jour.format(JOUR);
        }
        return "";
    }

    /**
     * Date reçue au format {@code yyyy-MM-dd} (paramètre d'adresse, valeur de formulaire) affichée en {@code dd/MM/yyyy}.
     *
     * @param iso date au format ISO, ou {@code null}
     * @return le texte, ou une chaîne vide si la valeur est absente ou mal formée
     */
    public String dateIso(String iso) {
        if (iso == null || iso.isBlank()) {
            return "";
        }
        try {
            return LocalDate.parse(iso.trim()).format(JOUR);
        } catch (DateTimeParseException e) {
            return "";
        }
    }

    /**
     * Montant en euros : {@code 1 234,50 €}.
     *
     * @param montant montant, ou {@code null}
     * @return le texte, ou une chaîne vide
     */
    public String euros(Number montant) {
        if (montant == null) {
            return "";
        }
        return new DecimalFormat("#,##0.00 €", DecimalFormatSymbols.getInstance(FRANCAIS)).format(montant);
    }

    /**
     * Nombre avec un nombre fixe de décimales et le séparateur de milliers français : {@code decimal(1234.5, 2)} donne
     * {@code 1 234,50}.
     *
     * @param nombre    valeur, ou {@code null}
     * @param decimales nombre de chiffres après la virgule
     * @return le texte, ou une chaîne vide
     */
    public String decimal(Number nombre, int decimales) {
        if (nombre == null) {
            return "";
        }
        NumberFormat format = NumberFormat.getNumberInstance(FRANCAIS);
        format.setMinimumFractionDigits(decimales);
        format.setMaximumFractionDigits(decimales);
        return format.format(nombre);
    }

    /**
     * Utilisateur connecté, pour le menu du gabarit (aussi sur les pages d'erreur).
     *
     * @return l'utilisateur, ou {@code null} pour un visiteur anonyme
     */
    public UtilisateurConnecte utilisateur() {
        return Connexions.courant();
    }
}
