package j2e_assurance.model.paiement;

import j2e_assurance.model.contrat.Contrat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Échéance ou paiement rattaché à un contrat (module P5), table {@code paiements}.
 *
 * Une échéance est un paiement EN_ATTENTE daté ({@code dateEcheance}). Quand le règlement est
 * enregistré, le paiement passe PAYE avec une date de paiement et un mode. Les transitions
 * autorisées sont portées par {@link StatutPaiement#peutPasserA(StatutPaiement)} : le statut ne
 * change que par {@link #payer}, {@link #annuler} et {@link #marquerEnRetardSi}.
 */
@Entity
@Table(name = "paiements")
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal montant;

    @Column(name = "date_echeance", nullable = false)
    private LocalDate dateEcheance;

    @Column(name = "date_paiement")
    private LocalDate datePaiement;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ModePaiement mode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutPaiement statut = StatutPaiement.EN_ATTENTE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contrat_id", nullable = false)
    private Contrat contrat;

    public Paiement() {
    }

    /**
     * Crée une échéance EN_ATTENTE.
     *
     * @param montant      montant dû
     * @param dateEcheance date à laquelle le paiement est dû
     * @param contrat      contrat concerné
     */
    public Paiement(BigDecimal montant, LocalDate dateEcheance, Contrat contrat) {
        this.montant = montant;
        this.dateEcheance = dateEcheance;
        this.contrat = contrat;
        this.statut = StatutPaiement.EN_ATTENTE;
    }

    // ----- Règles métier -----

    /** Nombre de mois d'une année : la prime d'un contrat est annuelle. */
    public static final int MOIS_PAR_AN = 12;

    /**
     * Compte les mensualités d'un contrat : une par mois couvert, un mois commencé étant dû entier.
     * L'échéance k (k = 0, 1, ...) tombe le {@code debut.plusMonths(k)} ; on en crée tant que cette
     * date est strictement avant {@code fin}. Exemples : du 01/01 au 31/12, 12 ; du 15/01 au 15/04, 3 ;
     * du 15/01 au 20/04, 4 (le quatrième mois est commencé) ; 10 jours, 1 ; deux ans, 24.
     *
     * @param debut date de début du contrat, obligatoire
     * @param fin   date de fin du contrat, strictement après {@code debut}
     * @return le nombre de mensualités, au moins 1
     * @throws IllegalArgumentException si une date manque ou si la fin n'est pas après le début
     */
    public static int nombreMensualites(LocalDate debut, LocalDate fin) {
        if (debut == null || fin == null || !fin.isAfter(debut)) {
            throw new IllegalArgumentException("La date de fin doit être postérieure à la date de début.");
        }
        int nbMois = 0;
        while (debut.plusMonths(nbMois).isBefore(fin)) {
            nbMois++;
        }
        return nbMois;
    }

    /**
     * Calcule ce que le client doit sur toute la période : {@code primeAnnuelle x nbMois / 12},
     * arrondi au centime (HALF_UP). Un contrat d'un an paie exactement sa prime, un contrat de deux
     * ans le double, un contrat de trois mois le quart.
     *
     * @param primeAnnuelle prime annuelle du contrat, strictement positive
     * @param nbMois        nombre de mois couverts, au moins 1
     * @return le montant dû sur la période
     * @throws IllegalArgumentException si la prime ou le nombre de mois est invalide
     */
    public static BigDecimal montantDu(BigDecimal primeAnnuelle, int nbMois) {
        if (primeAnnuelle == null || primeAnnuelle.signum() <= 0) {
            throw new IllegalArgumentException("La prime doit être strictement positive.");
        }
        if (nbMois < 1) {
            throw new IllegalArgumentException("Le nombre de mensualités doit être au moins 1.");
        }
        return primeAnnuelle.multiply(BigDecimal.valueOf(nbMois))
                .divide(BigDecimal.valueOf(MOIS_PAR_AN), 2, RoundingMode.HALF_UP);
    }

    /**
     * Découpe un montant en mensualités : les premières valent {@code montant / nbMois} arrondi
     * au centime inférieur, la dernière reçoit le reste pour que la somme fasse exactement le
     * montant. Arrondir vers le bas garantit que la dernière n'est jamais plus petite que les
     * autres, donc jamais nulle. Exemple : 541,00 sur 12 mois donne 11 fois 45,08 puis 45,12.
     *
     * @param montant montant à répartir, au moins 1 centime par mensualité
     * @param nbMois  nombre de mensualités, au moins 1
     * @return les montants dans l'ordre des échéances
     * @throws IllegalArgumentException si le montant ou le nombre de mois est invalide
     */
    public static List<BigDecimal> calculerMensualites(BigDecimal montant, int nbMois) {
        if (montant == null || montant.signum() <= 0) {
            throw new IllegalArgumentException("La prime doit être strictement positive.");
        }
        if (nbMois < 1) {
            throw new IllegalArgumentException("Le nombre de mensualités doit être au moins 1.");
        }
        BigDecimal minimum = new BigDecimal("0.01").multiply(BigDecimal.valueOf(nbMois));
        if (montant.compareTo(minimum) < 0) {
            throw new IllegalArgumentException("Le montant dû (" + montant.toPlainString()
                    + ") est trop faible pour être réparti sur " + nbMois
                    + (nbMois > 1 ? " mensualités" : " mensualité")
                    + " : il faut au moins 1 centime par mois.");
        }
        BigDecimal mensualite = montant.divide(BigDecimal.valueOf(nbMois), 2, RoundingMode.DOWN);
        List<BigDecimal> montants = new ArrayList<>();
        for (int i = 1; i < nbMois; i++) {
            montants.add(mensualite);
        }
        BigDecimal dejaReparti = mensualite.multiply(BigDecimal.valueOf(nbMois - 1));
        montants.add(montant.subtract(dejaReparti).setScale(2, RoundingMode.HALF_UP));
        return montants;
    }

    /**
     * Enregistre le règlement : passage à PAYE avec la date et le mode.
     * Le contrôle « date non future » est fait par la servlet, qui connaît la date du jour.
     *
     * @param mode         mode de règlement, obligatoire
     * @param datePaiement date du règlement, obligatoire
     * @throws IllegalArgumentException si le mode ou la date manque
     * @throws IllegalStateException    si le paiement est déjà PAYE ou ANNULE
     */
    public void payer(ModePaiement mode, LocalDate datePaiement) {
        if (mode == null || datePaiement == null) {
            throw new IllegalArgumentException("Le mode et la date de paiement sont obligatoires.");
        }
        if (!statut.peutPasserA(StatutPaiement.PAYE)) {
            throw new IllegalStateException("Ce paiement a déjà été enregistré ou annulé.");
        }
        this.statut = StatutPaiement.PAYE;
        this.mode = mode;
        this.datePaiement = datePaiement;
    }

    /**
     * Annule l'échéance (contrat résilié, erreur de saisie).
     *
     * @throws IllegalStateException si le paiement est déjà PAYE ou ANNULE
     */
    public void annuler() {
        if (!statut.peutPasserA(StatutPaiement.ANNULE)) {
            throw new IllegalStateException("Ce paiement a déjà été enregistré ou annulé.");
        }
        this.statut = StatutPaiement.ANNULE;
    }

    /**
     * Passe EN_RETARD si l'échéance est dépassée et le paiement encore EN_ATTENTE.
     *
     * @param aujourdHui date de référence (la date du jour en production)
     * @return {@code true} si le statut a changé
     */
    public boolean marquerEnRetardSi(LocalDate aujourdHui) {
        if (statut.peutPasserA(StatutPaiement.EN_RETARD) && dateEcheance.isBefore(aujourdHui)) {
            statut = StatutPaiement.EN_RETARD;
            return true;
        }
        return false;
    }

    // ----- Accesseurs (pas de setter pour le statut, le mode et la date de paiement) -----

    public Long getId() { return id; }

    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal montant) { this.montant = montant; }

    public LocalDate getDateEcheance() { return dateEcheance; }
    public void setDateEcheance(LocalDate dateEcheance) { this.dateEcheance = dateEcheance; }

    public LocalDate getDatePaiement() { return datePaiement; }

    public ModePaiement getMode() { return mode; }

    public StatutPaiement getStatut() { return statut; }

    public Contrat getContrat() { return contrat; }
    public void setContrat(Contrat contrat) { this.contrat = contrat; }
}
