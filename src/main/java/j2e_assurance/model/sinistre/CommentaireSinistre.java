package j2e_assurance.model.sinistre;

import j2e_assurance.model.utilisateur.Utilisateur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Représente un commentaire ajouté sur un sinistre
 * (typiquement par un agent pendant l'analyse).
 */
@Entity
@Table(name="commentaires_sinistres")
public class CommentaireSinistre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name="contenu", nullable=false, length=2000)
    private String contenu;
    @Column(name="date_creation", nullable=false)
    private LocalDateTime dateCreation = LocalDateTime.now();

    @ManyToOne
    @JoinColumn(name="sinistre_id", nullable=false)
    private Sinistre sinistre;

    @ManyToOne
    @JoinColumn(name="auteur_id", nullable=false)
    private Utilisateur auteur;

    public CommentaireSinistre(){}

    public Long getId() { return id; }
    public String getContenu() { return contenu; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public Sinistre getSinistre() { return sinistre; }
    public Utilisateur getAuteur() { return auteur; }

    public void setContenu(String contenu) { this.contenu = contenu; }
    public void setSinistre(Sinistre sinistre) { this.sinistre = sinistre; }
    public void setAuteur(Utilisateur auteur) { this.auteur = auteur; }
}