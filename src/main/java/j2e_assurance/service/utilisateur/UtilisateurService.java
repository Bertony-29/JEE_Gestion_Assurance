package j2e_assurance.service.utilisateur;

import j2e_assurance.dao.utilisateur.RoleDAO;
import j2e_assurance.dao.utilisateur.UtilisateurDAO;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.JPAUtil;
import j2e_assurance.util.SessionUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.PersistenceException;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Gestion des utilisateurs : profil personnel, administration des comptes (informations, rôle, état)
 * avec ses garde-fous, consultation des clients par l'agent et compteurs des tableaux de bord.
 */
public class UtilisateurService {

    /**
     * Utilisateur par son identifiant, avec son rôle chargé.
     *
     * @param id identifiant
     * @return l'utilisateur, ou {@code null} s'il n'existe pas
     */
    public Utilisateur trouver(Long id) {
        if (id == null) {
            return null;
        }
        return lire(em -> {
            Utilisateur utilisateur = new UtilisateurDAO(em).trouver(id);
            if (utilisateur != null) {
                utilisateur.getRole().getLibelle();
            }
            return utilisateur;
        });
    }

    /**
     * Client par son identifiant (consultation par l'agent).
     *
     * @param id identifiant
     * @return le client, ou {@code null} s'il n'existe pas ou n'a pas le rôle CLIENT
     */
    public Utilisateur trouverClient(Long id) {
        Utilisateur utilisateur = trouver(id);
        return utilisateur != null && SessionUtil.CLIENT.equals(utilisateur.getRole().getLibelle())
                ? utilisateur : null;
    }

    /**
     * Recherche des utilisateurs par texte (nom, prénom, email) et par rôle.
     *
     * @param texte   texte cherché, ou {@code null}
     * @param libelle libellé du rôle, ou {@code null}
     * @return les utilisateurs correspondants
     */
    public List<Utilisateur> rechercher(String texte, String libelle) {
        return lire(em -> new UtilisateurDAO(em).rechercher(texte, libelle));
    }

    /**
     * Modifie les informations personnelles (nom, prénom, email, téléphone, adresse), jamais le rôle
     * ni l'état. La saisie a été validée par la servlet.
     *
     * @param id     utilisateur modifié
     * @param saisie informations validées
     * @return l'utilisateur modifié
     * @throws EmailDejaUtiliseException si l'email est porté par un autre compte
     * @throws RegleMetierException      si l'utilisateur n'existe pas
     */
    public Utilisateur modifierInformations(Long id, SaisieUtilisateur saisie) {
        return ecrire(em -> {
            UtilisateurDAO dao = new UtilisateurDAO(em);
            Utilisateur utilisateur = exister(dao.trouver(id));
            if (dao.emailPrisParUnAutre(saisie.getEmail(), id)) {
                throw new EmailDejaUtiliseException("Cette adresse email est déjà utilisée.");
            }
            utilisateur.setNom(saisie.getNom());
            utilisateur.setPrenom(saisie.getPrenom());
            utilisateur.setEmail(saisie.getEmail());
            utilisateur.setNumero(saisie.getTelephone());
            utilisateur.setAdresse(saisie.getAdresse());
            utilisateur.getRole().getLibelle();
            return utilisateur;
        });
    }

    /**
     * Change le rôle d'un utilisateur (administrateur).
     *
     * @param adminId identifiant de l'administrateur connecté
     * @param cibleId utilisateur modifié
     * @param roleId  nouveau rôle
     * @throws RegleMetierException si un garde-fou refuse le changement
     */
    public void changerRole(Long adminId, Long cibleId, Long roleId) {
        ecrire(em -> {
            UtilisateurDAO dao = new UtilisateurDAO(em);
            Utilisateur cible = exister(dao.trouver(cibleId));
            Role role = new RoleDAO(em).trouver(roleId);
            if (role == null) {
                throw new RegleMetierException("Ce rôle n'existe pas.");
            }
            verifierChangementRole(adminId, cible, role.getLibelle(), compterAdminsActifsSousVerrou(em, dao));
            cible.setRole(role);
            return cible;
        });
    }

    /**
     * Active ou désactive un compte (administrateur). Aucune suppression physique.
     *
     * @param adminId identifiant de l'administrateur connecté
     * @param cibleId utilisateur modifié
     * @param actif   nouvel état
     * @throws RegleMetierException si un garde-fou refuse le changement
     */
    public void changerEtat(Long adminId, Long cibleId, boolean actif) {
        ecrire(em -> {
            UtilisateurDAO dao = new UtilisateurDAO(em);
            Utilisateur cible = exister(dao.trouver(cibleId));
            verifierChangementEtat(adminId, cible, actif, compterAdminsActifsSousVerrou(em, dao));
            if (actif) {
                cible.activer();
            } else {
                cible.desactiver();
            }
            return cible;
        });
    }

