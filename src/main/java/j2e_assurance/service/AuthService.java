package j2e_assurance.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import j2e_assurance.dao.utilisateur.RoleDAO;
import j2e_assurance.dao.utilisateur.UtilisateurDAO;
import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.utilisateur.SaisieUtilisateur;
import j2e_assurance.util.JPAUtil;
import j2e_assurance.util.SessionUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.PersistenceException;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * Comptes et mots de passe : inscription d'un client, création d'un compte par l'administrateur,
 * authentification et changement de mot de passe. Les mots de passe sont hachés par BCrypt ;
 * le haché ne sort jamais de ce service vers une vue.
 */
public class AuthService {

    /** Coût de hachage BCrypt. */
    private static final int COUT_BCRYPT = 12;

    /** Code SQL d'une violation de contrainte d'unicité (PostgreSQL). */
    private static final String VIOLATION_UNICITE = "23505";

    /**
     * Inscrit un nouveau client (le rôle est toujours CLIENT). Les champs ont été validés par la servlet.
     *
     * @return l'identifiant du compte créé
     * @throws EmailDejaUtiliseException si l'adresse email est déjà prise
     */
    public Long inscrire(String email, String motDePasse, String nom, String prenom, String telephone, String adresse) {
        return enregistrer(email, motDePasse, nom, prenom, telephone, adresse,
                em -> new RoleDAO(em).trouverParLibelle(SessionUtil.CLIENT)
                        .orElseThrow(() -> new IllegalStateException("Le rôle CLIENT n'existe pas.")));
    }

    /**
     * Crée un compte de n'importe quel rôle (administrateur). Les champs ont été validés par la servlet.
     *
     * @param roleId identifiant du rôle attribué
     * @return l'identifiant du compte créé
     * @throws EmailDejaUtiliseException si l'adresse email est déjà prise
     * @throws RegleMetierException      si le rôle n'existe pas
     */
    public Long creer(String email, String motDePasse, String nom, String prenom, String telephone, String adresse,
                      Long roleId) {
        return enregistrer(email, motDePasse, nom, prenom, telephone, adresse, em -> {
            Role role = new RoleDAO(em).trouver(roleId);
            if (role == null) {
                throw new RegleMetierException("Ce rôle n'existe pas.");
            }
            return role;
        });
    }

    private Long enregistrer(String email, String motDePasse, String nom, String prenom, String telephone,
                             String adresse, Function<EntityManager, Role> choixRole) {
        exigerTexte(email, "L'email est obligatoire.");
        exigerTexte(motDePasse, "Le mot de passe est obligatoire.");
        exigerTexte(nom, "Le nom est obligatoire.");
        exigerTexte(prenom, "Le prénom est obligatoire.");
        String emailNormalise = email.trim().toLowerCase(Locale.ROOT);
        String motDePasseHash = hacher(motDePasse);

        EntityManager entityManager = JPAUtil.getEntityManager();
        EntityTransaction et = entityManager.getTransaction();
        try {
            UtilisateurDAO udao = new UtilisateurDAO(entityManager);
            et.begin();
            if (udao.emailExiste(emailNormalise)) {
                throw new EmailDejaUtiliseException("Cette adresse email est déjà utilisée.");
            }
            Utilisateur utilisateur = new Utilisateur(nom.trim(), prenom.trim());
            utilisateur.setEmail(emailNormalise);
            utilisateur.setMotDePasseHash(motDePasseHash);
            utilisateur.setNumero(videEnNull(telephone));
            utilisateur.setAdresse(videEnNull(adresse));
            utilisateur.setRole(choixRole.apply(entityManager));
            udao.ajouter(utilisateur);
            et.commit();
            return utilisateur.getId();
        } catch (PersistenceException e) {
            annuler(et);
            if (estViolationUnicite(e)) {
                throw new EmailDejaUtiliseException("Cette adresse email est déjà utilisée.");
            }
            throw e;
        } catch (RuntimeException e) {
            annuler(et);
            throw e;
        } finally {
            entityManager.close();
        }
    }

