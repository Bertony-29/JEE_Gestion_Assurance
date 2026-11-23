package j2e_assurance.repository.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Accès aux garanties (requêtes JPQL de la version J2EE). Le CRUD vient de {@link JpaRepository}.
 */
public interface GarantieRepository extends JpaRepository<Garantie, Long> {

    /**
     * Toutes les garanties, triées par nom (pour les listes et cases à cocher).
     *
     * @return les garanties
     */
    @Query("SELECT g FROM Garantie g ORDER BY g.nom")
    List<Garantie> trouverToutesTriees();

    /**
     * Recherche une garantie par son nom exact.
     *
     * @param nom nom exact
     * @return la garantie, ou {@code null} si elle n'existe pas
     */
    @Query("SELECT g FROM Garantie g WHERE g.nom = :nom")
    Garantie trouverParNom(@Param("nom") String nom);

    /**
     * Indique si une garantie porte déjà ce nom (pour valider les formulaires).
     *
     * @param nom nom saisi
     * @return {@code true} si le nom existe
     */
    default boolean nomExisteDeja(String nom) {
        return trouverParNom(nom) != null;
    }

    /**
     * Indique si au moins un type d'assurance propose cette garantie. À vérifier avant une suppression : la base
     * la refuserait de toute façon.
     *
     * @param garantieId identifiant de la garantie
     * @return {@code true} si un type la propose
     */
    default boolean estUtilisee(Long garantieId) {
        return compterTypesProposant(garantieId) > 0;
    }

    /**
     * Nombre de types d'assurance qui proposent une garantie.
     *
     * @param garantieId identifiant de la garantie
     * @return le nombre de types
     */
    @Query("SELECT COUNT(t) FROM TypeAssurance t JOIN t.garanties g WHERE g.id = :id")
    long compterTypesProposant(@Param("id") Long garantieId);

    /**
     * Indique si une garantie autre que celle indiquée porte déjà ce nom, sans tenir compte de la casse.
     *
     * @param nom     nom saisi
     * @param idExclu identifiant de la garantie modifiée, ou {@code null} en création
     * @return {@code true} si le nom est déjà pris
     */
    default boolean nomPrisParUneAutre(String nom, Long idExclu) {
        return compterNomHorsGarantie(nom, idExclu == null ? -1L : idExclu) > 0;
    }

    /**
     * Nombre de garanties, autres que {@code idExclu}, portant un nom (casse ignorée).
     *
     * @param nom     nom saisi
     * @param idExclu identifiant à ignorer
     * @return le nombre de garanties
     */
    @Query("SELECT COUNT(g) FROM Garantie g WHERE LOWER(g.nom) = LOWER(:nom) AND g.id <> :id")
    long compterNomHorsGarantie(@Param("nom") String nom, @Param("id") Long idExclu);

    /**
     * Garanties dont l'identifiant figure dans la liste (cases cochées d'un formulaire).
     *
     * @param ids identifiants recherchés, éventuellement vide
     * @return les garanties trouvées, triées par nom ; un identifiant inconnu est simplement absent
     */
    default List<Garantie> trouverParIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return chercherParIds(ids);
    }

    /**
     * Requête de {@link #trouverParIds(Collection)}, liste non vide.
     *
     * @param ids identifiants recherchés (non vide)
     * @return les garanties trouvées, triées par nom
     */
    @Query("SELECT g FROM Garantie g WHERE g.id IN :ids ORDER BY g.nom")
    List<Garantie> chercherParIds(@Param("ids") Collection<Long> ids);
}
