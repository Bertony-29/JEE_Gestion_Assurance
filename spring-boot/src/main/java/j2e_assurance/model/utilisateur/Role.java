package j2e_assurance.model.utilisateur;

import jakarta.persistence.*;

/**
 * Représente un rôle attribuable à un utilisateur
 * dans l'application.
 *
 * Chaque rôle possède un libellé unique.
 * Plusieurs utilisateurs peuvent partager le même rôle.
 */
@Entity
@Table(name="roles")
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Nom du rôle (ex : CLIENT, AGENT ou ADMIN).
     */
    @Column(name="libelle", nullable=false, unique=true)
    private String libelle;

    /** Constructeur requis par JPA. */
    public Role() {
    }

    /**
     * Crée un rôle avec son libellé.
     *
     * @param libelle libellé unique du rôle
     */
    public Role(String libelle) {
        this.libelle = libelle;
    }

    public Long getId(){return id;}
    public String getLibelle(){return libelle;}

    public void setLibelle(String libelle){this.libelle = libelle;}

}
