package j2e_assurance.service.contrat;

import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.contrat.ContratRepository;
import j2e_assurance.repository.typeassurance.GarantieRepository;
import j2e_assurance.repository.typeassurance.TypeAssuranceRepository;
import j2e_assurance.service.paiement.EcheancierService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Règles métier des contrats. Chaque écriture tient dans une seule transaction, ouverte par un
 * {@link TransactionTemplate}, y compris les effets sur les paiements (échéances à l'activation, annulation des
 * impayés à la résiliation, par {@link EcheancierService} dans la même transaction). Le modèle par rappel plutôt
 * que {@code @Transactional} : une création dont le numéro est pris au même moment est rejouée dans une nouvelle
 * transaction, et un renouvellement refusé par la base relit le renouvellement gagnant après l'annulation. Toute
 * action sur un contrat existant verrouille sa ligne avant de lire son statut (voir {@link #exigerContrat}).
 * Erreurs : {@link RegleMetierException} pour tout refus à montrer à l'utilisateur (saisie refusée, règle de statut
 * du contrat, contrat modifié entre-temps avec le message {@link #MESSAGE_CONFLIT}), dont
 * {@link ContratIntrouvableException} quand le contrat n'existe pas (404).
 */
@Service
public class ContratService {

    /** Message montré quand un autre utilisateur a modifié le contrat entre-temps. */
    public static final String MESSAGE_CONFLIT =
            "Ce contrat a été modifié entre-temps par un autre utilisateur : rechargez la page et recommencez.";

    private static final SecureRandom HASARD = new SecureRandom();
    /** Nombre d'essais d'une création quand le numéro tiré est pris au même moment par une autre. */
    static final int ESSAIS_NUMERO = 3;

    private final ContratRepository contrats;
    private final TypeAssuranceRepository types;
    private final GarantieRepository garanties;
    private final EcheancierService echeancier;
    private final TransactionTemplate transaction;

    @PersistenceContext
    private EntityManager em;

    /**
     * @param contrats     accès aux contrats
     * @param types        accès aux types d'assurance
     * @param garanties    accès aux garanties
     * @param echeancier   génération et annulation des échéances, dans la transaction du contrat
     * @param gestionnaire gestionnaire de transactions de l'application
     */
    public ContratService(ContratRepository contrats, TypeAssuranceRepository types, GarantieRepository garanties,
                          EcheancierService echeancier, PlatformTransactionManager gestionnaire) {
        this.contrats = contrats;
        this.types = types;
        this.garanties = garanties;
        this.echeancier = echeancier;
        this.transaction = new TransactionTemplate(gestionnaire);
    }

    // ----- Lectures -----

    /**
     * Recherche multicritère ; chaque critère null ou vide est ignoré.
     *
     * @param terme    morceau du numéro, du nom ou du prénom du client
     * @param statut   statut exact
     * @param typeId   identifiant du type d'assurance
     * @param clientId identifiant du client
     * @return les contrats trouvés, les plus récents d'abord
     */
    @Transactional(readOnly = true)
    public List<Contrat> rechercher(String terme, StatutContrat statut, Long typeId, Long clientId) {
        return contrats.rechercher(terme, statut, typeId, clientId);
    }

    /**
     * @param id identifiant du contrat
     * @return le contrat avec client, type et garanties, ou vide
     */
    @Transactional(readOnly = true)
    public Optional<Contrat> detail(Long id) {
        return contrats.trouverDetail(id);
    }

    /**
     * @param id       identifiant du contrat
     * @param clientId client connecté
     * @return le contrat s'il appartient à ce client, sinon vide
     */
    @Transactional(readOnly = true)
    public Optional<Contrat> detailPourClient(Long id, Long clientId) {
        return contrats.trouverDetailPourClient(id, clientId);
    }

    /**
     * @param clientId client connecté
     * @return ses contrats
     */
    @Transactional(readOnly = true)
    public List<Contrat> contratsDuClient(Long clientId) {
        return contrats.trouverParClient(clientId);
    }

    /**
     * @param contratId identifiant d'un contrat
     * @return le contrat qui le renouvelle, ou vide
     */
    @Transactional(readOnly = true)
    public Optional<Contrat> renouvellementDe(Long contratId) {
        return contrats.trouverRenouvellement(contratId);
    }

    /**
     * @param contrat contrat chargé par {@link #detail(Long)}
     * @return les garanties de son type qu'il n'a pas encore, triées par nom
     */
    public List<Garantie> garantiesDisponibles(Contrat contrat) {
        return contrat.getTypeAssurance().getGaranties().stream()
                .filter(g -> !contrat.getGaranties().contains(g))
                .sorted(Comparator.comparing(Garantie::getNom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** @return les clients actifs, pour le formulaire de création */
    @Transactional(readOnly = true)
    public List<Utilisateur> clientsActifs() {
        return contrats.clientsActifs();
    }

    /** @return les types actifs avec leurs garanties, pour le formulaire de création */
    @Transactional(readOnly = true)
    public List<TypeAssurance> typesActifs() {
        return types.trouverActifs();
    }

    /** @return tous les types, pour le filtre de la liste */
    @Transactional(readOnly = true)
    public List<TypeAssurance> tousLesTypes() {
        return types.trouverTousTries();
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
     * @throws RegleMetierException si le client ou le type est invalide, si le type ne propose
     *                              aucune garantie ou si aucune garantie n'est choisie
     */
    public Contrat creer(Long clientId, Long typeId, LocalDate debut, LocalDate fin,
                         BigDecimal prime, Collection<Long> garantieIds) {
        return avecNouvelEssaiSiNumeroPris(() -> ecrire(() -> {
            Utilisateur client = contrats.trouverClientActif(clientId).orElseThrow(() ->
                    new RegleMetierException("Le client choisi n'existe pas ou n'est pas un client actif."));
            TypeAssurance type = typeId == null ? null : types.findById(typeId).orElse(null);
            if (type == null || !type.isActif()) {
                throw new RegleMetierException("Le type d'assurance choisi n'existe pas ou n'est plus proposé.");
            }
            if (type.getGaranties().isEmpty()) {
                throw new RegleMetierException("Le type « " + type.getNom() + " » ne propose aucune garantie :"
                        + " ajoutez-lui une garantie avant de créer un contrat.");
            }
            if (garantieIds == null || garantieIds.isEmpty()) {
                throw new RegleMetierException("Choisissez au moins une garantie.");
            }
            Contrat contrat = new Contrat(genererNumero(), debut, fin, prime, client, type);
            for (Long garantieId : garantieIds) {
                contrat.ajouterGarantie(exigerGarantie(garantieId));
            }
            contrats.save(contrat);
            return contrat;
        }));
    }

    /**
     * Modifie dates et prime d'un contrat EN_ATTENTE.
     *
     * @param id      identifiant du contrat
     * @param version version lue par le formulaire (null : pas de contrôle)
     * @param debut   nouvelle date de début
     * @param fin     nouvelle date de fin
     * @param prime   nouvelle prime annuelle
     * @return le contrat modifié
     */
    public Contrat modifier(Long id, Long version, LocalDate debut, LocalDate fin, BigDecimal prime) {
        return agir(id, version, c -> c.modifier(debut, fin, prime));
    }

    /**
     * Active un contrat EN_ATTENTE et génère ses échéances (une par mois couvert, 12 pour un an)
     * dans la même transaction.
     *
     * @param id      identifiant du contrat
     * @param version version lue par le formulaire (null : pas de contrôle)
     * @return le contrat activé
     */
    public Contrat activer(Long id, Long version) {
        return agir(id, version, c -> {
            c.activer();
            echeancier.genererEcheances(c);
        });
    }

    /**
     * @param id      identifiant du contrat
     * @param version version lue par le formulaire (null : pas de contrôle)
     * @return le contrat suspendu
     */
    public Contrat suspendre(Long id, Long version) {
        return agir(id, version, Contrat::suspendre);
    }

    /**
     * @param id      identifiant du contrat
     * @param version version lue par le formulaire (null : pas de contrôle)
     * @return le contrat repris (SUSPENDU vers ACTIF)
     */
    public Contrat reprendre(Long id, Long version) {
        return agir(id, version, Contrat::reprendre);
    }

    /**
     * Résilie un contrat et annule ses paiements non payés dans la même transaction. Un contrat
     * encore en attente n'a pas d'échéance (elles naissent à l'activation) : rien n'est annulé.
     * S'il s'agissait d'un renouvellement, l'ancien contrat peut de nouveau être renouvelé.
     *
     * @param id      identifiant du contrat
     * @param version version lue par le formulaire (null : pas de contrôle)
     * @return le contrat résilié
     */
    public Contrat resilier(Long id, Long version) {
        return agir(id, version, c -> {
            c.resilier();
            echeancier.annulerNonPayes(c.getId());
        });
    }

    /**
     * Fait expirer un contrat ACTIF dont la date de fin est passée.
     *
     * @param id         identifiant du contrat
     * @param version    version lue par le formulaire (null : pas de contrôle)
     * @param aujourdhui date du jour
     * @return le contrat expiré
     */
    public Contrat expirer(Long id, Long version, LocalDate aujourdhui) {
        return agir(id, version, c -> c.expirer(aujourdhui));
    }

    /**
     * Associe une garantie du type au contrat.
     *
     * @param id         identifiant du contrat
     * @param version    version lue par le formulaire (null : pas de contrôle)
     * @param garantieId garantie à ajouter
     * @return le contrat modifié
     */
    public Contrat ajouterGarantie(Long id, Long version, Long garantieId) {
        return agir(id, version, c -> c.ajouterGarantie(exigerGarantie(garantieId)));
    }

    /**
     * Retire une garantie du contrat.
     *
     * @param id         identifiant du contrat
     * @param version    version lue par le formulaire (null : pas de contrôle)
     * @param garantieId garantie à retirer
     * @return le contrat modifié
     */
    public Contrat retirerGarantie(Long id, Long version, Long garantieId) {
        return agir(id, version, c -> c.retirerGarantie(exigerGarantie(garantieId)));
    }

    /**
     * Renouvelle un contrat ACTIF ou EXPIRE : nouveau contrat EN_ATTENTE lié, mêmes type et
     * garanties. Un contrat ne se renouvelle qu'une fois, sauf si ce renouvellement a été résilié
     * avant son activation (il est alors détaché, voir {@link Contrat#resilier()}). Deux renouvellements simultanés
     * passent tous deux le premier contrôle ; le second bute alors sur la contrainte d'unicité de
     * {@code contrat_precedent_id}, et ce refus est rendu comme le premier (même message), après
     * relecture du renouvellement gagnant, une fois la transaction refusée annulée.
     *
     * @param id      identifiant du contrat à renouveler
     * @param version version lue par le formulaire (null : pas de contrôle)
     * @param debut   date de début du nouveau contrat
     * @param fin     date de fin du nouveau contrat
     * @param prime   prime annuelle du nouveau contrat
     * @return le nouveau contrat
     */
    public Contrat renouveler(Long id, Long version, LocalDate debut, LocalDate fin, BigDecimal prime) {
        try {
            return ecrire(() -> {
                Contrat actuel = exigerContrat(id, version);
                contrats.trouverRenouvellement(id).ifPresent(r -> {
                    throw dejaRenouvele(r, null);
                });
                Contrat nouveau = actuel.renouveler(genererNumero(), debut, fin, prime);
                contrats.save(nouveau);
                return nouveau;
            });
        } catch (PersistenceException | DataAccessException e) {
            Optional<Contrat> suite = contrats.trouverRenouvellement(id);
            if (suite.isEmpty()) {
                throw e;
            }
            throw dejaRenouvele(suite.get(), e);
        }
    }

    private static RegleMetierException dejaRenouvele(Contrat suite, Exception cause) {
        return new RegleMetierException("Ce contrat a déjà été renouvelé par le contrat " + suite.getNumero() + ".",
                cause);
    }

    // ----- Outils -----

    /**
     * Écriture dans une transaction. Le flush avant la validation fait apparaître ici les refus de la base ; un
     * conflit de version (levé par JPA ou traduit par Spring) devient le message {@link #MESSAGE_CONFLIT}. Les
     * règles de l'entité {@link Contrat} (transition de statut interdite, dates incohérentes, dernière garantie)
     * deviennent des {@link RegleMetierException} au même message. Les autres erreurs de la base remontent telles
     * quelles, après annulation de la transaction.
     */
    private <R> R ecrire(Supplier<R> ecriture) {
        try {
            return transaction.execute(statut -> {
                R resultat = ecriture.get();
                contrats.flush();
                return resultat;
            });
        } catch (OptimisticLockException | OptimisticLockingFailureException e) {
            throw new RegleMetierException(MESSAGE_CONFLIT, e);
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new RegleMetierException(e.getMessage(), e);
        }
    }

    private Contrat agir(Long id, Long version, Consumer<Contrat> action) {
        return ecrire(() -> {
            Contrat contrat = exigerContrat(id, version);
            action.accept(contrat);
            return contrat;
        });
    }

    /**
     * Contrat à modifier, verrouillé avant d'être lu : la ligne est prise ({@code PESSIMISTIC_WRITE}) jusqu'à la fin
     * de la transaction, puis le contrat est lu avec ses garanties. Le statut sur lequel l'action décide est donc
     * celui validé en base : deux actions simultanées sur le même contrat passent l'une après l'autre, et la seconde
     * voit le résultat de la première (refus métier ordinaire, renouvellement déjà fait). Un contrat déjà présent et
     * périmé dans le contexte de persistance est refusé par le verrou optimiste ({@link #MESSAGE_CONFLIT}).
     */
    private Contrat exigerContrat(Long id, Long version) {
        Contrat verrouille = id == null ? null : em.find(Contrat.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (verrouille == null) {
            throw new ContratIntrouvableException(id);
        }
        Contrat contrat = contrats.trouverDetail(id).orElseThrow(() -> new ContratIntrouvableException(id));
        if (version != null && version != contrat.getVersion()) {
            throw new RegleMetierException(MESSAGE_CONFLIT);
        }
        return contrat;
    }

    private Garantie exigerGarantie(Long garantieId) {
        Garantie garantie = garantieId == null ? null : garanties.findById(garantieId).orElse(null);
        if (garantie == null) {
            throw new RegleMetierException("Garantie introuvable : " + garantieId + ".");
        }
        return garantie;
    }

    /** Numéro CTR-AAAA-NNNNNN, tiré jusqu'à en trouver un libre (contrainte UNIQUE en dernier recours). */
    private String genererNumero() {
        int annee = LocalDate.now().getYear();
        for (int essai = 0; essai < 20; essai++) {
            String numero = String.format("CTR-%d-%06d", annee, HASARD.nextInt(1_000_000));
            if (!contrats.numeroExiste(numero)) {
                return numero;
            }
        }
        throw new RegleMetierException("Impossible de générer un numéro de contrat libre, réessayez.");
    }

    /**
     * Rejoue une création quand une création simultanée a pris le même numéro entre la vérification
     * et l'écriture (contrainte UNIQUE sur {@code numero}) : chaque essai ouvre une nouvelle transaction
     * et tire un nouveau numéro. L'erreur arrive brute de JPA ou traduite par Spring.
     */
    static <T> T avecNouvelEssaiSiNumeroPris(Supplier<T> creation) {
        for (int essai = 1; ; essai++) {
            try {
                return creation.get();
            } catch (PersistenceException | DataAccessException e) {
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
}
