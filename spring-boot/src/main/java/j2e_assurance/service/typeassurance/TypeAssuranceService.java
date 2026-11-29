package j2e_assurance.service.typeassurance;

import j2e_assurance.dto.typeassurance.FormulaireGarantie;
import j2e_assurance.dto.typeassurance.FormulaireTypeAssurance;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.repository.typeassurance.GarantieRepository;
import j2e_assurance.repository.typeassurance.TypeAssuranceRepository;
import jakarta.persistence.PersistenceException;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Règles métier des types d'assurance et des garanties : unicité des noms et des codes,
 * association type et garanties, activation, suppression refusée quand la donnée est utilisée.
 * Chaque écriture tient dans une transaction.
 *
 * <p>Les écritures qui attrapent un refus de la base (nom ou code déjà pris, clé étrangère) passent par un
 * {@link TransactionTemplate} plutôt que par {@code @Transactional} : une violation de contrainte lors du
 * {@code flush} marque la transaction « à annuler », et la rattraper dans la méthode elle-même ferait échouer le
 * {@code commit}. Ici la transaction est annulée avant que l'erreur n'atteigne le {@code catch}.</p>
 */
@Service
public class TypeAssuranceService {

    /** État SQL PostgreSQL d'une violation de clé étrangère (clé ON DELETE NO ACTION). */
    static final String VIOLATION_CLE_ETRANGERE = "23503";
    /** État SQL PostgreSQL d'une suppression refusée par une clé ON DELETE RESTRICT (type_assurance_garanties). */
    static final String VIOLATION_RESTRICT = "23001";
    /** État SQL PostgreSQL d'une violation d'unicité. */
    static final String VIOLATION_UNICITE = "23505";

    /** Issue d'une demande de suppression. */
    public enum Suppression {
        /** La donnée a été supprimée. */
        SUPPRIMEE,
        /** Aucune donnée ne porte cet identifiant. */
        INTROUVABLE,
        /** La donnée est utilisée (contrat, type d'assurance) : rien n'a été supprimé. */
        UTILISEE
    }

    private final TypeAssuranceRepository types;
    private final GarantieRepository garanties;
    private final TransactionTemplate transaction;

    /**
     * @param types      accès aux types d'assurance
     * @param garanties  accès aux garanties
     * @param gestionnaire gestionnaire de transactions de l'application
     */
    public TypeAssuranceService(TypeAssuranceRepository types, GarantieRepository garanties,
                                PlatformTransactionManager gestionnaire) {
        this.types = types;
        this.garanties = garanties;
        this.transaction = new TransactionTemplate(gestionnaire);
    }

    /** @return tous les types, actifs ou non, triés par nom */
    @Transactional(readOnly = true)
    public List<TypeAssurance> listerTypes() {
        return types.trouverTousTries();
    }

    /**
     * @param id identifiant du type
     * @return le type avec ses garanties, ou null s'il n'existe pas
     */
    @Transactional(readOnly = true)
    public TypeAssurance trouverType(Long id) {
        return types.findById(id).orElse(null);
    }

    /** @return toutes les garanties triées par nom */
    @Transactional(readOnly = true)
    public List<Garantie> listerGaranties() {
        return garanties.trouverToutesTriees();
    }

    /**
     * @param id identifiant de la garantie
     * @return la garantie, ou null si elle n'existe pas
     */
    @Transactional(readOnly = true)
    public Garantie trouverGarantie(Long id) {
        return garanties.findById(id).orElse(null);
    }

    /**
     * Crée ou modifie un type à partir d'un formulaire déjà validé par {@link FormulaireTypeAssurance#valider()}.
     * Contrôle l'unicité du nom et du code, l'existence des garanties cochées et refuse de retirer une garantie
     * encore couverte par un contrat de ce type ; en cas d'erreur, rien n'est écrit.
     *
     * @param id identifiant du type modifié, ou null pour une création
     * @param formulaire saisie validée
     * @param erreurs reçoit les erreurs par champ
     * @return l'identifiant du type enregistré, ou null si une erreur a été rangée dans {@code erreurs}
     */
    public Long enregistrerType(Long id, FormulaireTypeAssurance formulaire, Map<String, String> erreurs) {
        try {
            return transaction.execute(statut -> ecrireType(id, formulaire, erreurs));
        } catch (PersistenceException | DataAccessException e) {
            if (VIOLATION_UNICITE.equals(etatSql(e))) {
                erreurs.put("nom", "Un type d'assurance porte déjà ce nom ou ce code.");
                return null;
            }
            throw e;
        }
    }

    private Long ecrireType(Long id, FormulaireTypeAssurance formulaire, Map<String, String> erreurs) {
        String nom = formulaire.nomNettoye();
        String code = formulaire.codeNettoye();
        if (types.nomPrisParUnAutre(nom, id)) {
            erreurs.put("nom", "Un type d'assurance porte déjà ce nom.");
        }
        if (code != null && types.codePrisParUnAutre(code, id)) {
            erreurs.put("code", "Un type d'assurance porte déjà ce code.");
        }
        List<Garantie> cochees = garanties.trouverParIds(formulaire.getGarantiesCochees());
        if (cochees.size() != formulaire.getGarantiesCochees().size()) {
            erreurs.put("garanties", "Une garantie cochée n'existe plus.");
        }
        TypeAssurance type = id == null ? new TypeAssurance() : types.findById(id).orElse(null);
        if (type == null) {
            erreurs.put("id", "Ce type d'assurance n'existe plus.");
        } else if (id != null) {
            List<Long> retirees = type.getGaranties().stream()
                    .filter(g -> !cochees.contains(g)).map(Garantie::getId).toList();
            long contrats = retirees.isEmpty() ? 0 : types.compterContratsCouvrant(id, retirees);
            if (contrats > 0) {
                erreurs.put("garanties", "Impossible de retirer une garantie encore couverte par "
                        + contrats + " contrat(s) de ce type.");
            }
        }
        if (!erreurs.isEmpty()) {
            return null;
        }
        type.setNom(nom);
        type.setDescription(formulaire.descriptionNettoyee());
        type.setPrixBase(formulaire.prixValide());
        type.setCode(code);
        type.setGaranties(new HashSet<>(cochees));
        return types.saveAndFlush(type).getId();
    }

