package j2e_assurance.model.contrat;

import jakarta.persistence.*;
import j2e_assurance.model.utilisateur.Utilisateur;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

/**
 * Contrat d'assurance souscrit par un client.
 *
 * Le type d'assurance est représenté par son identifiant tant que le module
 * P2 n'est pas intégré. Il sera remplacé par une association JPA vers
 * TypeAssurance sans modifier la colonne type_assurance_id du MCD.
 */
@Entity
@Table(name = "contrats")
public class Contrat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero", nullable = false, unique = true, length = 50)
    private String numero;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "prime", nullable = false, precision = 12, scale = 2)
    private BigDecimal prime;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private StatutContrat statut = StatutContrat.EN_ATTENTE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Utilisateur client;

    @Column(name = "type_assurance_id", nullable = false)
    private Long typeAssuranceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contrat_precedent_id", unique = true)
    private Contrat contratPrecedent;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public Contrat() {
        // Constructeur requis par JPA.
    }

    public Contrat(String numero, LocalDate dateDebut, LocalDate dateFin,
                   BigDecimal prime, Utilisateur client, Long typeAssuranceId) {
        this.numero = normaliserNumero(numero);
        this.dateDebut = Objects.requireNonNull(dateDebut, "La date de début est obligatoire.");
        this.dateFin = Objects.requireNonNull(dateFin, "La date de fin est obligatoire.");
        this.prime = validerPrime(prime);
        this.client = Objects.requireNonNull(client, "Le client est obligatoire.");
        this.typeAssuranceId = validerIdentifiantType(typeAssuranceId);
        validerPeriode(this.dateDebut, this.dateFin);
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public BigDecimal getPrime() { return prime; }
    public StatutContrat getStatut() { return statut; }
    public Utilisateur getClient() { return client; }
    public Long getTypeAssuranceId() { return typeAssuranceId; }
    public Contrat getContratPrecedent() { return contratPrecedent; }
    public long getVersion() { return version; }

    public void modifierPeriode(LocalDate nouvelleDateDebut, LocalDate nouvelleDateFin) {
        verifierModifiable();
        Objects.requireNonNull(nouvelleDateDebut, "La date de début est obligatoire.");
        Objects.requireNonNull(nouvelleDateFin, "La date de fin est obligatoire.");
        validerPeriode(nouvelleDateDebut, nouvelleDateFin);
        this.dateDebut = nouvelleDateDebut;
        this.dateFin = nouvelleDateFin;
    }

    public void modifierPrime(BigDecimal nouvellePrime) {
        verifierModifiable();
        this.prime = validerPrime(nouvellePrime);
    }

    public void activer() { changerStatut(StatutContrat.ACTIF); }
    public void suspendre() { changerStatut(StatutContrat.SUSPENDU); }
    public void resilier() { changerStatut(StatutContrat.RESILIE); }
    public void expirer() { changerStatut(StatutContrat.EXPIRE); }

    /** Prépare un renouvellement sans écraser l'ancien contrat. */
    public Contrat renouveler(String nouveauNumero, LocalDate nouvelleDateDebut,
                              LocalDate nouvelleDateFin, BigDecimal nouvellePrime) {
        if (statut != StatutContrat.ACTIF && statut != StatutContrat.EXPIRE) {
            throw new IllegalStateException(
                    "Seul un contrat actif ou expiré peut être renouvelé.");
        }
        Objects.requireNonNull(nouvelleDateDebut, "La date de début est obligatoire.");
        if (!nouvelleDateDebut.isAfter(dateFin)) {
            throw new IllegalArgumentException(
                    "Le contrat renouvelé doit commencer après la fin du contrat précédent.");
        }

        Contrat renouvellement = new Contrat(nouveauNumero, nouvelleDateDebut,
                nouvelleDateFin, nouvellePrime, client, typeAssuranceId);
        renouvellement.contratPrecedent = this;
        return renouvellement;
    }

    private void changerStatut(StatutContrat nouveauStatut) {
        if (!statut.peutPasserA(nouveauStatut)) {
            throw new IllegalStateException(
                    "Transition de statut interdite : " + statut + " -> " + nouveauStatut);
        }
        statut = nouveauStatut;
    }

    private void verifierModifiable() {
        if (statut != StatutContrat.EN_ATTENTE) {
            throw new IllegalStateException(
                    "Les informations contractuelles ne sont modifiables qu'en attente.");
        }
    }

    private static String normaliserNumero(String numero) {
        if (numero == null || numero.isBlank()) {
            throw new IllegalArgumentException("Le numéro de contrat est obligatoire.");
        }
        String numeroNormalise = numero.trim().toUpperCase(Locale.ROOT);
        if (numeroNormalise.length() > 50) {
            throw new IllegalArgumentException(
                    "Le numéro de contrat ne peut pas dépasser 50 caractères.");
        }
        return numeroNormalise;
    }

    private static Long validerIdentifiantType(Long typeAssuranceId) {
        Objects.requireNonNull(typeAssuranceId, "Le type d'assurance est obligatoire.");
        if (typeAssuranceId <= 0) {
            throw new IllegalArgumentException(
                    "L'identifiant du type d'assurance doit être positif.");
        }
        return typeAssuranceId;
    }

    private static BigDecimal validerPrime(BigDecimal prime) {
        Objects.requireNonNull(prime, "La prime est obligatoire.");
        if (prime.signum() <= 0) {
            throw new IllegalArgumentException("La prime doit être strictement positive.");
        }
        return prime;
    }

    private static void validerPeriode(LocalDate debut, LocalDate fin) {
        if (!fin.isAfter(debut)) {
            throw new IllegalArgumentException(
                    "La date de fin doit être postérieure à la date de début.");
        }
    }
}