    /**
     * Authentifie un utilisateur actif. Email inconnu, mot de passe faux ou compte désactivé donnent
     * la même exception, pour ne rien révéler.
     *
     * @return l'utilisateur authentifié, avec son rôle chargé
     * @throws AuthentificationException si l'authentification échoue
     */
    public Utilisateur authentifier(String email, String motDePasse) throws AuthentificationException{
        if (email == null || email.isBlank())
            throw new IllegalArgumentException("L'email est obligatoire.");
        if (motDePasse == null || motDePasse.isBlank())
            throw new IllegalArgumentException("Le mot de passe est obligatoire.");

        EntityManager entityManager = JPAUtil.getEntityManager();
        try {
            UtilisateurDAO udao = new UtilisateurDAO(entityManager);
            Utilisateur utilisateur = udao.trouverParEmail(email)
                    .orElseThrow(() -> new AuthentificationException("Identifiants incorrects."));
            if (!verifier(motDePasse, utilisateur.getMotDePasseHash()) || !utilisateur.isActif()) {
                throw new AuthentificationException("Identifiants incorrects.");
            }
            return utilisateur;
        } finally {
            entityManager.close();
        }
    }

    /**
     * Relit en base le rôle d'un utilisateur s'il est encore actif. Appelé par le filtre commun à chaque
     * requête d'un utilisateur connecté, pour qu'un compte désactivé ou un rôle changé prenne effet
     * sans attendre la fin de la session.
     *
     * @param utilisateurId identifiant pris en session
     * @return le libellé du rôle, ou vide si le compte est introuvable ou désactivé
     */
    public Optional<String> roleSiActif(Long utilisateurId) {
        EntityManager entityManager = JPAUtil.getEntityManager();
        try {
            return new UtilisateurDAO(entityManager).roleSiActif(utilisateurId);
        } finally {
            entityManager.close();
        }
    }

    /**
     * Change le mot de passe d'un utilisateur après contrôle de l'ancien. Le nouveau a été validé
     * (longueur, confirmation) par la servlet ; sa longueur minimale est recontrôlée ici.
     *
     * @throws RegleMetierException si l'ancien mot de passe est faux
     */
    public void modifierMotDePasse(long utilisateurId,
    String ancienMotDePasse, String nouveauMotDePasse) {

            if (ancienMotDePasse == null || ancienMotDePasse.isBlank()
                    || nouveauMotDePasse == null || nouveauMotDePasse.isBlank()) {
                throw new IllegalArgumentException("Tous les champs sont obligatoires.");
            }

            if (nouveauMotDePasse.length() < 8) {
                throw new IllegalArgumentException(
                        "Le nouveau mot de passe doit contenir au moins 8 caractères."
                );
            }

            EntityManager em = JPAUtil.getEntityManager();
            EntityTransaction transaction = em.getTransaction();

            try {
                transaction.begin();

                UtilisateurDAO utilisateurDAO = new UtilisateurDAO(em);
                Utilisateur utilisateur = utilisateurDAO.trouver(utilisateurId);

                if (utilisateur == null) {
                    throw new IllegalArgumentException("Utilisateur introuvable.");
                }

                if (!verifier(ancienMotDePasse, utilisateur.getMotDePasseHash())) {
                    throw new RegleMetierException("L'ancien mot de passe est incorrect.");
                }

                utilisateur.setMotDePasseHash(hacher(nouveauMotDePasse));

                transaction.commit();

            } catch (RuntimeException e) {
                annuler(transaction);
                throw e;

            } finally {
                em.close();
            }
    }

    /**
     * Indique si une exception de persistance vient d'une contrainte d'unicité de la base.
     *
     * @param erreur exception levée à l'écriture
     * @return {@code true} pour une violation d'unicité (code SQL 23505)
     */
    public static boolean estViolationUnicite(Throwable erreur) {
        for (Throwable t = erreur; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql && VIOLATION_UNICITE.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private static String hacher(String motDePasse) {
        return BCrypt.withDefaults().hashToString(COUT_BCRYPT, motDePasse.toCharArray());
    }

    /**
     * Compare un mot de passe saisi à un haché. Au-delà de 72 octets, BCrypt refuse le mot de passe par une
     * exception ; or aucun haché n'a pu être fait d'un tel mot de passe (limite contrôlée à la saisie) : il
     * est donc simplement faux, comme n'importe quel mot de passe erroné.
     */
    private static boolean verifier(String motDePasse, String hache) {
        if (motDePasse.getBytes(StandardCharsets.UTF_8).length > SaisieUtilisateur.MOT_DE_PASSE_MAX_OCTETS) {
            return false;
        }
        return BCrypt.verifyer().verify(motDePasse.toCharArray(), hache).verified;
    }

    private static void exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }

    private static String videEnNull(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.trim();
    }

    private static void annuler(EntityTransaction transaction) {
        if (transaction.isActive()) {
            transaction.rollback();
        }
    }
}
