package j2e_assurance.service;

import j2e_assurance.dto.utilisateur.FormulaireUtilisateur;
import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.utilisateur.RoleRepository;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.UtilisateurConnecte;
import jakarta.persistence.PersistenceException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comptes et mots de passe : inscription d'un client, création d'un compte par l'administrateur,
 * authentification et changement de mot de passe. Les mots de passe sont hachés par BCrypt ;
 * le haché ne sort jamais de ce service vers une vue. Seul ce service utilise l'encodeur.
 */
@Service
public class AuthService {

    /** Code SQL d'une violation de contrainte d'unicité (PostgreSQL). */
    private static final String VIOLATION_UNICITE = "23505";

    private static final String EMAIL_DEJA_UTILISE = "Cette adresse email est déjà utilisée.";

    private final UtilisateurRepository utilisateurs;
    private final RoleRepository roles;
    private final PasswordEncoder encodeur;

    /**
     * @param utilisateurs dépôt des utilisateurs
     * @param roles        dépôt des rôles
     * @param encodeur     hachage BCrypt des mots de passe
     */
    public AuthService(UtilisateurRepository utilisateurs, RoleRepository roles, PasswordEncoder encodeur) {
        this.utilisateurs = utilisateurs;
        this.roles = roles;
        this.encodeur = encodeur;
    }

    /**
     * Inscrit un nouveau client (le rôle est toujours CLIENT). Les champs ont été validés par le contrôleur.
     *
     * @param email      adresse email
     * @param motDePasse mot de passe en clair
     * @param nom        nom de famille
     * @param prenom     prénom
     * @param telephone  téléphone, facultatif
     * @param adresse    adresse postale, facultative
     * @return l'identifiant du compte créé
     * @throws EmailDejaUtiliseException si l'adresse email est déjà prise
     */
    @Transactional
    public Long inscrire(String email, String motDePasse, String nom, String prenom, String telephone, String adresse) {
        return enregistrer(email, motDePasse, nom, prenom, telephone, adresse,
                () -> roles.trouverParLibelle(UtilisateurConnecte.CLIENT)
                        .orElseThrow(() -> new IllegalStateException("Le rôle CLIENT n'existe pas.")));
    }

    /**
     * Crée un compte de n'importe quel rôle (administrateur). Les champs ont été validés par le contrôleur.
     *
     * @param email      adresse email
     * @param motDePasse mot de passe en clair
     * @param nom        nom de famille
     * @param prenom     prénom
     * @param telephone  téléphone, facultatif
     * @param adresse    adresse postale, facultative
     * @param roleId     identifiant du rôle attribué
     * @return l'identifiant du compte créé
     * @throws EmailDejaUtiliseException si l'adresse email est déjà prise
     * @throws RegleMetierException      si le rôle n'existe pas
     */
    @Transactional
    public Long creer(String email, String motDePasse, String nom, String prenom, String telephone, String adresse,
                      Long roleId) {
        return enregistrer(email, motDePasse, nom, prenom, telephone, adresse,
                () -> roles.findById(roleId).orElseThrow(() -> new RegleMetierException("Ce rôle n'existe pas.")));
    }

    private Long enregistrer(String email, String motDePasse, String nom, String prenom, String telephone,
                             String adresse, Supplier<Role> choixRole) {
        exigerTexte(email, "L'email est obligatoire.");
        exigerTexte(motDePasse, "Le mot de passe est obligatoire.");
        exigerTexte(nom, "Le nom est obligatoire.");
        exigerTexte(prenom, "Le prénom est obligatoire.");
        String emailNormalise = email.trim().toLowerCase(Locale.ROOT);
        String motDePasseHash = hacher(motDePasse);

        if (utilisateurs.emailExiste(emailNormalise)) {
            throw new EmailDejaUtiliseException(EMAIL_DEJA_UTILISE);
        }
        Utilisateur utilisateur = new Utilisateur(nom.trim(), prenom.trim());
        utilisateur.setEmail(emailNormalise);
        utilisateur.setMotDePasseHash(motDePasseHash);
        utilisateur.setNumero(videEnNull(telephone));
        utilisateur.setAdresse(videEnNull(adresse));
        utilisateur.setRole(choixRole.get());
        try {
            return utilisateurs.saveAndFlush(utilisateur).getId();
        } catch (PersistenceException | DataAccessException e) {
            if (estViolationUnicite(e)) {
                throw new EmailDejaUtiliseException(EMAIL_DEJA_UTILISE);
            }
            throw e;
        }
    }

