package j2e_assurance.model.sinistre;

import j2e_assurance.model.contrat.Contrat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Représente un sinistre déclaré par un client sur l'un de ses contrats.
 *
 * Cette entité est associée à la table "sinistres". Son statut suit
 * un cycle de vie contrôlé (voir {@link StatutSinistre}).
 */
@Entity
@Table(name="sinistres")
public class Sinistre {

    /** Libellés affichés des types de sinistre ; la base garde le code (par exemple DEGATS_DES_EAUX). */
    private static final Map<String, String> LIBELLES_TYPES = Map.of(
            "ACCIDENT", "Accident",
            "VOL", "Vol",
            "INCENDIE", "Incendie",
            "DEGATS_DES_EAUX", "Dégâts des eaux",
            "BRIS_DE_GLACE", "Bris de glace",
            "AUTRE", "Autre");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name="numero", nullable=false, unique=true)
    private String numero;
    @Column(name="date_sinistre", nullable=false)
    private LocalDate dateSinistre;
    @Column(name="date_declaration", nullable=false)
    private LocalDateTime dateDeclaration = LocalDateTime.now();
    @Column(name="description", nullable=false, length=2000)
    private String description;
    @Column(name="type_sinistre", nullable=false)
    private String typeSinistre;
    @Column(name="montant_estime", nullable=false, precision=12, scale=2)
    private BigDecimal montantEstime;
    @Column(name="montant_indemnisation", precision=12, scale=2)
    private BigDecimal montantIndemnisation;

    @Enumerated(EnumType.STRING)
    @Column(name="statut", nullable=false)
    private StatutSinistre statut = StatutSinistre.DECLARE;

    @ManyToOne
    @JoinColumn(name="contrat_id", nullable=false)
    private Contrat contrat;

    public Sinistre(){}

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public LocalDate getDateSinistre() { return dateSinistre; }
    public LocalDateTime getDateDeclaration() { return dateDeclaration; }
    public String getDescription() { return description; }
    public String getTypeSinistre() { return typeSinistre; }

    /**
     * @return le libellé français du type, par exemple « Dégâts des eaux »
     */
    public String getTypeSinistreLibelle() { return libelleType(typeSinistre); }

    /**
     * Libellé français d'un code de type de sinistre.
     *
     * @param code code enregistré en base (voir {@code FormulaireSinistre.TYPES})
     * @return le libellé, ou le code lui-même s'il est inconnu (null si le code est null)
     */
    public static String libelleType(String code) {
        return code == null ? null : LIBELLES_TYPES.getOrDefault(code, code);
    }
    public BigDecimal getMontantEstime() { return montantEstime; }
    public BigDecimal getMontantIndemnisation() { return montantIndemnisation; }
    public StatutSinistre getStatut() { return statut; }
    public Contrat getContrat() { return contrat; }

    public void setNumero(String numero) { this.numero = numero; }
    public void setDateSinistre(LocalDate dateSinistre) { this.dateSinistre = dateSinistre; }
    public void setDescription(String description) { this.description = description; }
    public void setTypeSinistre(String typeSinistre) { this.typeSinistre = typeSinistre; }
    public void setMontantEstime(BigDecimal montantEstime) { this.montantEstime = montantEstime; }
    public void setContrat(Contrat contrat) { this.contrat = contrat; }

    /**
     * Fait passer le sinistre à un nouveau statut si la transition est autorisée.
     *
     * @param nouveau le statut visé
     * @throws IllegalStateException si la transition n'est pas autorisée
     */
    public void changerStatut(StatutSinistre nouveau) {
        if (!statut.peutPasserA(nouveau)) {
            throw new IllegalStateException(
                    "Transition interdite : " + statut + " -> " + nouveau);
        }
        this.statut = nouveau;
    }

    /**
     * Enregistre le montant d'indemnisation et fait passer le sinistre à {@code INDEMNISE}.
     *
     * @param montant montant strictement positif
     * @throws IllegalArgumentException si le montant est absent ou non strictement positif
     * @throws IllegalStateException si le sinistre n'est pas {@code ACCEPTE}
     */
    public void indemniser(BigDecimal montant) {
        if (montant == null || montant.signum() <= 0) {
            throw new IllegalArgumentException("Le montant d'indemnisation doit être strictement positif.");
        }
        changerStatut(StatutSinistre.INDEMNISE);
        this.montantIndemnisation = montant;
    }
}