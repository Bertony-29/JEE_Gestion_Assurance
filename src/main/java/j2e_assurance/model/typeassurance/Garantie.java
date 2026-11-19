package j2e_assurance.model.typeassurance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Objects;

/**
 * Une garantie (ex : Vol, Incendie, Bris de glace).
 * Une même garantie peut être proposée par plusieurs types d'assurance.
 */
@Entity
@Table(name = "garanties")
public class Garantie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nom", nullable = false, unique = true, length = 100)
    private String nom;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** Constructeur vide obligatoire pour Hibernate. */
    public Garantie() {
    }

    public Garantie(String nom, String description) {
        this.nom = nom;
        this.description = description;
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

    /** Deux garanties sont égales si elles ont le même id en base. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Garantie)) return false;
        Garantie autre = (Garantie) o;
        return id != null && Objects.equals(id, autre.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Garantie{id=" + id + ", nom='" + nom + "'}";
    }
}
