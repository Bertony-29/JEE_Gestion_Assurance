package j2e_assurance.model.assistant;

import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.sinistre.StatutSinistre;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Photographie en lecture seule des données d'un client : ses contrats et leurs garanties,
 * ses derniers sinistres, ses prochaines échéances, ses paiements en retard, et le catalogue
 * des garanties. Elle sert à l'accueil de l'espace client et à l'assistant.
 * Les objets sont détachés de la base (aucun chargement paresseux possible).
 */
public final class ContexteClient {

    private final Long clientId;
    private final String prenom;
    private final String nom;
    private final List<ContratInfo> contrats;
    private final List<SinistreInfo> sinistres;
    private final List<EcheanceInfo> prochainesEcheances;
    private final List<EcheanceInfo> retards;
    private final List<GarantieInfo> catalogue;

    /**
     * Crée le contexte d'un client.
     *
     * @param clientId            identifiant du client
     * @param prenom              prénom du client
     * @param nom                 nom du client
     * @param contrats            contrats du client, du plus récent au plus ancien
     * @param sinistres           derniers sinistres, du plus récent au plus ancien
     * @param prochainesEcheances échéances à venir, de la plus proche à la plus lointaine
     * @param retards             paiements en retard, du plus ancien au plus récent
     * @param catalogue           toutes les garanties proposées, triées par nom
     */
    public ContexteClient(Long clientId, String prenom, String nom, List<ContratInfo> contrats,
                          List<SinistreInfo> sinistres, List<EcheanceInfo> prochainesEcheances,
                          List<EcheanceInfo> retards, List<GarantieInfo> catalogue) {
        this.clientId = clientId;
        this.prenom = prenom;
        this.nom = nom;
        this.contrats = List.copyOf(contrats);
        this.sinistres = List.copyOf(sinistres);
        this.prochainesEcheances = List.copyOf(prochainesEcheances);
        this.retards = List.copyOf(retards);
        this.catalogue = List.copyOf(catalogue);
    }

    /** @return identifiant du client */
    public Long getClientId() { return clientId; }

    /** @return prénom du client */
    public String getPrenom() { return prenom; }

    /** @return nom du client */
    public String getNom() { return nom; }

    /** @return tous les contrats du client */
    public List<ContratInfo> getContrats() { return contrats; }

    /** @return nombre total de contrats */
    public int getNombreContrats() { return contrats.size(); }

    /** @return les contrats au statut ACTIF */
    public List<ContratInfo> getContratsActifs() {
        return contrats.stream().filter(ContratInfo::isActif).toList();
    }

    /** @return derniers sinistres, du plus récent au plus ancien */
    public List<SinistreInfo> getSinistres() { return sinistres; }

    /** @return le sinistre déclaré le plus récemment, ou null */
    public SinistreInfo getDernierSinistre() { return sinistres.isEmpty() ? null : sinistres.get(0); }

    /** @return nombre de sinistres encore en traitement (déclaré, en analyse, accepté) */
    public long getNombreSinistresEnCours() {
        return sinistres.stream().filter(SinistreInfo::isEnCours).count();
    }

    /** @return échéances à venir */
    public List<EcheanceInfo> getProchainesEcheances() { return prochainesEcheances; }

    /** @return paiements en retard */
    public List<EcheanceInfo> getRetards() { return retards; }

    /** @return catalogue des garanties */
    public List<GarantieInfo> getCatalogue() { return catalogue; }

    /** Garantie : nom et description. */
    public static final class GarantieInfo {
        private final String nom;
        private final String description;

        /**
         * @param nom         nom de la garantie
         * @param description description (peut être vide)
         */
        public GarantieInfo(String nom, String description) {
            this.nom = nom;
            this.description = description == null ? "" : description;
        }

        /** @return nom de la garantie */
        public String getNom() { return nom; }

        /** @return description, chaîne vide si absente */
        public String getDescription() { return description; }
    }

    /** Contrat résumé avec son type et ses garanties. */
    public static final class ContratInfo {
        private final String numero;
        private final String typeAssurance;
        private final StatutContrat statut;
        private final LocalDate dateDebut;
        private final LocalDate dateFin;
        private final BigDecimal prime;
        private final List<GarantieInfo> garanties;

        /**
         * @param numero        numéro du contrat
         * @param typeAssurance nom du type d'assurance
         * @param statut        statut du contrat
         * @param dateDebut     date de début
         * @param dateFin       date de fin (échéance du contrat)
         * @param prime         prime annuelle
         * @param garanties     garanties souscrites, triées par nom
         */
        public ContratInfo(String numero, String typeAssurance, StatutContrat statut, LocalDate dateDebut,
                           LocalDate dateFin, BigDecimal prime, List<GarantieInfo> garanties) {
            this.numero = numero;
            this.typeAssurance = typeAssurance;
            this.statut = statut;
            this.dateDebut = dateDebut;
            this.dateFin = dateFin;
            this.prime = prime;
            this.garanties = List.copyOf(garanties);
        }

