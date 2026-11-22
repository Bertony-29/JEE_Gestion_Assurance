package j2e_assurance.service.sinistre;

import j2e_assurance.dao.sinistre.CommentaireSinistreDAO;
import j2e_assurance.dao.sinistre.PieceJustificativeDAO;
import j2e_assurance.dao.sinistre.SinistreDAO;
import j2e_assurance.dto.sinistre.SinistreForm;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.sinistre.CommentaireSinistre;
import j2e_assurance.model.sinistre.PieceJustificative;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Règles métier des sinistres : déclaration avec pièces, propriété, machine à états,
 * commentaires et indemnisation. Un {@link EntityManager} par appel, fermé à la fin ;
 * chaque écriture tient dans une seule transaction.
 */
public class SinistreService {

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final StockagePieces stockage;

    /**
     * Service avec le stockage configuré par l'environnement.
     */
    public SinistreService() {
        this(new StockagePieces());
    }

    /**
     * Service avec un stockage donné (utile aux tests).
     *
     * @param stockage stockage des pièces
     */
    public SinistreService(StockagePieces stockage) {
        this.stockage = stockage;
    }

    /**
     * @return le stockage des pièces utilisé par le service
     */
    public StockagePieces getStockage() {
        return stockage;
    }

    /**
     * Contrats actifs du client, sur lesquels il peut déclarer un sinistre.
     *
     * @param clientId client connecté
     * @return les contrats actifs
     */
    public List<Contrat> contratsDeclarables(Long clientId) {
        try (EntityManager em = JPAUtil.getEntityManager()) {
            return new SinistreDAO(em).contratsActifsDuClient(clientId);
        }
    }

