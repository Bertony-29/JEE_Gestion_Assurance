package j2e_assurance.model.typeassurance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Un type d'assurance (ex : Auto, Habitation, Santé).
 * C'est une donnée en base et non un enum : on peut ajouter un type
 * sans modifier le code (exigence d'extensibilité du sujet).
 */
@Entity
@Table(name = "types_assurance")
public class TypeAssurance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nom", nullable = false, unique = true, length = 100)
    private String nom;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** BigDecimal et non double : un montant en euros ne doit jamais être arrondi. */
    @Column(name = "prix_base", nullable = false, precision = 10, scale = 2)
    private BigDecimal prixBase;

    /**
     * Code stable du type (ex : AUTO). Il choisit le calcul de prime indicative
     * (voir RegistreCalculsPrime) ; facultatif : sans code, le calcul par défaut s'applique.
     */
    @Column(name = "code", unique = true, length = 30)
    private String code;

    /** Un type désactivé n'est plus proposé, mais les anciens contrats restent valides. */
    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    /**
     * Garanties proposées par ce type.
     * La table d'association type_assurance_garanties relie les deux tables.
     * EAGER : les garanties sont chargées avec le type (elles sont peu nombreuses),
     * ce qui évite une erreur LazyInitializationException dans les JSP.
     */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "type_assurance_garanties",
            joinColumns = @JoinColumn(name = "type_assurance_id"),
            inverseJoinColumns = @JoinColumn(name = "garantie_id")
    )
    private Set<Garantie> garanties = new HashSet<>();

    /** Constructeur vide obligatoire pour Hibernate. */
    public TypeAssurance() {
    }

    public TypeAssurance(String nom, String description, BigDecimal prixBase) {
        this.nom = nom;
        this.description = description;
        this.prixBase = prixBase;
    }

    public void ajouterGarantie(Garantie garantie) {
        garanties.add(garantie);
    }

    public void retirerGarantie(Garantie garantie) {
        garanties.remove(garantie);
    }

    /** Utile pour P3 : vérifier qu'une garantie choisie pour un contrat est bien proposée par ce type. */
    public boolean proposeGarantie(Garantie garantie) {
        return garanties.contains(garantie);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    /** @return le code stable du type, ou null */
    public String getCode() {
        return code;
    }

    /** @param code code stable du type, ou null */
    public void setCode(String code) {
        this.code = code;
    }

    public BigDecimal getPrixBase() {
        return prixBase;
    }

    public void setPrixBase(BigDecimal prixBase) {
        this.prixBase = prixBase;
    }

    public boolean isActif() {
        return actif;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }

    public Set<Garantie> getGaranties() {
        return garanties;
    }

    /**
     * @return les garanties triées par nom, pour un affichage dans un ordre stable
     *         (l'ensemble lui-même n'a pas d'ordre)
     */
    public List<Garantie> getGarantiesTriees() {
        return garanties.stream()
                .sorted(Comparator.comparing(Garantie::getNom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public void setGaranties(Set<Garantie> garanties) {
        this.garanties = garanties;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TypeAssurance)) return false;
        TypeAssurance autre = (TypeAssurance) o;
        return id != null && Objects.equals(id, autre.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "TypeAssurance{id=" + id + ", nom='" + nom + "', prixBase=" + prixBase + "}";
    }
}
