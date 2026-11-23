package j2e_assurance.service.utilisateur;

import j2e_assurance.dto.utilisateur.FormulaireUtilisateur;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.utilisateur.RoleRepository;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.AuthService;
import jakarta.persistence.PersistenceException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion des utilisateurs : profil personnel, administration des comptes (informations, rôle, état)
 * avec ses garde-fous, consultation des clients par l'agent et compteurs des tableaux de bord.
 */
@Service
public class UtilisateurService {

    private static final String ADMIN = UtilisateurConnecte.ADMIN;
    private static final String AGENT = UtilisateurConnecte.AGENT;
    private static final String CLIENT = UtilisateurConnecte.CLIENT;

    private final UtilisateurRepository utilisateurs;
    private final RoleRepository roles;

    /**
     * @param utilisateurs dépôt des utilisateurs
     * @param roles        dépôt des rôles
     */
    public UtilisateurService(UtilisateurRepository utilisateurs, RoleRepository roles) {
        this.utilisateurs = utilisateurs;
        this.roles = roles;
    }

    /**
     * Utilisateur par son identifiant, avec son rôle chargé.
     *
     * @param id identifiant
     * @return l'utilisateur, ou {@code null} s'il n'existe pas
     */
    @Transactional(readOnly = true)
    public Utilisateur trouver(Long id) {
        return lireParId(id);
    }

    /**
     * Client par son identifiant (consultation par l'agent).
     *
     * @param id identifiant
     * @return le client, ou {@code null} s'il n'existe pas ou n'a pas le rôle CLIENT
     */
    @Transactional(readOnly = true)
    public Utilisateur trouverClient(Long id) {
        Utilisateur utilisateur = lireParId(id);
        return utilisateur != null && CLIENT.equals(utilisateur.getRole().getLibelle()) ? utilisateur : null;
    }

    /**
     * Recherche des utilisateurs par texte (nom, prénom, email) et par rôle.
     *
     * @param texte   texte cherché, ou {@code null}
     * @param libelle libellé du rôle, ou {@code null}
     * @return les utilisateurs correspondants
     */
    @Transactional(readOnly = true)
    public List<Utilisateur> rechercher(String texte, String libelle) {
        return utilisateurs.rechercher(texte, libelle);
    }

    /**
     * Modifie les informations personnelles (nom, prénom, email, téléphone, adresse), jamais le rôle
     * ni l'état. La saisie a été validée par le contrôleur.
     *
     * @param id     utilisateur modifié
     * @param saisie informations validées
     * @return l'utilisateur modifié
     * @throws EmailDejaUtiliseException si l'email est porté par un autre compte
     * @throws RegleMetierException      si l'utilisateur n'existe pas
     */
    @Transactional
    public Utilisateur modifierInformations(Long id, FormulaireUtilisateur saisie) {
        Utilisateur utilisateur = exister(lireParId(id));
        if (utilisateurs.emailPrisParUnAutre(saisie.getEmail(), id)) {
            throw new EmailDejaUtiliseException("Cette adresse email est déjà utilisée.");
        }
        utilisateur.setNom(saisie.getNom());
        utilisateur.setPrenom(saisie.getPrenom());
        utilisateur.setEmail(saisie.getEmail());
        utilisateur.setNumero(saisie.getTelephone());
        utilisateur.setAdresse(saisie.getAdresse());
        try {
            return utilisateurs.saveAndFlush(utilisateur);
        } catch (PersistenceException | DataAccessException e) {
            if (AuthService.estViolationUnicite(e)) {
                throw new EmailDejaUtiliseException("Cette adresse email est déjà utilisée.");
            }
            throw e;
        }
    }

    /**
     * Change le rôle d'un utilisateur (administrateur).
     *
     * @param adminId identifiant de l'administrateur connecté
     * @param cibleId utilisateur modifié
     * @param roleId  nouveau rôle
     * @throws RegleMetierException si un garde-fou refuse le changement
     */
    @Transactional
    public void changerRole(Long adminId, Long cibleId, Long roleId) {
        Utilisateur cible = exister(lireParId(cibleId));
        Role role = roles.findById(roleId).orElseThrow(() -> new RegleMetierException("Ce rôle n'existe pas."));
        verifierChangementRole(adminId, cible, role.getLibelle(), compterAdminsActifsSousVerrou());
        cible.setRole(role);
    }

    /**
     * Active ou désactive un compte (administrateur). Aucune suppression physique.
     *
     * @param adminId identifiant de l'administrateur connecté
     * @param cibleId utilisateur modifié
     * @param actif   nouvel état
     * @throws RegleMetierException si un garde-fou refuse le changement
     */
    @Transactional
    public void changerEtat(Long adminId, Long cibleId, boolean actif) {
        Utilisateur cible = exister(lireParId(cibleId));
        verifierChangementEtat(adminId, cible, actif, compterAdminsActifsSousVerrou());
        if (actif) {
            cible.activer();
        } else {
            cible.desactiver();
        }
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
        if (estAdminActif(cible) && !ADMIN.equals(nouveauRole) && adminsActifs <= 1) {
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
    @Transactional(readOnly = true)
    public Map<String, Long> compteursAdmin() {
        Map<String, Long> compteurs = new LinkedHashMap<>();
        compteurs.put("Clients", utilisateurs.compterParRole(CLIENT, false));
        compteurs.put("Agents", utilisateurs.compterParRole(AGENT, false));
        compteurs.put("Administrateurs", utilisateurs.compterParRole(ADMIN, false));
        compteurs.put("Comptes désactivés", utilisateurs.compterInactifs());
        compteurs.put("Rôles", roles.count());
        return compteurs;
    }

    /**
     * Compteurs du tableau de bord agent.
     *
     * @return libellé du compteur vers sa valeur, dans l'ordre d'affichage
     */
    @Transactional(readOnly = true)
    public Map<String, Long> compteursAgent() {
        Map<String, Long> compteurs = new LinkedHashMap<>();
        compteurs.put("Clients", utilisateurs.compterParRole(CLIENT, false));
        compteurs.put("Clients actifs", utilisateurs.compterParRole(CLIENT, true));
        compteurs.put("Nouveaux clients ce mois-ci", utilisateurs.compterInscritsDepuis(CLIENT,
                LocalDate.now().withDayOfMonth(1).atStartOfDay()));
        return compteurs;
    }

    private Utilisateur lireParId(Long id) {
        return id == null ? null : utilisateurs.findById(id).orElse(null);
    }

    private static boolean estAdminActif(Utilisateur utilisateur) {
        return utilisateur.isActif() && ADMIN.equals(utilisateur.getRole().getLibelle());
    }

    private static Utilisateur exister(Utilisateur utilisateur) {
        if (utilisateur == null) {
            throw new RegleMetierException("Cet utilisateur n'existe pas.");
        }
        return utilisateur;
    }

    /**
     * Compte les administrateurs actifs après avoir verrouillé le rôle ADMIN : deux changements croisés
     * (rôle ou état) attendent l'un l'autre, le second compte donc après l'écriture du premier.
     */
    private long compterAdminsActifsSousVerrou() {
        roles.verrouillerParLibelle(ADMIN);
        return utilisateurs.compterParRole(ADMIN, true);
    }
}