        /** @return numéro du contrat */
        public String getNumero() { return numero; }

        /** @return nom du type d'assurance */
        public String getTypeAssurance() { return typeAssurance; }

        /** @return statut du contrat */
        public StatutContrat getStatut() { return statut; }

        /** @return libellé du statut */
        public String getStatutLibelle() { return statut.getLibelle(); }

        /** @return date de début */
        public LocalDate getDateDebut() { return dateDebut; }

        /** @return date de fin */
        public LocalDate getDateFin() { return dateFin; }

        /** @return prime annuelle */
        public BigDecimal getPrime() { return prime; }

        /** @return garanties souscrites */
        public List<GarantieInfo> getGaranties() { return garanties; }

        /** @return vrai si le contrat est actif */
        public boolean isActif() { return statut == StatutContrat.ACTIF; }
    }

    /** Sinistre résumé. */
    public static final class SinistreInfo {
        private final String numero;
        private final String numeroContrat;
        private final String typeSinistre;
        private final StatutSinistre statut;
        private final LocalDate dateSinistre;
        private final LocalDateTime dateDeclaration;
        private final BigDecimal montantEstime;
        private final BigDecimal montantIndemnisation;

        /**
         * @param numero               numéro du sinistre
         * @param numeroContrat        numéro du contrat concerné
         * @param typeSinistre         type de sinistre
         * @param statut               statut du sinistre
         * @param dateSinistre         date de survenue
         * @param dateDeclaration      date de déclaration
         * @param montantEstime        montant estimé
         * @param montantIndemnisation montant indemnisé (null si pas encore indemnisé)
         */
        public SinistreInfo(String numero, String numeroContrat, String typeSinistre, StatutSinistre statut,
                            LocalDate dateSinistre, LocalDateTime dateDeclaration, BigDecimal montantEstime,
                            BigDecimal montantIndemnisation) {
            this.numero = numero;
            this.numeroContrat = numeroContrat;
            this.typeSinistre = typeSinistre;
            this.statut = statut;
            this.dateSinistre = dateSinistre;
            this.dateDeclaration = dateDeclaration;
            this.montantEstime = montantEstime;
            this.montantIndemnisation = montantIndemnisation;
        }

        /** @return numéro du sinistre */
        public String getNumero() { return numero; }

        /** @return numéro du contrat concerné */
        public String getNumeroContrat() { return numeroContrat; }

        /** @return type de sinistre */
        public String getTypeSinistre() { return typeSinistre; }

        /** @return statut du sinistre */
        public StatutSinistre getStatut() { return statut; }

        /** @return libellé lisible du statut */
        public String getStatutLibelle() { return libelle(statut); }

        /** @return date de survenue */
        public LocalDate getDateSinistre() { return dateSinistre; }

        /** @return date de déclaration */
        public LocalDateTime getDateDeclaration() { return dateDeclaration; }

        /** @return montant estimé */
        public BigDecimal getMontantEstime() { return montantEstime; }

        /** @return montant indemnisé, ou null */
        public BigDecimal getMontantIndemnisation() { return montantIndemnisation; }

        /** @return vrai si le sinistre est encore en traitement */
        public boolean isEnCours() {
            return statut == StatutSinistre.DECLARE || statut == StatutSinistre.EN_ANALYSE
                    || statut == StatutSinistre.ACCEPTE;
        }

        /**
         * Libellé lisible d'un statut de sinistre.
         *
         * @param statut statut
         * @return libellé en français
         */
        public static String libelle(StatutSinistre statut) {
            return switch (statut) {
                case DECLARE -> "Déclaré";
                case EN_ANALYSE -> "En analyse";
                case ACCEPTE -> "Accepté";
                case REFUSE -> "Refusé";
                case INDEMNISE -> "Indemnisé";
            };
        }
    }

    /** Échéance de paiement résumée. */
    public static final class EcheanceInfo {
        private final String numeroContrat;
        private final LocalDate dateEcheance;
        private final BigDecimal montant;

        /**
         * @param numeroContrat numéro du contrat
         * @param dateEcheance  date d'échéance
         * @param montant       montant dû
         */
        public EcheanceInfo(String numeroContrat, LocalDate dateEcheance, BigDecimal montant) {
            this.numeroContrat = numeroContrat;
            this.dateEcheance = dateEcheance;
            this.montant = montant;
        }

        /** @return numéro du contrat */
        public String getNumeroContrat() { return numeroContrat; }

        /** @return date d'échéance */
        public LocalDate getDateEcheance() { return dateEcheance; }

        /** @return montant dû */
        public BigDecimal getMontant() { return montant; }
    }
}
