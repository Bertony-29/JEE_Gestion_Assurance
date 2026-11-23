package j2e_assurance.repository.typeassurance;

import j2e_assurance.model.typeassurance.TypeAssurance;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Accès aux types d'assurance (requêtes JPQL de la version J2EE). Le CRUD vient de {@link JpaRepository}.
 */
public interface TypeAssuranceRepository extends JpaRepository<TypeAssurance, Long> {

    /**
     * Types encore proposés aux clients, triés par nom (choix du type à la création d'un contrat).
     *
     * @return les types actifs
     */
    @Query("SELECT t FROM TypeAssurance t WHERE t.actif = true ORDER BY t.nom")
    List<TypeAssurance> trouverActifs();

    /**
     * Recherche un type par son nom exact.
     *
     * @param nom nom exact
     * @return le type, ou {@code null} s'il n'existe pas
     */
    @Query("SELECT t FROM TypeAssurance t WHERE t.nom = :nom")
    TypeAssurance trouverParNom(@Param("nom") String nom);

    /**
     * Indique si un type porte déjà ce nom (pour valider les formulaires).
     *
     * @param nom nom saisi
     * @return {@code true} si le nom existe
     */
    default boolean nomExisteDeja(String nom) {
        return trouverParNom(nom) != null;
    }

    /**
     * Tous les types, actifs ou non, triés par nom (liste de l'administrateur).
     *
     * @return les types
     */
    @Query("SELECT t FROM TypeAssurance t ORDER BY t.nom")
    List<TypeAssurance> trouverTousTries();

    /**
     * Recherche un type par son code stable.
     *
     * @param code code exact (par exemple AUTO)
     * @return le type, ou {@code null} s'il n'existe pas
     */
    @Query("SELECT t FROM TypeAssurance t WHERE t.code = :code")
    TypeAssurance trouverParCode(@Param("code") String code);

    /**
     * Indique si un type autre que celui indiqué porte déjà ce nom, sans tenir compte de la casse.
     *
     * @param nom     nom saisi
     * @param idExclu identifiant du type modifié, ou {@code null} en création
     * @return {@code true} si le nom est déjà pris
     */
    default boolean nomPrisParUnAutre(String nom, Long idExclu) {
        return compterNomHorsType(nom, idExclu == null ? -1L : idExclu) > 0;
    }

    /**
     * Nombre de types, autres que {@code idExclu}, portant un nom (casse ignorée).
     *
     * @param nom     nom saisi
     * @param idExclu identifiant à ignorer
     * @return le nombre de types
     */
    @Query("SELECT COUNT(t) FROM TypeAssurance t WHERE LOWER(t.nom) = LOWER(:nom) AND t.id <> :id")
    long compterNomHorsType(@Param("nom") String nom, @Param("id") Long idExclu);

    /**
     * Nombre de contrats de ce type qui couvrent au moins une des garanties indiquées.
     *
     * @param typeId      identifiant du type
     * @param garantieIds identifiants des garanties (non vide)
     * @return le nombre de contrats distincts
     */
    @Query("SELECT COUNT(DISTINCT c) FROM Contrat c JOIN c.garanties g"
            + " WHERE c.typeAssurance.id = :type AND g.id IN :garanties")
    long compterContratsCouvrant(@Param("type") Long typeId, @Param("garanties") Collection<Long> garantieIds);

    /**
     * Indique si un type autre que celui indiqué porte déjà ce code.
     *
     * @param code    code saisi (déjà en majuscules)
     * @param idExclu identifiant du type modifié, ou {@code null} en création
     * @return {@code true} si le code est déjà pris
     */
    default boolean codePrisParUnAutre(String code, Long idExclu) {
        return compterCodeHorsType(code, idExclu == null ? -1L : idExclu) > 0;
    }

    /**
     * Nombre de types, autres que {@code idExclu}, portant un code.
     *
     * @param code    code saisi
     * @param idExclu identifiant à ignorer
     * @return le nombre de types
     */
    @Query("SELECT COUNT(t) FROM TypeAssurance t WHERE t.code = :code AND t.id <> :id")
    long compterCodeHorsType(@Param("code") String code, @Param("id") Long idExclu);
}