    /**
     * Authentifie un utilisateur actif. Email inconnu, mot de passe faux ou compte désactivé donnent
     * la même exception, pour ne rien révéler.
     *
     * @param email      adresse email (casse indifférente)
     * @param motDePasse mot de passe en clair
     * @return l'utilisateur authentifié, avec son rôle chargé
     * @throws AuthentificationException si l'authentification échoue
     * @throws IllegalArgumentException  si l'email ou le mot de passe est vide
     */
    @Transactional(readOnly = true)
    public Utilisateur authentifier(String email, String motDePasse) throws AuthentificationException {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("L'email est obligatoire.");
        }
        if (motDePasse == null || motDePasse.isBlank()) {
            throw new IllegalArgumentException("Le mot de passe est obligatoire.");
        }
        Utilisateur utilisateur = utilisateurs.trouverParEmail(email)
                .orElseThrow(() -> new AuthentificationException("Identifiants incorrects."));
        if (!verifier(motDePasse, utilisateur.getMotDePasseHash()) || !utilisateur.isActif()) {
            throw new AuthentificationException("Identifiants incorrects.");
        }
        return utilisateur;
    }

    /**
     * Relit en base le rôle d'un utilisateur s'il est encore actif.
     *
     * @param utilisateurId identifiant pris en session
     * @return le libellé du rôle, ou vide si le compte est introuvable ou désactivé
     */
    @Transactional(readOnly = true)
    public Optional<String> roleSiActif(Long utilisateurId) {
        return utilisateurs.roleSiActif(utilisateurId);
    }

    /**
     * Change le mot de passe d'un utilisateur après contrôle de l'ancien. Le nouveau a été validé
     * (longueur, confirmation) par le contrôleur ; sa longueur minimale est recontrôlée ici.
     *
     * @param utilisateurId     utilisateur concerné
     * @param ancienMotDePasse  mot de passe actuel
     * @param nouveauMotDePasse nouveau mot de passe
     * @throws RegleMetierException     si l'ancien mot de passe est faux
     * @throws IllegalArgumentException si un champ est vide, si le nouveau est trop court ou si l'utilisateur
     *                                  n'existe pas
     */
    @Transactional
    public void modifierMotDePasse(long utilisateurId, String ancienMotDePasse, String nouveauMotDePasse) {
        if (ancienMotDePasse == null || ancienMotDePasse.isBlank()
                || nouveauMotDePasse == null || nouveauMotDePasse.isBlank()) {
            throw new IllegalArgumentException("Tous les champs sont obligatoires.");
        }
        if (nouveauMotDePasse.length() < FormulaireUtilisateur.MOT_DE_PASSE_MIN) {
            throw new IllegalArgumentException("Le nouveau mot de passe doit contenir au moins 8 caractères.");
        }
        Utilisateur utilisateur = utilisateurs.findById(utilisateurId)
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable."));
        if (!verifier(ancienMotDePasse, utilisateur.getMotDePasseHash())) {
            throw new RegleMetierException("L'ancien mot de passe est incorrect.");
        }
        utilisateur.setMotDePasseHash(hacher(nouveauMotDePasse));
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

    /**
     * Hache un mot de passe. La limite de 72 octets de BCrypt est contrôlée ici, avant l'encodeur (la saisie l'a
     * déjà vérifiée).
     */
    private String hacher(String motDePasse) {
        if (tropLong(motDePasse)) {
            throw new IllegalArgumentException("Le mot de passe est trop long ("
                    + FormulaireUtilisateur.MOT_DE_PASSE_MAX_OCTETS + " octets au plus).");
        }
        return encodeur.encode(motDePasse);
    }

    /**
     * Compare un mot de passe saisi à un haché. Au-delà de 72 octets, l'encodeur refuse le mot de passe par une
     * exception ; or aucun haché n'a pu être fait d'un tel mot de passe (limite contrôlée à la saisie) : il
     * est donc simplement faux, comme n'importe quel mot de passe erroné.
     */
    private boolean verifier(String motDePasse, String hache) {
        if (tropLong(motDePasse)) {
            return false;
        }
        return encodeur.matches(motDePasse, hache);
    }

    private static boolean tropLong(String motDePasse) {
        return motDePasse.getBytes(StandardCharsets.UTF_8).length > FormulaireUtilisateur.MOT_DE_PASSE_MAX_OCTETS;
    }

    private static void exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }

    private static String videEnNull(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.trim();
    }
}