    /**
     * Déclare un sinistre et enregistre ses pièces, le tout dans une seule transaction.
     * Les pièces doivent avoir été contrôlées par {@link ControlePieces#verifierLot}.
     * En cas d'échec, aucun fichier ni aucune ligne ne reste.
     *
     * @param clientId client connecté
     * @param form formulaire déjà validé par {@link SinistreForm#valider()}
     * @param pieces pièces contrôlées (au plus {@link ControlePieces#MAX_PIECES})
     * @return le sinistre créé
     * @throws RefusSinistreException si le contrat n'est pas au client, n'est pas actif,
     *                                ou si la date sort de la période du contrat
     */
    public Sinistre declarer(Long clientId, SinistreForm form, List<PieceRecue> pieces) {
        verifierLot(pieces, 0);
        List<String> fichiers = new ArrayList<>();
        try (EntityManager em = JPAUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                SinistreDAO sinistreDAO = new SinistreDAO(em);
                Contrat contrat = sinistreDAO.trouverContrat(form.getContratIdValeur());
                if (contrat == null || !Objects.equals(contrat.getClient().getId(), clientId)) {
                    throw RefusSinistreException.regle("contratId", "Choisissez un de vos contrats.");
                }
                if (contrat.getStatut() != StatutContrat.ACTIF) {
                    throw RefusSinistreException.regle("contratId", "Le contrat doit être actif.");
                }
                LocalDate date = form.getDateSinistreValeur();
                if (date.isAfter(LocalDate.now())) {
                    throw RefusSinistreException.regle("dateSinistre",
                            "La date du sinistre ne peut pas être dans le futur.");
                }
                if (date.isBefore(contrat.getDateDebut()) || date.isAfter(contrat.getDateFin())) {
                    throw RefusSinistreException.regle("dateSinistre",
                            "La date du sinistre doit être comprise dans la période du contrat (du "
                                    + contrat.getDateDebut().format(FORMAT_DATE) + " au "
                                    + contrat.getDateFin().format(FORMAT_DATE) + ").");
                }

                Sinistre sinistre = new Sinistre();
                sinistre.setNumero(nouveauNumero(sinistreDAO));
                sinistre.setContrat(contrat);
                sinistre.setDateSinistre(date);
                sinistre.setTypeSinistre(form.getTypeSinistre());
                sinistre.setDescription(form.getDescription());
                sinistre.setMontantEstime(form.getMontantEstimeValeur());
                sinistreDAO.ajouter(sinistre);

                enregistrerPieces(em, sinistre, pieces, fichiers);
                tracer(em, sinistre, clientId, "Sinistre déclaré.");
                tx.commit();
                return sinistre;
            } catch (RuntimeException exception) {
                annuler(tx, fichiers);
                throw exception;
            }
        }
    }

    /**
     * Ajoute des pièces à un sinistre du client, tant qu'il est {@code DECLARE} ou {@code EN_ANALYSE}.
     *
     * @param clientId client connecté
     * @param sinistreId sinistre visé
     * @param pieces pièces reçues (contrôlées ici)
     * @throws RefusSinistreException introuvable (autre client compris) ou règle non respectée
     */
    public void ajouterPieces(Long clientId, Long sinistreId, List<PieceRecue> pieces) {
        if (pieces.isEmpty()) {
            throw RefusSinistreException.regle("pieces", "Choisissez au moins un fichier.");
        }
        List<String> fichiers = new ArrayList<>();
        try (EntityManager em = JPAUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Sinistre sinistre = new SinistreDAO(em).trouverDetail(sinistreId);
                if (sinistre == null || !Objects.equals(sinistre.getContrat().getClient().getId(), clientId)) {
                    throw RefusSinistreException.introuvable();
                }
                em.lock(sinistre, LockModeType.PESSIMISTIC_WRITE);
                if (!accepteDesPieces(sinistre.getStatut())) {
                    throw RefusSinistreException.regle("pieces",
                            "On ne peut plus ajouter de pièce à un sinistre "
                                    + sinistre.getStatut().getLibelle().toLowerCase(Locale.FRENCH) + ".");
                }
                verifierLot(pieces, new PieceJustificativeDAO(em).compterParSinistre(sinistreId));
                enregistrerPieces(em, sinistre, pieces, fichiers);
                tx.commit();
            } catch (RuntimeException exception) {
                annuler(tx, fichiers);
                throw exception;
            }
        }
    }

    /**
     * @param statut statut courant d'un sinistre
     * @return true si le client peut encore y ajouter des pièces
     */
    public static boolean accepteDesPieces(StatutSinistre statut) {
        return statut == StatutSinistre.DECLARE || statut == StatutSinistre.EN_ANALYSE;
    }

    /**
     * Sinistres d'un client, du plus récent au plus ancien.
     *
     * @param clientId client connecté
     * @param statut filtre facultatif (null : tous)
     * @return la liste, éventuellement vide
     */
    public List<Sinistre> listerPourClient(Long clientId, StatutSinistre statut) {
        try (EntityManager em = JPAUtil.getEntityManager()) {
            return new SinistreDAO(em).rechercher(clientId, statut, null, null);
        }
    }

    /**
     * Sinistres vus par un agent ou un administrateur.
     *
     * @param statut filtre facultatif
     * @param contratId filtre facultatif
     * @param terme partie du numéro ou du nom du client, facultative
     * @return la liste, éventuellement vide
     */
    public List<Sinistre> listerPourAgent(StatutSinistre statut, Long contratId, String terme) {
        try (EntityManager em = JPAUtil.getEntityManager()) {
            return new SinistreDAO(em).rechercher(null, statut, contratId, terme);
        }
    }

    /**
     * Agent qui a traité chaque sinistre, sans colonne dédiée en base : c'est l'auteur du dernier
     * commentaire écrit par quelqu'un d'autre que le client (chaque changement de statut et chaque
     * indemnisation laisse une trace signée par l'agent, de même qu'un commentaire d'agent).
     *
     * @param sinistres sinistres affichés
     * @return identifiant du sinistre vers « Prénom Nom » de l'agent ; absent si aucun agent n'est intervenu
     */
    public Map<Long, String> agentsAyantTraite(List<Sinistre> sinistres) {
        Map<Long, String> agents = new HashMap<>();
        if (sinistres.isEmpty()) {
            return agents;
        }
        List<Long> ids = sinistres.stream().map(Sinistre::getId).toList();
        try (EntityManager em = JPAUtil.getEntityManager()) {
            for (Object[] ligne : new CommentaireSinistreDAO(em).interventionsAgents(ids)) {
                // lignes du plus ancien au plus récent : la dernière intervention remplace les précédentes
                agents.put((Long) ligne[0], ligne[1] + " " + ligne[2]);
            }
        }
        return agents;
    }

    /**
     * Sinistre d'un client, contrat et client chargés.
     *
     * @param clientId client connecté
     * @param sinistreId sinistre visé
     * @return le sinistre
     * @throws RefusSinistreException introuvable ou appartenant à un autre client
     */
    public Sinistre trouverPourClient(Long clientId, Long sinistreId) {
        Sinistre sinistre = trouver(sinistreId);
        if (!Objects.equals(sinistre.getContrat().getClient().getId(), clientId)) {
            throw RefusSinistreException.introuvable();
        }
        return sinistre;
    }

    /**
     * Sinistre quelconque, contrat et client chargés (agent, administrateur).
     *
     * @param sinistreId sinistre visé
     * @return le sinistre
     * @throws RefusSinistreException s'il n'existe pas
     */
    public Sinistre trouver(Long sinistreId) {
        if (sinistreId == null) {
            throw RefusSinistreException.introuvable();
        }
        try (EntityManager em = JPAUtil.getEntityManager()) {
            Sinistre sinistre = new SinistreDAO(em).trouverDetail(sinistreId);
            if (sinistre == null) {
                throw RefusSinistreException.introuvable();
            }
            return sinistre;
        }
    }

    /**
     * @param sinistreId sinistre visé
     * @return ses pièces, de la plus ancienne à la plus récente
     */
    public List<PieceJustificative> pieces(Long sinistreId) {
        try (EntityManager em = JPAUtil.getEntityManager()) {
            return new PieceJustificativeDAO(em).trouverParSinistre(sinistreId);
        }
    }

    /**
     * @param sinistreId sinistre visé
     * @return ses commentaires, auteur chargé, du plus ancien au plus récent
     */
    public List<CommentaireSinistre> commentaires(Long sinistreId) {
        try (EntityManager em = JPAUtil.getEntityManager()) {
            return new CommentaireSinistreDAO(em).trouverParSinistre(sinistreId);
        }
    }

    /**
     * Pièce à télécharger. Avec un {@code clientId}, la pièce doit appartenir à ce client.
     *
     * @param clientId client connecté, ou null pour un agent ou un administrateur
     * @param pieceId pièce visée
     * @return la pièce
     * @throws RefusSinistreException introuvable ou appartenant à un autre client
     */
    public PieceJustificative trouverPiece(Long clientId, Long pieceId) {
        if (pieceId == null) {
            throw RefusSinistreException.introuvable();
        }
        try (EntityManager em = JPAUtil.getEntityManager()) {
            PieceJustificative piece = new PieceJustificativeDAO(em).trouverAvecProprietaire(pieceId);
            if (piece == null || (clientId != null
                    && !Objects.equals(piece.getSinistre().getContrat().getClient().getId(), clientId))) {
                throw RefusSinistreException.introuvable();
            }
            return piece;
        }
    }

    /**
     * Change le statut d'un sinistre selon la machine à états, avec une trace en commentaire.
     * Le passage à {@code INDEMNISE} passe par {@link #indemniser}. Le refus exige un motif.
     *
     * @param agentId agent connecté
     * @param sinistreId sinistre visé
     * @param cible statut visé
     * @param motif motif (obligatoire pour {@code REFUSE}, ignoré sinon)
     * @throws RefusSinistreException introuvable, transition interdite ou motif manquant
     */
    public void changerStatut(Long agentId, Long sinistreId, StatutSinistre cible, String motif) {
        if (cible == StatutSinistre.INDEMNISE) {
            throw RefusSinistreException.regle("statut",
                    "L'indemnisation se fait en saisissant le montant d'indemnisation.");
        }
        boolean refus = cible == StatutSinistre.REFUSE;
        if (refus && (motif == null || motif.isBlank())) {
            throw RefusSinistreException.regle("motif", "Le motif du refus est obligatoire.");
        }
        ecrire(sinistreId, (em, sinistre) -> {
            StatutSinistre avant = sinistre.getStatut();
            transition(sinistre, cible);
            String trace = "Statut : " + avant.getLibelle() + " → " + cible.getLibelle() + "."
                    + (refus ? " Motif du refus : " + motif.trim() : "");
            tracer(em, sinistre, agentId, trace);
        });
    }

    /**
     * Enregistre le montant d'indemnisation et passe le sinistre à {@code INDEMNISE},
     * dans une seule transaction, avec une trace en commentaire.
     *
     * @param agentId agent connecté
     * @param sinistreId sinistre visé (statut {@code ACCEPTE})
     * @param montant montant strictement positif, au plus {@link SinistreForm#MONTANT_MAX}
     *                (colonne {@code NUMERIC(12,2)})
     * @throws RefusSinistreException introuvable, statut incompatible ou montant invalide
     */
    public void indemniser(Long agentId, Long sinistreId, BigDecimal montant) {
        if (montant == null || montant.signum() <= 0) {
            throw RefusSinistreException.regle("montant",
                    "Le montant d'indemnisation doit être strictement positif.");
        }
        if (montant.compareTo(SinistreForm.MONTANT_MAX) > 0) {
            throw RefusSinistreException.regle("montant", SinistreForm.MESSAGE_MONTANT_MAX);
        }
        ecrire(sinistreId, (em, sinistre) -> {
            StatutSinistre avant = sinistre.getStatut();
            if (!avant.peutPasserA(StatutSinistre.INDEMNISE)) {
                // Rangé sous "general" : le formulaire d'indemnisation (et son champ montant) n'est plus
                // affiché pour un sinistre qui n'est pas accepté, le message doit paraître en haut de la fiche.
                throw RefusSinistreException.regle("general", "Seul un sinistre accepté peut être indemnisé"
                        + " (statut actuel : " + avant.getLibelle() + ").");
            }
            sinistre.indemniser(montant);
            tracer(em, sinistre, agentId, "Statut : " + avant.getLibelle() + " → "
                    + StatutSinistre.INDEMNISE.getLibelle() + ". Montant d'indemnisation : "
                    + montant.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " €.");
        });
    }

    /**
     * Ajoute un commentaire d'agent sur un sinistre.
     *
     * @param auteurId agent connecté
     * @param sinistreId sinistre visé
     * @param contenu texte déjà validé (1 à 2000 caractères)
     * @throws RefusSinistreException si le sinistre n'existe pas
     */
    public void commenter(Long auteurId, Long sinistreId, String contenu) {
        ecrire(sinistreId, (em, sinistre) -> tracer(em, sinistre, auteurId, contenu.trim()));
    }

    /**
     * Transitions qu'un agent peut demander par le changement de statut (hors indemnisation).
     *
     * @param statut statut courant
     * @return les statuts visables
     */
    public static List<StatutSinistre> transitionsManuelles(StatutSinistre statut) {
        List<StatutSinistre> resultat = new ArrayList<>();
        for (StatutSinistre cible : StatutSinistre.values()) {
            if (cible != StatutSinistre.INDEMNISE && statut.peutPasserA(cible)) {
                resultat.add(cible);
            }
        }
        return resultat;
    }

    private interface Operation {
        void appliquer(EntityManager em, Sinistre sinistre);
    }

    private void ecrire(Long sinistreId, Operation operation) {
        if (sinistreId == null) {
            throw RefusSinistreException.introuvable();
        }
        try (EntityManager em = JPAUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Sinistre sinistre = em.find(Sinistre.class, sinistreId, LockModeType.PESSIMISTIC_WRITE);
                if (sinistre == null) {
                    throw RefusSinistreException.introuvable();
                }
                operation.appliquer(em, sinistre);
                tx.commit();
            } catch (RuntimeException exception) {
                if (tx.isActive()) {
                    tx.rollback();
                }
                throw exception;
            }
        }
    }

    private static void transition(Sinistre sinistre, StatutSinistre cible) {
        try {
            sinistre.changerStatut(cible);
        } catch (IllegalStateException exception) {
            throw RefusSinistreException.regle("statut",
                    "Transition interdite : " + sinistre.getStatut().getLibelle() + " → "
                            + cible.getLibelle() + ".");
        }
    }

    private static void verifierLot(List<PieceRecue> pieces, long dejaPresentes) {
        String erreur = ControlePieces.verifierLot(pieces, dejaPresentes);
        if (erreur != null) {
            throw RefusSinistreException.regle("pieces", erreur);
        }
    }

    private void enregistrerPieces(EntityManager em, Sinistre sinistre, List<PieceRecue> pieces,
                                   List<String> fichiers) {
        PieceJustificativeDAO pieceDAO = new PieceJustificativeDAO(em);
        for (PieceRecue recue : pieces) {
            String type = ControlePieces.typeDepuisExtension(recue.getNomOrigine());
            String nomStockage;
            try {
                nomStockage = stockage.enregistrer(recue.getContenu(), type);
            } catch (IOException exception) {
                throw new UncheckedIOException("Écriture d'une pièce impossible.", exception);
            }
            fichiers.add(nomStockage);
            PieceJustificative piece = new PieceJustificative();
            piece.setNomFichier(ControlePieces.nettoyerNom(recue.getNomOrigine()));
            piece.setCheminStockage(nomStockage);
            piece.setTypeMime(type);
            piece.setSinistre(sinistre);
            pieceDAO.ajouter(piece);
        }
    }

    private static void tracer(EntityManager em, Sinistre sinistre, Long auteurId, String contenu) {
        CommentaireSinistre commentaire = new CommentaireSinistre();
        commentaire.setSinistre(sinistre);
        commentaire.setAuteur(em.getReference(Utilisateur.class, auteurId));
        commentaire.setContenu(contenu.length() > 2000 ? contenu.substring(0, 2000) : contenu);
        new CommentaireSinistreDAO(em).ajouter(commentaire);
    }

    private void annuler(EntityTransaction tx, List<String> fichiers) {
        if (tx.isActive()) {
            tx.rollback();
        }
        fichiers.forEach(stockage::supprimer);
    }

    private static String nouveauNumero(SinistreDAO dao) {
        String numero;
        do {
            numero = "SIN-" + LocalDate.now().getYear() + "-"
                    + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        } while (dao.trouverParNumero(numero) != null);
        return numero;
    }
}