    /**
     * Active ou désactive un type (un type désactivé n'est plus proposé pour un nouveau contrat).
     *
     * @param id identifiant du type
     * @param actif nouvel état
     * @return faux si le type n'existe pas
     */
    @Transactional
    public boolean changerActivation(Long id, boolean actif) {
        TypeAssurance type = types.findById(id).orElse(null);
        if (type == null) {
            return false;
        }
        type.setActif(actif);
        return true;
    }

    /**
     * Supprime un type et ses associations aux garanties ; refusé si un contrat l'utilise.
     *
     * @param id identifiant du type
     * @return l'issue de la demande
     */
    public Suppression supprimerType(Long id) {
        try {
            return transaction.execute(statut -> {
                TypeAssurance type = types.findById(id).orElse(null);
                if (type == null) {
                    return Suppression.INTROUVABLE;
                }
                types.delete(type);
                types.flush();
                return Suppression.SUPPRIMEE;
            });
        } catch (PersistenceException | DataAccessException e) {
            return refusSiCleEtrangere(e);
        }
    }

    /**
     * Crée ou modifie une garantie à partir d'un formulaire déjà validé par {@link FormulaireGarantie#valider()}.
     *
     * @param id identifiant de la garantie modifiée, ou null pour une création
     * @param formulaire saisie validée
     * @param erreurs reçoit les erreurs par champ
     * @return l'identifiant de la garantie enregistrée, ou null si une erreur a été rangée dans {@code erreurs}
     */
    public Long enregistrerGarantie(Long id, FormulaireGarantie formulaire, Map<String, String> erreurs) {
        try {
            return transaction.execute(statut -> ecrireGarantie(id, formulaire, erreurs));
        } catch (PersistenceException | DataAccessException e) {
            if (VIOLATION_UNICITE.equals(etatSql(e))) {
                erreurs.put("nom", "Une garantie porte déjà ce nom.");
                return null;
            }
            throw e;
        }
    }

    private Long ecrireGarantie(Long id, FormulaireGarantie formulaire, Map<String, String> erreurs) {
        String nom = formulaire.nomNettoye();
        if (garanties.nomPrisParUneAutre(nom, id)) {
            erreurs.put("nom", "Une garantie porte déjà ce nom.");
        }
        Garantie garantie = id == null ? new Garantie() : garanties.findById(id).orElse(null);
        if (garantie == null) {
            erreurs.put("id", "Cette garantie n'existe plus.");
        }
        if (!erreurs.isEmpty()) {
            return null;
        }
        garantie.setNom(nom);
        garantie.setDescription(formulaire.descriptionNettoyee());
        return garanties.saveAndFlush(garantie).getId();
    }

    /**
     * Supprime une garantie ; refusé si un type d'assurance la propose ou si un contrat la couvre
     * (la base refuse par clé étrangère, le refus est traduit ici).
     *
     * @param id identifiant de la garantie
     * @return l'issue de la demande
     */
    public Suppression supprimerGarantie(Long id) {
        try {
            return transaction.execute(statut -> {
                Garantie garantie = garanties.findById(id).orElse(null);
                if (garantie == null) {
                    return Suppression.INTROUVABLE;
                }
                garanties.delete(garantie);
                garanties.flush();
                return Suppression.SUPPRIMEE;
            });
        } catch (PersistenceException | DataAccessException e) {
            return refusSiCleEtrangere(e);
        }
    }

    /**
     * Cherche l'état SQL d'une erreur de persistance dans la chaîne de ses causes.
     *
     * @param erreur erreur levée par JPA ou par Spring
     * @return l'état SQL (ex : 23503), ou null s'il n'y en a pas
     */
    static String etatSql(Throwable erreur) {
        for (Throwable cause = erreur; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getSQLState() != null) {
                return sql.getSQLState();
            }
        }
        return null;
    }

    /**
     * Vrai si l'état SQL dit que la ligne est encore utilisée : 23503 pour une clé ON DELETE NO ACTION,
     * 23001 pour une clé ON DELETE RESTRICT (garantie proposée par un type d'assurance).
     *
     * @param etat état SQL lu par {@link #etatSql(Throwable)}, ou null
     * @return vrai si la suppression est refusée parce que la ligne est utilisée
     */
    static boolean refusParCleEtrangere(String etat) {
        return VIOLATION_CLE_ETRANGERE.equals(etat) || VIOLATION_RESTRICT.equals(etat);
    }

    private static Suppression refusSiCleEtrangere(RuntimeException erreur) {
        if (refusParCleEtrangere(etatSql(erreur))) {
            return Suppression.UTILISEE;
        }
        throw erreur;
    }

}
