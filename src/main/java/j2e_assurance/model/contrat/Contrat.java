package j2e_assurance.model.contrat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.model.utilisateur.Utilisateur;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Contrat d'assurance souscrit par un client pour un type d'assurance, avec les garanties
 * choisies parmi celles du type. Les règles métier (période, prime, statut, garanties) sont
 * vérifiées ici ; la persistance et les liens avec les paiements sont gérés par le service.
 */
@Entity
@Table(name = "contrats")
public class Contrat {

    /** Format des dates citées dans les messages d'erreur (20/11/2026). */
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "type_assurance_id", nullable = false)
    private TypeAssurance typeAssurance;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "contrat_garanties",
            joinColumns = @JoinColumn(name = "contrat_id"),
            inverseJoinColumns = @JoinColumn(name = "garantie_id")
    )
    private Set<Garantie> garanties = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contrat_precedent_id", unique = true)
    private Contrat contratPrecedent;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Constructeur requis par JPA. */
    public Contrat() {
    }

    /**
     * Crée un contrat EN_ATTENTE.
     *
     * @param numero        numéro unique (normalisé en majuscules)
     * @param dateDebut     date de début
     * @param dateFin       date de fin, strictement après le début
     * @param prime         prime annuelle, strictement positive
     * @param client        client souscripteur
     * @param typeAssurance type d'assurance du contrat
     * @throws IllegalArgumentException si une règle n'est pas respectée
     */
    public Contrat(String numero, LocalDate dateDebut, LocalDate dateFin,
                   BigDecimal prime, Utilisateur client, TypeAssurance typeAssurance) {
        this.numero = normaliserNumero(numero);
        this.dateDebut = Objects.requireNonNull(dateDebut, "La date de début est obligatoire.");
        this.dateFin = Objects.requireNonNull(dateFin, "La date de fin est obligatoire.");
        this.prime = validerPrime(prime);
        this.client = Objects.requireNonNull(client, "Le client est obligatoire.");
        this.typeAssurance = Objects.requireNonNull(typeAssurance, "Le type d'assurance est obligatoire.");
        validerPeriode(this.dateDebut, this.dateFin);
    }

    /**
     * Crée un contrat EN_ATTENTE quand seul l'identifiant du type est connu (code de test des
     * paiements) : le type est une référence portant cet identifiant, la clé étrangère suffit à JPA.
     *
     * @param typeAssuranceId identifiant d'un type existant
     * @see #Contrat(String, LocalDate, LocalDate, BigDecimal, Utilisateur, TypeAssurance)
     */
    public Contrat(String numero, LocalDate dateDebut, LocalDate dateFin,
                   BigDecimal prime, Utilisateur client, Long typeAssuranceId) {
        this(numero, dateDebut, dateFin, prime, client, referenceType(typeAssuranceId));
    }

    private static TypeAssurance referenceType(Long typeAssuranceId) {
        if (typeAssuranceId == null || typeAssuranceId <= 0) {
            throw new IllegalArgumentException("Le type d'assurance est obligatoire.");
        }
        TypeAssurance reference = new TypeAssurance();
        reference.setId(typeAssuranceId);
        return reference;
    }

    /** @return l'identifiant en base */
    public Long getId() { return id; }

    /** @return le numéro unique du contrat */
    public String getNumero() { return numero; }

    /** @return la date de début */
    public LocalDate getDateDebut() { return dateDebut; }

    /** @return la date de fin */
    public LocalDate getDateFin() { return dateFin; }

    /** @return la prime annuelle */
    public BigDecimal getPrime() { return prime; }

    /** @return le statut courant */
    public StatutContrat getStatut() { return statut; }

    /** @return le client souscripteur */
    public Utilisateur getClient() { return client; }

    /** @return le type d'assurance */
    public TypeAssurance getTypeAssurance() { return typeAssurance; }

    /**
     * Identifiant du type d'assurance (utilisé par les écrans de paiement).
     *
     * @return l'identifiant du type, ou null si aucun type n'est posé
     */
    public Long getTypeAssuranceId() {
        return typeAssurance == null ? null : typeAssurance.getId();
    }

    /** @return les garanties du contrat (ensemble modifiable géré par JPA) */
    public Set<Garantie> getGaranties() { return garanties; }

    /** @return les garanties triées par nom, pour l'affichage */
    public List<Garantie> getGarantiesTriees() {
        return garanties.stream()
                .sorted(Comparator.comparing(Garantie::getNom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** @return le contrat renouvelé par celui-ci, ou null */
    public Contrat getContratPrecedent() { return contratPrecedent; }

    /** @return la version (verrou optimiste) */
    public long getVersion() { return version; }

    /** @return vrai si les informations contractuelles sont encore modifiables */
    public boolean isModifiable() { return statut == StatutContrat.EN_ATTENTE; }

    /** @return vrai si le contrat n'est ni résilié ni expiré */
    public boolean isEnCours() { return !statut.estTerminal(); }

    /**
     * Modifie la période et la prime d'un contrat encore EN_ATTENTE.
     *
     * @param nouvelleDateDebut nouvelle date de début
     * @param nouvelleDateFin   nouvelle date de fin
     * @param nouvellePrime     nouvelle prime
     * @throws IllegalStateException    si le contrat n'est plus en attente
     * @throws IllegalArgumentException si la période ou la prime est invalide
     */
    public void modifier(LocalDate nouvelleDateDebut, LocalDate nouvelleDateFin, BigDecimal nouvellePrime) {
        verifierModifiable();
        Objects.requireNonNull(nouvelleDateDebut, "La date de début est obligatoire.");
        Objects.requireNonNull(nouvelleDateFin, "La date de fin est obligatoire.");
        validerPeriode(nouvelleDateDebut, nouvelleDateFin);
        this.prime = validerPrime(nouvellePrime);
        this.dateDebut = nouvelleDateDebut;
        this.dateFin = nouvelleDateFin;
    }

    /**
     * Associe une garantie proposée par le type du contrat.
     *
     * @param garantie garantie à ajouter
     * @throws IllegalStateException    si le contrat est terminé ou a déjà cette garantie
     * @throws IllegalArgumentException si le type du contrat ne propose pas cette garantie
     */
    public void ajouterGarantie(Garantie garantie) {
        Objects.requireNonNull(garantie, "La garantie est obligatoire.");
        verifierEnCours();
        if (!typeAssurance.proposeGarantie(garantie)) {
            throw new IllegalArgumentException("La garantie « " + garantie.getNom()
                    + " » n'est pas proposée par le type " + typeAssurance.getNom() + ".");
        }
        if (!garanties.add(garantie)) {
            throw new IllegalStateException("Le contrat a déjà la garantie « " + garantie.getNom() + " ».");
        }
    }

    /**
     * Retire une garantie du contrat. Un contrat garde toujours au moins une garantie :
     * la dernière ne peut pas être retirée.
     *
     * @param garantie garantie à retirer
     * @throws IllegalStateException si le contrat est terminé, n'a pas cette garantie
     *                               ou si c'est sa dernière garantie
     */
    public void retirerGarantie(Garantie garantie) {
        Objects.requireNonNull(garantie, "La garantie est obligatoire.");
        verifierEnCours();
        if (!garanties.contains(garantie)) {
            throw new IllegalStateException("Le contrat n'a pas la garantie « " + garantie.getNom() + " ».");
        }
        if (garanties.size() == 1) {
            throw new IllegalStateException("« " + garantie.getNom() + " » est la dernière garantie du contrat :"
                    + " un contrat garde au moins une garantie. Ajoutez-en une autre avant de la retirer.");
        }
        garanties.remove(garantie);
    }

    /** Passe le contrat de EN_ATTENTE à ACTIF. */
    public void activer() { changerStatut(StatutContrat.ACTIF); }

    /** Passe le contrat de ACTIF à SUSPENDU. */
    public void suspendre() { changerStatut(StatutContrat.SUSPENDU); }

    /**
     * Reprend un contrat SUSPENDU (retour à ACTIF).
     *
     * @throws IllegalStateException si le contrat n'est pas suspendu
     */
    public void reprendre() {
        if (statut != StatutContrat.SUSPENDU) {
            throw new IllegalStateException("Seul un contrat suspendu peut être repris.");
        }
        changerStatut(StatutContrat.ACTIF);
    }

    /**
     * Résilie un contrat EN_ATTENTE, ACTIF ou SUSPENDU. Un renouvellement résilié avant son
     * activation est détaché du contrat qu'il renouvelait : il ne compte plus comme renouvellement
     * et l'ancien contrat peut de nouveau être renouvelé (contrat_precedent_id est unique).
     */
    public void resilier() {
        boolean abandonneAvantActivation = statut == StatutContrat.EN_ATTENTE;
        changerStatut(StatutContrat.RESILIE);
        if (abandonneAvantActivation) {
            contratPrecedent = null;
        }
    }

    /**
     * Fait expirer un contrat ACTIF dont la date de fin est passée.
     *
     * @param aujourdhui date du jour
     * @throws IllegalStateException si la date de fin n'est pas passée ou si la transition est interdite
     */
    public void expirer(LocalDate aujourdhui) {
        if (!dateFin.isBefore(aujourdhui)) {
            throw new IllegalStateException("Le contrat ne peut expirer qu'après sa date de fin ("
                    + dateFin.format(FORMAT_DATE) + ").");
        }
        changerStatut(StatutContrat.EXPIRE);
    }

    /**
     * Prépare le renouvellement : nouveau contrat EN_ATTENTE, même client, même type et mêmes
     * garanties, lié à celui-ci. L'unicité du renouvellement est vérifiée par le service.
     * Seules les garanties encore proposées par le type sont recopiées ; s'il n'en reste aucune,
     * le renouvellement est refusé, car un contrat a toujours au moins une garantie.
     *
     * @param nouveauNumero     numéro du nouveau contrat
     * @param nouvelleDateDebut début, après la fin de ce contrat
     * @param nouvelleDateFin   fin du nouveau contrat
     * @param nouvellePrime     prime du nouveau contrat
     * @return le nouveau contrat, non encore persisté
     * @throws IllegalStateException    si ce contrat n'est ni ACTIF ni EXPIRE, ou si aucune de
     *                                  ses garanties n'est encore proposée par le type
     * @throws IllegalArgumentException si les dates ou la prime sont invalides
     */
    public Contrat renouveler(String nouveauNumero, LocalDate nouvelleDateDebut,
                              LocalDate nouvelleDateFin, BigDecimal nouvellePrime) {
        if (statut != StatutContrat.ACTIF && statut != StatutContrat.EXPIRE) {
            throw new IllegalStateException("Seul un contrat actif ou expiré peut être renouvelé.");
        }
        Objects.requireNonNull(nouvelleDateDebut, "La date de début est obligatoire.");
        if (!nouvelleDateDebut.isAfter(dateFin)) {
            throw new IllegalArgumentException(
                    "Le contrat renouvelé doit commencer après la fin du contrat précédent ("
                            + dateFin.format(FORMAT_DATE) + ").");
        }
        Contrat renouvellement = new Contrat(nouveauNumero, nouvelleDateDebut,
                nouvelleDateFin, nouvellePrime, client, typeAssurance);
        garanties.stream().filter(typeAssurance::proposeGarantie).forEach(renouvellement.garanties::add);
        if (renouvellement.garanties.isEmpty()) {
            throw new IllegalStateException("Aucune garantie de l'ancien contrat n'est encore proposée par le type "
                    + typeAssurance.getNom() + " : créez un nouveau contrat.");
        }
        renouvellement.contratPrecedent = this;
        return renouvellement;
    }

    private void changerStatut(StatutContrat nouveauStatut) {
        if (!statut.peutPasserA(nouveauStatut)) {
            throw new IllegalStateException("Passage interdit de " + statut.getLibelle()
                    + " à " + nouveauStatut.getLibelle() + ".");
        }
        statut = nouveauStatut;
    }

    private void verifierModifiable() {
        if (!isModifiable()) {
            throw new IllegalStateException("Seul un contrat en attente peut être modifié.");
        }
    }

    private void verifierEnCours() {
        if (!isEnCours()) {
            throw new IllegalStateException("Les garanties d'un contrat " + statut.getLibelle().toLowerCase(Locale.ROOT)
                    + " ne peuvent plus changer.");
        }
    }

    private static String normaliserNumero(String numero) {
        if (numero == null || numero.isBlank()) {
            throw new IllegalArgumentException("Le numéro de contrat est obligatoire.");
        }
        String numeroNormalise = numero.trim().toUpperCase(Locale.ROOT);
        if (numeroNormalise.length() > 50) {
            throw new IllegalArgumentException("Le numéro de contrat ne peut pas dépasser 50 caractères.");
        }
        return numeroNormalise;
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
            throw new IllegalArgumentException("La date de fin doit être postérieure à la date de début.");
        }
    }
}
