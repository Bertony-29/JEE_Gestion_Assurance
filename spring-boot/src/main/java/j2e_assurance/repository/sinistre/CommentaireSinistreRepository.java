package j2e_assurance.repository.sinistre;

import j2e_assurance.model.sinistre.CommentaireSinistre;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Accès aux commentaires de sinistre (requêtes JPQL de la version J2EE). Le CRUD vient de {@link JpaRepository}.
 */
public interface CommentaireSinistreRepository extends JpaRepository<CommentaireSinistre, Long> {

    /**
     * Commentaires d'un sinistre, du plus ancien au plus récent, auteur chargé.
     *
     * @param sinistreId identifiant du sinistre
     * @return les commentaires, éventuellement aucun
     */
    @Query("SELECT c FROM CommentaireSinistre c JOIN FETCH c.auteur WHERE c.sinistre.id = :sinistreId"
            + " ORDER BY c.dateCreation, c.id")
    List<CommentaireSinistre> trouverParSinistre(@Param("sinistreId") Long sinistreId);

    /**
     * Commentaires écrits par quelqu'un d'autre que le client du sinistre, c'est-à-dire par un agent (changement
     * de statut, indemnisation ou commentaire d'agent), du plus ancien au plus récent.
     *
     * @param sinistreIds sinistres visés (non vide)
     * @return des lignes {@code [identifiant du sinistre, prénom de l'auteur, nom de l'auteur]}
     */
    @Query("SELECT c.sinistre.id, a.prenom, a.nom FROM CommentaireSinistre c JOIN c.auteur a"
            + " WHERE c.sinistre.id IN :ids AND a.id <> c.sinistre.contrat.client.id ORDER BY c.dateCreation, c.id")
    List<Object[]> interventionsAgents(@Param("ids") Collection<Long> sinistreIds);
}
