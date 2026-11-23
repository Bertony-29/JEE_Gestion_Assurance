package j2e_assurance.model.utilisateur;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;import java.time.LocalDateTime;

/**
 * Représente un utilisateur de l'application.
 *
 * Cette entité est associée à la table "utilisateurs"
 * et possède un rôle déterminant ses droits d'accès.
 */
@Entity
@Table(name="utilisateurs")
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name="nom", nullable=false)
    private String nom;
    @Column(name="prenom", nullable=false)
    private String prenom;
    @Column(name="email", nullable=false, unique=true)
    private String email;
    @Column(name="mot_de_passe_hash", nullable=false)
    private String motDePasseHash;
    @Column(name="telephone")
    private String numero;
    @Column(name="adresse")
    private String adresse;
    @Column(name="date_inscription", nullable=false)
    private LocalDateTime dateInscription = LocalDateTime.now();
    @Column(name="actif", nullable=false)
    private boolean actif = true;

    @ManyToOne
    @JoinColumn(name="role_id", nullable=false)
    private Role role;

    /** Constructeur requis par JPA. */
    public Utilisateur(){}

    /**
     * Crée un utilisateur avec son nom et son prénom.
     *
     * @param nom    nom de famille
     * @param prenom prénom
     */
    public Utilisateur(String nom, String prenom) {
        this.nom = nom;
        this.prenom = prenom;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() {return prenom; }
    public String getEmail() { return email; }
    public String getMotDePasseHash() { return motDePasseHash; }
    public String getNumero() { return numero; }
    public String getAdresse() { return adresse; }
    public LocalDateTime getDateInscription() { return dateInscription; }
    public boolean isActif() { return actif; }
    public Role getRole() { return role; }


    public void setNom(String nom) { this.nom = nom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }
    public void setEmail(String email) { this.email = email; }
    public void setMotDePasseHash(String mdph) { this.motDePasseHash = mdph; }
    public void setNumero(String numero) { this.numero = numero; }
    public void setAdresse(String adresse) { this.adresse = adresse; }
    public void setRole(Role role) { this.role = role; }
    /**
     * Active le compte utilisateur.
     */
    public void activer() { this.actif = true; }
    /**
     * Désactive le compte utilisateur.
     */
    public void desactiver() { this.actif = false; }


}