    /**
     * Garde-fou du changement de rôle : un administrateur ne change pas son propre rôle, et le dernier
     * administrateur actif garde le rôle ADMIN.
     *
     * @param adminId      administrateur connecté
     * @param cible        utilisateur modifié
     * @param nouveauRole  libellé du rôle demandé
     * @param adminsActifs nombre actuel d'administrateurs actifs
     * @throws RegleMetierException si le changement est refusé
     */
    public static void verifierChangementRole(Long adminId, Utilisateur cible, String nouveauRole, long adminsActifs) {
        if (cible.getId() != null && cible.getId().equals(adminId)) {
            throw new RegleMetierException("Vous ne pouvez pas changer votre propre rôle.");
        }
        if (estAdminActif(cible) && !SessionUtil.ADMIN.equals(nouveauRole) && adminsActifs <= 1) {
            throw new RegleMetierException("Impossible de retirer le dernier administrateur actif.");
        }
    }

    /**
     * Garde-fou du changement d'état : un administrateur ne se désactive pas lui-même, et le dernier
     * administrateur actif reste actif.
     *
     * @param adminId      administrateur connecté
     * @param cible        utilisateur modifié
     * @param actif        état demandé
     * @param adminsActifs nombre actuel d'administrateurs actifs
     * @throws RegleMetierException si le changement est refusé
     */
    public static void verifierChangementEtat(Long adminId, Utilisateur cible, boolean actif, long adminsActifs) {
        if (actif) {
            return;
        }
        if (cible.getId() != null && cible.getId().equals(adminId)) {
            throw new RegleMetierException("Vous ne pouvez pas désactiver votre propre compte.");
        }
        if (estAdminActif(cible) && adminsActifs <= 1) {
            throw new RegleMetierException("Impossible de désactiver le dernier administrateur actif.");
        }
    }

    /**
     * Compteurs du tableau de bord administrateur.
     *
     * @return libellé du compteur vers sa valeur, dans l'ordre d'affichage
     */
    public Map<String, Long> compteursAdmin() {
        return lire(em -> {
            UtilisateurDAO dao = new UtilisateurDAO(em);
            Map<String, Long> compteurs = new LinkedHashMap<>();
            compteurs.put("Clients", dao.compterParRole(SessionUtil.CLIENT, false));
            compteurs.put("Agents", dao.compterParRole(SessionUtil.AGENT, false));
            compteurs.put("Administrateurs", dao.compterParRole(SessionUtil.ADMIN, false));
            compteurs.put("Comptes désactivés", dao.compterInactifs());
            compteurs.put("Rôles", (long) new RoleDAO(em).trouverTous().size());
            return compteurs;
        });
    }

    /**
     * Compteurs du tableau de bord agent.
     *
     * @return libellé du compteur vers sa valeur, dans l'ordre d'affichage
     */
    public Map<String, Long> compteursAgent() {
        return lire(em -> {
            UtilisateurDAO dao = new UtilisateurDAO(em);
            Map<String, Long> compteurs = new LinkedHashMap<>();
            compteurs.put("Clients", dao.compterParRole(SessionUtil.CLIENT, false));
            compteurs.put("Clients actifs", dao.compterParRole(SessionUtil.CLIENT, true));
            compteurs.put("Nouveaux clients ce mois-ci", dao.compterInscritsDepuis(SessionUtil.CLIENT,
                    LocalDate.now().withDayOfMonth(1).atStartOfDay()));
            return compteurs;
        });
    }

    private static boolean estAdminActif(Utilisateur utilisateur) {
        return utilisateur.isActif() && SessionUtil.ADMIN.equals(utilisateur.getRole().getLibelle());
    }

    private static Utilisateur exister(Utilisateur utilisateur) {
        if (utilisateur == null) {
            throw new RegleMetierException("Cet utilisateur n'existe pas.");
        }
        return utilisateur;
    }

    private static <R> R lire(Function<EntityManager, R> lecture) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            return lecture.apply(em);
        } finally {
            em.close();
        }
    }

    /**
     * Compte les administrateurs actifs après avoir verrouillé le rôle ADMIN : deux changements croisés
     * (rôle ou état) attendent l'un l'autre, le second compte donc après l'écriture du premier.
     */
    private static long compterAdminsActifsSousVerrou(EntityManager em, UtilisateurDAO dao) {
        new RoleDAO(em).verrouillerParLibelle(SessionUtil.ADMIN);
        return dao.compterParRole(SessionUtil.ADMIN, true);
    }

    private static <R> R ecrire(Function<EntityManager, R> ecriture) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            R resultat = ecriture.apply(em);
            transaction.commit();
            return resultat;
        } catch (PersistenceException e) {
            annuler(transaction);
            if (AuthService.estViolationUnicite(e)) {
                throw new EmailDejaUtiliseException("Cette adresse email est déjà utilisée.");
            }
            throw e;
        } catch (RuntimeException e) {
            annuler(transaction);
            throw e;
        } finally {
            em.close();
        }
    }

    private static void annuler(EntityTransaction transaction) {
        if (transaction.isActive()) {
            transaction.rollback();
        }
    }
}
