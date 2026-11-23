package j2e_assurance.model.sinistre;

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
 * Représente une pièce justificative (photo, PDF, ...) jointe à un sinistre.
 *
 * Le fichier lui-même est stocké sur le disque du serveur ;
 * seule la référence (chemin de stockage) est conservée en base.
 */
@Entity
@Table(name="pieces_justificatives")
public class PieceJustificative {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Nom d'origine du fichier, tel qu'envoyé par le client.
     */
    @Column(name="nom_fichier", nullable=false)
    private String nomFichier;
    /**
     * Chemin du fichier sur le serveur (nom regénéré, jamais celui du client).
     */
    @Column(name="chemin_stockage", nullable=false)
    private String cheminStockage;
    @Column(name="type_mime", nullable=false)
    private String typeMime;
    @Column(name="date_ajout", nullable=false)
    private LocalDateTime dateAjout = LocalDateTime.now();

    @ManyToOne
    @JoinColumn(name="sinistre_id", nullable=false)
    private Sinistre sinistre;

    public PieceJustificative(){}

    public Long getId() { return id; }
    public String getNomFichier() { return nomFichier; }
    public String getCheminStockage() { return cheminStockage; }
    public String getTypeMime() { return typeMime; }
    public LocalDateTime getDateAjout() { return dateAjout; }
    public Sinistre getSinistre() { return sinistre; }

    public void setNomFichier(String nomFichier) { this.nomFichier = nomFichier; }
    public void setCheminStockage(String cheminStockage) { this.cheminStockage = cheminStockage; }
    public void setTypeMime(String typeMime) { this.typeMime = typeMime; }
    public void setSinistre(Sinistre sinistre) { this.sinistre = sinistre; }
}