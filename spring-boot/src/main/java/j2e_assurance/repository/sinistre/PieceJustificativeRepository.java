package j2e_assurance.repository.sinistre;

import j2e_assurance.model.sinistre.PieceJustificative;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Accès aux pièces justificatives (requêtes JPQL de la version J2EE). Le CRUD vient de {@link JpaRepository}.
 */
public interface PieceJustificativeRepository extends JpaRepository<PieceJustificative, Long> {

    /**
     * Pièces justificatives d'un sinistre, de la plus ancienne à la plus récente.
     *
     * @param sinistreId identifiant du sinistre
     * @return les pièces, éventuellement aucune
     */
    @Query("SELECT p FROM PieceJustificative p WHERE p.sinistre.id = :sinistreId ORDER BY p.dateAjout, p.id")
    List<PieceJustificative> trouverParSinistre(@Param("sinistreId") Long sinistreId);

    /**
     * Compte les pièces d'un sinistre.
     *
     * @param sinistreId identifiant du sinistre
     * @return le nombre de pièces
     */
    @Query("SELECT COUNT(p) FROM PieceJustificative p WHERE p.sinistre.id = :sinistreId")
    long compterParSinistre(@Param("sinistreId") Long sinistreId);

    /**
     * Charge une pièce avec son sinistre, le contrat et le client (contrôle de propriété).
     *
     * @param pieceId identifiant de la pièce
     * @return la pièce, ou {@code null} si elle n'existe pas
     */
    @Query("SELECT p FROM PieceJustificative p JOIN FETCH p.sinistre s JOIN FETCH s.contrat c JOIN FETCH c.client"
            + " WHERE p.id = :id")
    PieceJustificative trouverAvecProprietaire(@Param("id") Long pieceId);
}
