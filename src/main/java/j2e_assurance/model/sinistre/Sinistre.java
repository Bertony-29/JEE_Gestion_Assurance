package j2e_assurance.model.sinistre;

import j2e_assurance.model.contrat.Contrat;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Représente un sinistre déclaré par un client sur l'un de ses contrats.
 *
 * Cette entité est associée à la table "sinistres". Son statut suit
 * un cycle de vie contrôlé (voir {@link StatutSinistre}).
 */
@Entity
@Table(name="sinistres")
public class Sinistre {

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