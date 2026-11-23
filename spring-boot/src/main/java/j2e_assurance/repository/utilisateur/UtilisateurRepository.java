package j2e_assurance.repository.utilisateur;

import j2e_assurance.model.utilisateur.Utilisateur;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Accès aux utilisateurs. Les adresses email sont comparées en minuscules.
 *
 * <p>Les requêtes JPQL sont celles du DAO de la version J2EE. Les méthodes par défaut normalisent l'adresse
 * (espaces retirés, minuscules) avant d'appeler la requête, comme le faisait le DAO.</p>
 */
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long>, UtilisateurRepositoryCustom {

    /**
     * Recherche un utilisateur par son adresse email (sans tenir compte de la casse), avec son rôle chargé.
     *
     * @param email adresse email
     * @return l'utilisateur, ou vide s'il n'existe pas
     * @throws IllegalArgumentException si l'adresse est vide
     */
    default Optional<Utilisateur> trouverParEmail(String email) {
        return trouverParEmailNormalise(normaliser(email));
    }

    /**
     * Requête de {@link #trouverParEmail(String)}, adresse déjà normalisée.
     *
     * @param email adresse en minuscules, sans espaces autour
     * @return l'utilisateur, ou vide
     */
    @Query("select u from Utilisateur u join fetch u.role where lower(u.email) = :email")
    Optional<Utilisateur> trouverParEmailNormalise(@Param("email") String email);

    /**
     * Libellé du rôle d'un utilisateur actif (requête légère, sans charger l'entité).
     *
     * @param id identifiant de l'utilisateur
     * @return le libellé du rôle, ou vide si l'utilisateur est introuvable ou désactivé
     */
    @Query("select r.libelle from Utilisateur u join u.role r where u.id = :id and u.actif = true")
    Optional<String> roleSiActif(@Param("id") Long id);

    /**
     * Indique si une adresse email est déjà prise (sans tenir compte de la casse).
     *
     * @param email adresse email
     * @return {@code true} si un utilisateur la porte déjà
     * @throws IllegalArgumentException si l'adresse est vide
     */
    default boolean emailExiste(String email) {
        return emailPrisParUnAutre(email, null);
    }

    /**
     * Indique si une adresse email est portée par un autre utilisateur que {@code exclureId}.
     *
     * @param email     adresse email
     * @param exclureId utilisateur à ignorer (celui qu'on modifie), ou {@code null}
     * @return {@code true} si un autre utilisateur la porte
     * @throws IllegalArgumentException si l'adresse est vide
     */
    default boolean emailPrisParUnAutre(String email, Long exclureId) {
        String normalise = normaliser(email);
        long nombre = exclureId == null
                ? compterParEmail(normalise)
                : compterParEmailHorsUtilisateur(normalise, exclureId);
        return nombre > 0;
    }

    /**
     * Nombre d'utilisateurs portant une adresse.
     *
     * @param email adresse en minuscules, sans espaces autour
     * @return le nombre d'utilisateurs
     */
    @Query("select count(u) from Utilisateur u where lower(u.email) = :email")
    long compterParEmail(@Param("email") String email);

    /**
     * Nombre d'utilisateurs, autres que {@code exclure}, portant une adresse.
     *
     * @param email   adresse en minuscules, sans espaces autour
     * @param exclure utilisateur à ignorer
     * @return le nombre d'utilisateurs
     */
    @Query("select count(u) from Utilisateur u where lower(u.email) = :email and u.id <> :exclure")
    long compterParEmailHorsUtilisateur(@Param("email") String email, @Param("exclure") Long exclure);

    /**
     * Utilisateurs d'un rôle donné, triés par nom puis prénom.
     *
     * @param libelle libellé du rôle
     * @return les utilisateurs de ce rôle
     */
    @Query("select u from Utilisateur u where u.role.libelle = :libelle order by u.nom, u.prenom, u.id")
    List<Utilisateur> trouverParRole(@Param("libelle") String libelle);

    /**
     * Utilisateurs actifs, triés par nom puis prénom.
     *
     * @return les utilisateurs dont le compte est actif
     */
    @Query("select u from Utilisateur u where u.actif = true order by u.nom, u.prenom, u.id")
    List<Utilisateur> trouverTousActifs();

    /**
     * Nombre d'utilisateurs d'un rôle.
     *
     * @param libelle         libellé du rôle
     * @param actifsSeulement {@code true} pour ne compter que les comptes actifs
     * @return le nombre d'utilisateurs
     */
    default long compterParRole(String libelle, boolean actifsSeulement) {
        return actifsSeulement ? compterActifsParRole(libelle) : compterTousParRole(libelle);
    }

    /**
     * Nombre d'utilisateurs d'un rôle, actifs ou non.
     *
     * @param libelle libellé du rôle
     * @return le nombre d'utilisateurs
     */
    @Query("select count(u) from Utilisateur u where u.role.libelle = :libelle")
    long compterTousParRole(@Param("libelle") String libelle);

    /**
     * Nombre d'utilisateurs actifs d'un rôle.
     *
     * @param libelle libellé du rôle
     * @return le nombre d'utilisateurs actifs
     */
    @Query("select count(u) from Utilisateur u where u.role.libelle = :libelle and u.actif = true")
    long compterActifsParRole(@Param("libelle") String libelle);

    /**
     * Nombre de comptes désactivés.
     *
     * @return le nombre d'utilisateurs inactifs
     */
    @Query("select count(u) from Utilisateur u where u.actif = false")
    long compterInactifs();

    /**
     * Nombre d'utilisateurs d'un rôle inscrits depuis une date.
     *
     * @param libelle libellé du rôle
     * @param depuis  date de début incluse
     * @return le nombre d'inscriptions
     */
    @Query("select count(u) from Utilisateur u where u.role.libelle = :libelle and u.dateInscription >= :depuis")
    long compterInscritsDepuis(@Param("libelle") String libelle, @Param("depuis") LocalDateTime depuis);

    /**
     * Adresse email ramenée à la forme comparée en base.
     *
     * @param email adresse saisie
     * @return l'adresse sans espaces autour, en minuscules
     * @throws IllegalArgumentException si l'adresse est vide
     */
    private static String normaliser(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("L'email ne doit pas être vide.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
