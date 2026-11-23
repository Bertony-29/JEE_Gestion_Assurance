package j2e_assurance.service.contrat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.RollbackException;
import j2e_assurance.dao.contrat.ContratDAO;
import j2e_assurance.dao.typeassurance.TypeAssuranceDAO;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.paiement.PaiementService;
import org.hibernate.exception.ConstraintViolationException;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Règles métier des contrats, persistées par JPA. Une instance travaille avec l'EntityManager
 * de la requête ; chaque écriture tient dans une seule transaction, y compris les effets sur
 * les paiements (échéances à l'activation, annulation des impayés à la résiliation).
 * Erreurs : {@link ContratIntrouvableException} (404), {@link IllegalArgumentException} (saisie
 * refusée), {@link IllegalStateException} (règle de statut), {@link OptimisticLockException}
 * (contrat modifié entre-temps).
 */
public class ContratService {

    /** Message montré quand un autre utilisateur a modifié le contrat entre-temps. */
    public static final String MESSAGE_CONFLIT =
            "Ce contrat a été modifié entre-temps par un autre utilisateur : rechargez la page et recommencez.";

    private static final SecureRandom HASARD = new SecureRandom();
    /** Nombre d'essais d'une création quand le numéro tiré est pris au même moment par une autre. */
    static final int ESSAIS_NUMERO = 3;

    private final EntityManager em;
    private final ContratDAO contratDAO;
    private final PaiementService paiementService = new PaiementService();

    /**
     * @param em gestionnaire d'entités de la requête, fermé par l'appelant
     */
    public ContratService(EntityManager em) {
        this.em = Objects.requireNonNull(em);
        this.contratDAO = new ContratDAO(em);
    }

    // ----- Lectures -----

    /**
     * @see ContratDAO#rechercher(String, StatutContrat, Long, Long)
     */
    public List<Contrat> rechercher(String terme, StatutContrat statut, Long typeId, Long clientId) {
        return contratDAO.rechercher(terme, statut, typeId, clientId);
    }

    /**
     * @param id identifiant du contrat
     * @return le contrat avec client, type et garanties, ou vide
     */
    public Optional<Contrat> detail(Long id) {
        return contratDAO.trouverDetail(id);
    }

    /**
     * @param id       identifiant du contrat
     * @param clientId client connecté
     * @return le contrat s'il appartient à ce client, sinon vide
     */
    public Optional<Contrat> detailPourClient(Long id, Long clientId) {
        return contratDAO.trouverDetailPourClient(id, clientId);
    }

    /**
     * @param clientId client connecté
     * @return ses contrats
     */
    public List<Contrat> contratsDuClient(Long clientId) {
        return contratDAO.trouverParClient(clientId);
    }

    /**
     * @param contratId identifiant d'un contrat
     * @return le contrat qui le renouvelle, ou vide
     */
    public Optional<Contrat> renouvellementDe(Long contratId) {
        return contratDAO.trouverRenouvellement(contratId);
    }

    /**
     * @param contrat contrat chargé
     * @return les garanties de son type qu'il n'a pas encore, triées par nom
     */
    public List<Garantie> garantiesDisponibles(Contrat contrat) {
        return contrat.getTypeAssurance().getGaranties().stream()
                .filter(g -> !contrat.getGaranties().contains(g))
                .sorted(Comparator.comparing(Garantie::getNom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** @return les clients actifs, pour le formulaire de création */
    public List<Utilisateur> clientsActifs() {
        return contratDAO.clientsActifs();
    }

    /** @return les types actifs avec leurs garanties, pour le formulaire de création */
    public List<TypeAssurance> typesActifs() {
        return new TypeAssuranceDAO(em).trouverActifs();
    }

    /** @return tous les types, pour le filtre de la liste */
    public List<TypeAssurance> tousLesTypes() {
        return em.createQuery("SELECT t FROM TypeAssurance t ORDER BY t.nom", TypeAssurance.class)
                .getResultList();
    }

    // ----- Écritures -----

    /**
     * Crée un contrat EN_ATTENTE avec un numéro unique généré.
     *
     * @param clientId    compte actif de rôle CLIENT
     * @param typeId      type d'assurance actif
     * @param debut       date de début
     * @param fin         date de fin
     * @param prime       prime annuelle
     * @param garantieIds garanties choisies parmi celles du type, au moins une
     * @return le contrat créé
     * @throws IllegalArgumentException si le client ou le type est invalide, si le type ne propose
     *                                  aucune garantie ou si aucune garantie n'est choisie
     */
    public Contrat creer(Long clientId, Long typeId, LocalDate debut, LocalDate fin,
                         BigDecimal prime, Collection<Long> garantieIds) {
        return avecNouvelEssaiSiNumeroPris(() -> dansTransaction(() -> {
            Utilisateur client = contratDAO.trouverClientActif(clientId).orElseThrow(() ->
                    new IllegalArgumentException("Le client choisi n'existe pas ou n'est pas un client actif."));
            TypeAssurance type = em.find(TypeAssurance.class, typeId);
            if (type == null || !type.isActif()) {
                throw new IllegalArgumentException("Le type d'assurance choisi n'existe pas ou n'est plus proposé.");
            }
            if (type.getGaranties().isEmpty()) {
                throw new IllegalArgumentException("Le type « " + type.getNom() + " » ne propose aucune garantie :"
                        + " ajoutez-lui une garantie avant de créer un contrat.");
            }
            if (garantieIds == null || garantieIds.isEmpty()) {
                throw new IllegalArgumentException("Choisissez au moins une garantie.");
            }
            Contrat contrat = new Contrat(genererNumero(), debut, fin, prime, client, type);
            for (Long garantieId : garantieIds) {
                contrat.ajouterGarantie(exigerGarantie(garantieId));
            }
            contratDAO.ajouter(contrat);
            return contrat;
        }));
    }

    /**
     * Modifie dates et prime d'un contrat EN_ATTENTE.
     *
     * @param version version lue par le formulaire (null : pas de contrôle)
     * @return le contrat modifié
     */
    public Contrat modifier(Long id, Long version, LocalDate debut, LocalDate fin, BigDecimal prime) {
        return agir(id, version, c -> c.modifier(debut, fin, prime));
    }

    /**
     * Active un contrat EN_ATTENTE et génère ses échéances (une par mois couvert, 12 pour un an)
     * dans la même transaction.
     *
     * @return le contrat activé
     */
    public Contrat activer(Long id, Long version) {
        return agir(id, version, c -> {
            c.activer();
            paiementService.genererEcheances(em, c);
        });
    }

    /** @return le contrat suspendu */
    public Contrat suspendre(Long id, Long version) {
        return agir(id, version, Contrat::suspendre);
    }

    /** @return le contrat repris (SUSPENDU vers ACTIF) */
    public Contrat reprendre(Long id, Long version) {
        return agir(id, version, Contrat::reprendre);
    }

    /**
     * Résilie un contrat et annule ses paiements non payés dans la même transaction. Un contrat
     * encore en attente n'a pas d'échéance (elles naissent à l'activation) : rien n'est annulé.
     * S'il s'agissait d'un renouvellement, l'ancien contrat peut de nouveau être renouvelé.
     *
     * @return le contrat résilié
     */
    public Contrat resilier(Long id, Long version) {
        return agir(id, version, c -> {
            c.resilier();
            paiementService.annulerNonPayes(em, c.getId());
        });
    }

    /**
     * Fait expirer un contrat ACTIF dont la date de fin est passée.
     *
     * @return le contrat expiré
     */
    public Contrat expirer(Long id, Long version, LocalDate aujourdhui) {
        return agir(id, version, c -> c.expirer(aujourdhui));
    }

    /**
     * Associe une garantie du type au contrat.
     *
     * @return le contrat modifié
     */
    public Contrat ajouterGarantie(Long id, Long version, Long garantieId) {
        return agir(id, version, c -> c.ajouterGarantie(exigerGarantie(garantieId)));
    }

    /**
     * Retire une garantie du contrat.
     *
     * @return le contrat modifié
     */
    public Contrat retirerGarantie(Long id, Long version, Long garantieId) {
        return agir(id, version, c -> c.retirerGarantie(exigerGarantie(garantieId)));
    }

    /**
     * Renouvelle un contrat ACTIF ou EXPIRE : nouveau contrat EN_ATTENTE lié, mêmes type et
     * garanties. Un contrat ne se renouvelle qu'une fois, sauf si ce renouvellement a été résilié
     * avant son activation (il est alors détaché, voir {@link Contrat#resilier()}). Deux renouvellements simultanés passent
     * tous deux le premier contrôle ; le second bute alors sur la contrainte d'unicité de
     * {@code contrat_precedent_id}, et ce refus est rendu comme le premier (même message).
     *
     * @return le nouveau contrat
     */
    public Contrat renouveler(Long id, Long version, LocalDate debut, LocalDate fin, BigDecimal prime) {
        try {
            return dansTransaction(() -> {
                Contrat actuel = exigerContrat(id, version);
                contratDAO.trouverRenouvellement(id).ifPresent(r -> {
                    throw dejaRenouvele(r, null);
                });
                Contrat nouveau = actuel.renouveler(genererNumero(), debut, fin, prime);
                contratDAO.ajouter(nouveau);
                return nouveau;
            });
        } catch (PersistenceException e) {
            if (e instanceof OptimisticLockException) {
                throw e;
            }
            Contrat suite = contratDAO.trouverRenouvellement(id).orElseThrow(() -> e);
            throw dejaRenouvele(suite, e);
        }
    }

    private static IllegalStateException dejaRenouvele(Contrat suite, Exception cause) {
        return new IllegalStateException("Ce contrat a déjà été renouvelé par le contrat " + suite.getNumero() + ".",
                cause);
    }

    // ----- Outils -----

    private Contrat agir(Long id, Long version, Consumer<Contrat> action) {
        return dansTransaction(() -> {
            Contrat contrat = exigerContrat(id, version);
            action.accept(contrat);
            return contrat;
        });
    }

    private Contrat exigerContrat(Long id, Long version) {
        Contrat contrat = contratDAO.trouverDetail(id).orElseThrow(() -> new ContratIntrouvableException(id));
        if (version != null && version != contrat.getVersion()) {
            throw new OptimisticLockException(MESSAGE_CONFLIT);
        }
        return contrat;
    }

    private Garantie exigerGarantie(Long garantieId) {
        Garantie garantie = garantieId == null ? null : em.find(Garantie.class, garantieId);
        if (garantie == null) {
            throw new IllegalArgumentException("Garantie introuvable : " + garantieId + ".");
        }
        return garantie;
    }

    /** Numéro CTR-AAAA-NNNNNN, tiré jusqu'à en trouver un libre (contrainte UNIQUE en dernier recours). */
    private String genererNumero() {
        int annee = LocalDate.now().getYear();
        for (int essai = 0; essai < 20; essai++) {
            String numero = String.format("CTR-%d-%06d", annee, HASARD.nextInt(1_000_000));
            if (!contratDAO.numeroExiste(numero)) {
                return numero;
            }
        }
        throw new IllegalStateException("Impossible de générer un numéro de contrat libre, réessayez.");
    }

    /**
     * Rejoue une création quand une création simultanée a pris le même numéro entre la vérification
     * et l'écriture (contrainte UNIQUE sur {@code numero}) : chaque essai tire un nouveau numéro.
     */
    static <T> T avecNouvelEssaiSiNumeroPris(Supplier<T> creation) {
        for (int essai = 1; ; essai++) {
            try {
                return creation.get();
            } catch (PersistenceException e) {
                if (essai >= ESSAIS_NUMERO || !numeroDejaPris(e)) {
                    throw e;
                }
            }
        }
    }

    /** Vrai si l'erreur vient de la contrainte d'unicité du numéro de contrat. */
    private static boolean numeroDejaPris(Throwable erreur) {
        for (Throwable t = erreur; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException violation) {
                return violation.getConstraintName() != null && violation.getConstraintName().contains("numero");
            }
        }
        return false;
    }

    private <T> T dansTransaction(Supplier<T> operation) {
        EntityTransaction transaction = em.getTransaction();
        transaction.begin();
        try {
            T resultat = operation.get();
            em.flush();
            transaction.commit();
            return resultat;
        } catch (RollbackException e) {
            em.clear();
            if (e.getCause() instanceof OptimisticLockException) {
                throw new OptimisticLockException(MESSAGE_CONFLIT, e);
            }
            throw e;
        } catch (OptimisticLockException e) {
            annuler(transaction);
            throw new OptimisticLockException(MESSAGE_CONFLIT, e);
        } catch (RuntimeException e) {
            annuler(transaction);
            throw e;
        }
    }

    /** Annule la transaction et vide le contexte : aucune modification en mémoire ne survit. */
    private void annuler(EntityTransaction transaction) {
        if (transaction.isActive()) {
            transaction.rollback();
        }
        em.clear();
    }
}
