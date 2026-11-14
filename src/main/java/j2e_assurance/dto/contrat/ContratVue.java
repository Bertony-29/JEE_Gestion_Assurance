package j2e_assurance.dto.contrat;

import j2e_assurance.model.contrat.StatutContrat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Projection en lecture utilisée par les JSP de la P3 autonome. */
public class ContratVue {
    private final Long id;
    private final String numero;
    private final String clientNom;
    private final String typeAssurance;
    private final LocalDate dateDebut;
    private final LocalDate dateFin;
    private final BigDecimal prime;
    private final StatutContrat statut;
    private final List<String> garanties;
    private final String numeroContratPrecedent;

    public ContratVue(Long id, String numero, String clientNom, String typeAssurance,
                      LocalDate dateDebut, LocalDate dateFin, BigDecimal prime,
                      StatutContrat statut, List<String> garanties,
                      String numeroContratPrecedent) {
        this.id = id;
        this.numero = numero;
        this.clientNom = clientNom;
        this.typeAssurance = typeAssurance;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.prime = prime;
        this.statut = statut;
        this.garanties = List.copyOf(garanties);
        this.numeroContratPrecedent = numeroContratPrecedent;
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public String getClientNom() { return clientNom; }
    public String getTypeAssurance() { return typeAssurance; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public BigDecimal getPrime() { return prime; }
    public StatutContrat getStatut() { return statut; }
    public List<String> getGaranties() { return garanties; }
    public String getNumeroContratPrecedent() { return numeroContratPrecedent; }
    public String getGarantiesTexte() { return String.join(", ", garanties); }
    public boolean isModifiable() { return statut == StatutContrat.EN_ATTENTE; }
    public boolean isActivable() {
        return statut == StatutContrat.EN_ATTENTE || statut == StatutContrat.SUSPENDU;
    }
    public boolean isSuspendable() { return statut == StatutContrat.ACTIF; }
    public boolean isResiliable() {
        return statut == StatutContrat.EN_ATTENTE || statut == StatutContrat.ACTIF
                || statut == StatutContrat.SUSPENDU;
    }
    public boolean isRenouvelable() {
        return statut == StatutContrat.ACTIF || statut == StatutContrat.EXPIRE;
    }
}
