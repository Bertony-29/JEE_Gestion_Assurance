package j2e_assurance.dao.utilisateur;

import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.utilisateur.Utilisateur;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Accès aux utilisateurs. Les adresses email sont comparées en minuscules.
 */
public class UtilisateurDAO extends GenericDAO<Utilisateur> {
    private EntityManager entityManager;

    /**
     * @param entityManager gestionnaire d'entités de la requête en cours
     */
    public UtilisateurDAO(EntityManager entityManager){
        super(entityManager, Utilisateur.class);
        this.entityManager = entityManager;
    }

    /**
     * Recherche un utilisateur par son adresse email (sans tenir compte de la casse).
     *
     * @param email adresse email
     * @return l'utilisateur, ou vide s'il n'existe pas
     */
    public Optional<Utilisateur> trouverParEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("L'email ne doit pas être vide.");
        }

        return entityManager.createQuery(
                        "select u from Utilisateur u join fetch u.role where lower(u.email) = :email", Utilisateur.class)
                    .setParameter("email", email.trim().toLowerCase(Locale.ROOT))
                    .getResultStream()
                    .findFirst();
    }

    /**
     * Libellé du rôle d'un utilisateur actif (requête légère, sans charger l'entité).
     *
     * @param id identifiant de l'utilisateur
     * @return le libellé du rôle, ou vide si l'utilisateur est introuvable ou désactivé
     */
    public Optional<String> roleSiActif(Long id) {
        return entityManager.createQuery("select r.libelle from Utilisateur u join u.role r"
                        + " where u.id = :id and u.actif = true", String.class)
                .setParameter("id", id)
                .getResultStream()
                .findFirst();
    }

    /**
     * Indique si une adresse email est déjà prise (sans tenir compte de la casse).
     *
     * @param email adresse email
     * @return {@code true} si un utilisateur la porte déjà
     */
    public boolean emailExiste(String email) {
        return emailPrisParUnAutre(email, null);
    }

    /**
     * Indique si une adresse email est portée par un autre utilisateur que {@code exclureId}.
     *
     * @param email     adresse email
     * @param exclureId utilisateur à ignorer (celui qu'on modifie), ou {@code null}
     * @return {@code true} si un autre utilisateur la porte
     */
    public boolean emailPrisParUnAutre(String email, Long exclureId) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("L'email ne doit pas être vide.");
        }
        TypedQuery<Long> requete = entityManager.createQuery("select count(u) from Utilisateur u"
                        + " where lower(u.email) = :email" + (exclureId != null ? " and u.id <> :exclure" : ""), Long.class)
                .setParameter("email", email.trim().toLowerCase(Locale.ROOT));
        if (exclureId != null) {
            requete.setParameter("exclure", exclureId);
        }
        return requete.getSingleResult() > 0;
    }

    /**
     * Utilisateurs d'un rôle donné.
     *
     * @param libelle libellé du rôle
     * @return les utilisateurs de ce rôle
     */
    public List<Utilisateur> trouverParRole(String libelle){
        if (libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Le libelle du rôle ne doit pas être vide.");
        }

        return entityManager.createQuery("select u from Utilisateur u where u.role.libelle = :libelle"
                + " order by u.nom, u.prenom, u.id", Utilisateur.class)
        .setParameter("libelle", libelle)
        .getResultList();

    }

    /**
     * Utilisateurs actifs.
     *
     * @return les utilisateurs dont le compte est actif
     */
    public List<Utilisateur> trouverTousActifs(){
        return entityManager.createQuery("select u from Utilisateur u where u.actif = true"
                + " order by u.nom, u.prenom, u.id", Utilisateur.class)
        .getResultList();
    }

    /**
     * Recherche par texte (nom, prénom ou email, sans casse) et par rôle, triée par nom puis prénom.
     *
     * @param texte   texte cherché, ou {@code null} pour tous
     * @param libelle libellé du rôle, ou {@code null} pour tous les rôles
     * @return les utilisateurs correspondants, avec leur rôle chargé
     */
    public List<Utilisateur> rechercher(String texte, String libelle) {
        StringBuilder jpql = new StringBuilder("select u from Utilisateur u join fetch u.role r where 1 = 1");
        if (texte != null) {
            jpql.append(" and (lower(u.nom) like :motif or lower(u.prenom) like :motif or lower(u.email) like :motif)");
        }
        if (libelle != null) {
            jpql.append(" and r.libelle = :libelle");
        }
        jpql.append(" order by u.nom, u.prenom, u.id");
        TypedQuery<Utilisateur> requete = entityManager.createQuery(jpql.toString(), Utilisateur.class);
        if (texte != null) {
            requete.setParameter("motif", "%" + echapper(texte.toLowerCase(Locale.ROOT)) + "%");
        }
        if (libelle != null) {
            requete.setParameter("libelle", libelle);
        }
        return requete.getResultList();
    }

    /**
     * Nombre d'utilisateurs d'un rôle.
     *
     * @param libelle       libellé du rôle
     * @param actifsSeulement {@code true} pour ne compter que les comptes actifs
     * @return le nombre d'utilisateurs
     */
    public long compterParRole(String libelle, boolean actifsSeulement) {
        return entityManager.createQuery("select count(u) from Utilisateur u where u.role.libelle = :libelle"
                        + (actifsSeulement ? " and u.actif = true" : ""), Long.class)
                .setParameter("libelle", libelle)
                .getSingleResult();
    }

    /**
     * Nombre de comptes désactivés.
     *
     * @return le nombre d'utilisateurs inactifs
     */
    public long compterInactifs() {
        return entityManager.createQuery("select count(u) from Utilisateur u where u.actif = false", Long.class)
                .getSingleResult();
    }

    /**
     * Nombre d'utilisateurs d'un rôle inscrits depuis une date.
     *
     * @param libelle libellé du rôle
     * @param depuis  date de début incluse
     * @return le nombre d'inscriptions
     */
    public long compterInscritsDepuis(String libelle, LocalDateTime depuis) {
        return entityManager.createQuery("select count(u) from Utilisateur u where u.role.libelle = :libelle"
                        + " and u.dateInscription >= :depuis", Long.class)
                .setParameter("libelle", libelle)
                .setParameter("depuis", depuis)
                .getSingleResult();
    }

    /** Neutralise les jokers de LIKE saisis par l'utilisateur (échappement par défaut de PostgreSQL). */
    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
