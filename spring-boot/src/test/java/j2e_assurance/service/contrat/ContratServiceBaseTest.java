package j2e_assurance.service.contrat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.support.BaseLocale;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests de {@link ContratService} contre la base PostgreSQL locale de test (jeu de démonstration chargé), avec de
 * vraies transactions validées (pas de {@code @Transactional} sur la classe). Chaque test crée ses propres contrats
 * par le service ; ils sont supprimés après le test avec leurs paiements, le jeu de démonstration n'est jamais
 * modifié. Ignoré sans base de test (voir {@link BaseLocale}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@BaseLocale
class ContratServiceBaseTest {

    private static final long ID_INCONNU = 999_999_999L;
    private static final BigDecimal PRIME = new BigDecimal("480.00");

    @Autowired
    private ContratService service;

    @Autowired
    private PlatformTransactionManager gestionnaire;

    @PersistenceContext
    private EntityManager em;

    private TransactionTemplate transaction;

    private final List<Long> contratsCrees = new ArrayList<>();
    private final List<Long> typesCrees = new ArrayList<>();

    private Long clientId;
    private Long autreClientId;
    private Long agentId;
    private Long typeId;
    private Long garantie1;
    private Long garantie2;
    private Long garantieHorsType;

    private LocalDate debut;
    private LocalDate fin;

    @BeforeEach
    void preparer() {
        transaction = new TransactionTemplate(gestionnaire);
        debut = LocalDate.now();
        fin = debut.plusYears(1);
        enBase(base -> {
            List<Long> clients = base.createQuery(
                    "SELECT u.id FROM Utilisateur u WHERE u.actif = true AND u.role.libelle = 'CLIENT' ORDER BY u.id",
                    Long.class).getResultList();
            assertTrue(clients.size() >= 2, "Le jeu de démonstration doit contenir au moins deux clients.");
            clientId = clients.get(0);
            autreClientId = clients.get(1);
            agentId = base.createQuery(
                            "SELECT u.id FROM Utilisateur u WHERE u.role.libelle = 'AGENT' ORDER BY u.id", Long.class)
                    .setMaxResults(1).getSingleResult();
            choisirTypeEtGaranties(base);
            return null;
        });
    }

    /** Choisit un type actif qui propose au moins deux garanties et une garantie qu'il ne propose pas. */
    private void choisirTypeEtGaranties(EntityManager base) {
        List<Long> types = base.createQuery(
                "SELECT t.id FROM TypeAssurance t WHERE t.actif = true AND SIZE(t.garanties) >= 2 ORDER BY t.id",
                Long.class).getResultList();
        for (Long candidat : types) {
            List<Long> propres = base.createQuery(
                            "SELECT g.id FROM TypeAssurance t JOIN t.garanties g WHERE t.id = :t ORDER BY g.id", Long.class)
                    .setParameter("t", candidat).getResultList();
            List<Long> autres = base.createQuery(
                            "SELECT g.id FROM Garantie g WHERE g.id NOT IN"
                                    + " (SELECT g2.id FROM TypeAssurance t2 JOIN t2.garanties g2 WHERE t2.id = :t)"
                                    + " ORDER BY g.id", Long.class)
                    .setParameter("t", candidat).getResultList();
            if (!autres.isEmpty()) {
                typeId = candidat;
                garantie1 = propres.get(0);
                garantie2 = propres.get(1);
                garantieHorsType = autres.get(0);
                return;
            }
        }
        throw new IllegalStateException("Aucun type de démonstration avec deux garanties et une garantie en dehors.");
    }

    @AfterEach
    void nettoyer() {
        transaction.executeWithoutResult(statut -> {
            if (!contratsCrees.isEmpty()) {
                String ids = contratsCrees.stream().map(String::valueOf).collect(Collectors.joining(","));
                em.createNativeQuery("DELETE FROM paiements WHERE contrat_id IN (" + ids + ")").executeUpdate();
                em.createNativeQuery("DELETE FROM contrats WHERE id IN (" + ids
                        + ") AND contrat_precedent_id IS NOT NULL").executeUpdate();
                em.createNativeQuery("DELETE FROM contrats WHERE id IN (" + ids + ")").executeUpdate();
            }
            for (Long type : typesCrees) {
                em.createNativeQuery("DELETE FROM types_assurance WHERE id = " + type).executeUpdate();
            }
        });
    }

    // ----- Outils -----

    /** Exécute une lecture dans une transaction neuve, qui ne voit donc que ce qui est écrit en base. */
    private <T> T enBase(Function<EntityManager, T> lecture) {
        return transaction.execute(statut -> lecture.apply(em));
    }

    private Contrat creer() {
        return creer(garantie1, garantie2);
    }

    private Contrat creer(Long... garanties) {
        Contrat contrat = service.creer(clientId, typeId, debut, fin, PRIME, List.of(garanties));
        contratsCrees.add(contrat.getId());
        return contrat;
    }

    private Contrat creerActif() {
        Contrat contrat = creer();
        return service.activer(contrat.getId(), contrat.getVersion());
    }

    private static long compterContrats(EntityManager base) {
        return base.createQuery("SELECT COUNT(c) FROM Contrat c", Long.class).getSingleResult();
    }

    private StatutContrat statutEnBase(Long id) {
        return enBase(base -> base.createQuery("SELECT c.statut FROM Contrat c WHERE c.id = :id", StatutContrat.class)
                .setParameter("id", id).getSingleResult());
    }

    private List<StatutPaiement> statutsPaiements(Long contratId) {
        return enBase(base -> base.createQuery(
                        "SELECT p.statut FROM Paiement p WHERE p.contrat.id = :id ORDER BY p.dateEcheance",
                        StatutPaiement.class)
                .setParameter("id", contratId).getResultList());
    }

    private Set<Long> garantiesEnBase(Long contratId) {
        return enBase(base -> Set.copyOf(base.createQuery(
                        "SELECT g.id FROM Contrat c JOIN c.garanties g WHERE c.id = :id", Long.class)
                .setParameter("id", contratId).getResultList()));
    }

    private BigDecimal primeEnBase(Long contratId) {
        return enBase(base -> base.createQuery("SELECT c.prime FROM Contrat c WHERE c.id = :id",
                BigDecimal.class).setParameter("id", contratId).getSingleResult());
    }

    private static Set<Long> ids(List<Contrat> contrats) {
        return contrats.stream().map(Contrat::getId).collect(Collectors.toSet());
    }

    // ----- Création -----

    @Test
    void creerGenereLeNumeroLeStatutEtLesGaranties() {
        Contrat contrat = creer();
        assertNotNull(contrat.getId());
        assertTrue(contrat.getNumero().matches("CTR-" + LocalDate.now().getYear() + "-\\d{6}"), contrat.getNumero());
        assertEquals(StatutContrat.EN_ATTENTE, contrat.getStatut());
        Object[] ligne = enBase(base -> base.createQuery(
                        "SELECT c.numero, c.statut, c.prime, c.client.id, c.typeAssurance.id FROM Contrat c WHERE c.id = :id",
                        Object[].class)
                .setParameter("id", contrat.getId()).getSingleResult());
        assertEquals(contrat.getNumero(), ligne[0]);
        assertEquals(StatutContrat.EN_ATTENTE, ligne[1]);
        assertEquals(0, PRIME.compareTo((BigDecimal) ligne[2]));
        assertEquals(clientId, ligne[3]);
        assertEquals(typeId, ligne[4]);
        assertEquals(Set.of(garantie1, garantie2), garantiesEnBase(contrat.getId()));
    }

    @Test
    void creerSansGarantieEstRefuseEtRienNEstEcrit() {
        long avant = enBase(ContratServiceBaseTest::compterContrats);
        RegleMetierException e = assertThrows(RegleMetierException.class,
                () -> service.creer(clientId, typeId, debut, fin, PRIME, List.of()));
        assertEquals("Choisissez au moins une garantie.", e.getMessage());
        assertEquals(avant, enBase(ContratServiceBaseTest::compterContrats));
    }

    @Test
    void creerAvecUnTypeSansGarantieEstRefuse() {
        Long sansGarantie = creerType(true);
        long avant = enBase(ContratServiceBaseTest::compterContrats);
        RegleMetierException e = assertThrows(RegleMetierException.class,
                () -> service.creer(clientId, sansGarantie, debut, fin, PRIME, List.of(garantie1)));
        assertTrue(e.getMessage().contains("ne propose aucune garantie"), e.getMessage());
        assertEquals(avant, enBase(ContratServiceBaseTest::compterContrats));
    }

    @Test
    void creerDeuxContratsDonneDeuxNumerosDistincts() {
        Contrat premier = creer();
        Contrat second = creer();
        assertFalse(premier.getNumero().equals(second.getNumero()));
    }

    @Test
    void creerAvecUneGarantieHorsDuTypeEstRefuseeEtRienNEstEcrit() {
        long avant = enBase(ContratServiceBaseTest::compterContrats);
        assertThrows(RegleMetierException.class,
                () -> service.creer(clientId, typeId, debut, fin, PRIME, List.of(garantie1, garantieHorsType)));
        assertEquals(avant, enBase(ContratServiceBaseTest::compterContrats));
    }

    @Test
    void creerAvecUneGarantieInconnueEstRefusee() {
        assertThrows(RegleMetierException.class,
                () -> service.creer(clientId, typeId, debut, fin, PRIME, List.of(ID_INCONNU)));
    }

    @Test
    void creerAvecUnClientInexistantEstRefuse() {
        long avant = enBase(ContratServiceBaseTest::compterContrats);
        assertThrows(RegleMetierException.class,
                () -> service.creer(ID_INCONNU, typeId, debut, fin, PRIME, List.of(garantie1)));
        assertEquals(avant, enBase(ContratServiceBaseTest::compterContrats));
    }

    @Test
    void creerAvecUnCompteAgentEstRefuse() {
        long avant = enBase(ContratServiceBaseTest::compterContrats);
        assertThrows(RegleMetierException.class,
                () -> service.creer(agentId, typeId, debut, fin, PRIME, List.of(garantie1)));
        assertEquals(avant, enBase(ContratServiceBaseTest::compterContrats));
    }

    @Test
    void creerAvecUnTypeInconnuEstRefuse() {
        assertThrows(RegleMetierException.class,
                () -> service.creer(clientId, ID_INCONNU, debut, fin, PRIME, List.of(garantie1)));
    }

    @Test
    void creerAvecUnTypeInactifEstRefuse() {
        Long inactif = creerTypeInactif();
        long avant = enBase(ContratServiceBaseTest::compterContrats);
        assertThrows(RegleMetierException.class,
                () -> service.creer(clientId, inactif, debut, fin, PRIME, List.of(garantie1)));
        assertEquals(avant, enBase(ContratServiceBaseTest::compterContrats));
    }

    @Test
    void creerAvecUnePeriodeOuUnePrimeInvalideEstRefuseEtRienNEstEcrit() {
        long avant = enBase(ContratServiceBaseTest::compterContrats);
        assertThrows(RegleMetierException.class,
                () -> service.creer(clientId, typeId, fin, debut, PRIME, List.of(garantie1)));
        assertThrows(RegleMetierException.class,
                () -> service.creer(clientId, typeId, debut, fin, BigDecimal.ZERO, List.of(garantie1)));
        assertEquals(avant, enBase(ContratServiceBaseTest::compterContrats));
    }

    private Long creerTypeInactif() {
        return creerType(false);
    }

    /** Crée un type de test sans aucune garantie, supprimé après le test. */
    private Long creerType(boolean actif) {
        TypeAssurance type = new TypeAssurance("Test " + (actif ? "actif " : "inactif ")
                + System.nanoTime() % 1_000_000_000L, "Type de test", new BigDecimal("100.00"));
        type.setActif(actif);
        transaction.executeWithoutResult(statut -> em.persist(type));
        typesCrees.add(type.getId());
        return type.getId();
    }

    // ----- Activation, résiliation -----

    @Test
    void activerCreeDouzePaiementsEnAttenteDontLaSommeVautLaPrime() {
        Contrat contrat = creer();
        Contrat actif = service.activer(contrat.getId(), contrat.getVersion());
        assertEquals(StatutContrat.ACTIF, actif.getStatut());
        assertEquals(StatutContrat.ACTIF, statutEnBase(contrat.getId()));
        List<StatutPaiement> statuts = statutsPaiements(contrat.getId());
        assertEquals(12, statuts.size());
        assertTrue(statuts.stream().allMatch(s -> s == StatutPaiement.EN_ATTENTE));
        BigDecimal somme = enBase(base -> base.createQuery(
                        "SELECT SUM(p.montant) FROM Paiement p WHERE p.contrat.id = :id", BigDecimal.class)
                .setParameter("id", contrat.getId()).getSingleResult());
        assertEquals(0, PRIME.compareTo(somme));
    }

    @Test
    void activerUnContratDeTroisMoisCreeTroisEcheancesDontLaSommeVautLeQuartDeLaPrime() {
        Contrat contrat = service.creer(clientId, typeId, debut, debut.plusMonths(3), PRIME, List.of(garantie1));
        contratsCrees.add(contrat.getId());
        service.activer(contrat.getId(), contrat.getVersion());
        List<Object[]> echeances = enBase(base -> base.createQuery(
                        "SELECT p.dateEcheance, p.montant FROM Paiement p WHERE p.contrat.id = :id"
                                + " ORDER BY p.dateEcheance", Object[].class)
                .setParameter("id", contrat.getId()).getResultList());
        assertEquals(3, echeances.size());
        BigDecimal somme = BigDecimal.ZERO;
        for (int k = 0; k < 3; k++) {
            assertEquals(debut.plusMonths(k), echeances.get(k)[0]);
            somme = somme.add((BigDecimal) echeances.get(k)[1]);
        }
        assertEquals(0, new BigDecimal("120.00").compareTo(somme), "480 / 4 = 120");
    }

    @Test
    void activerUnContratDejaActifEstRefuseSansDoublerLesPaiements() {
        Contrat actif = creerActif();
        assertThrows(RegleMetierException.class, () -> service.activer(actif.getId(), actif.getVersion()));
        assertEquals(12, statutsPaiements(actif.getId()).size());
        assertEquals(StatutContrat.ACTIF, statutEnBase(actif.getId()));
    }

    /**
     * La ligne du contrat est verrouillée avant la lecture de son statut : une seconde activation lancée pendant la
     * première attend sa validation, relit le contrat ACTIF et reçoit le refus métier ordinaire (et non le message
     * de conflit d'une lecture périmée) ; l'échéancier n'est créé qu'une fois.
     */
    @Test
    void deuxActivationsSimultaneesPassentLUneApresLAutreEtLaSecondeVoitLaPremiere() {
        Contrat contrat = creer();
        CompletableFuture<Contrat> seconde = transaction.execute(statut -> {
            service.activer(contrat.getId(), contrat.getVersion());
            CompletableFuture<Contrat> autre = CompletableFuture.supplyAsync(
                    () -> service.activer(contrat.getId(), null));
            pause();
            return autre;
        });
        ExecutionException echec = assertThrows(ExecutionException.class, () -> seconde.get(30, TimeUnit.SECONDS));
        assertTrue(echec.getCause() instanceof RegleMetierException, String.valueOf(echec.getCause()));
        assertTrue(echec.getCause().getMessage().startsWith("Passage interdit"), echec.getCause().getMessage());
        assertEquals(StatutContrat.ACTIF, statutEnBase(contrat.getId()));
        assertEquals(12, statutsPaiements(contrat.getId()).size());
    }

    @Test
    void resilierApresActivationAnnuleTousLesPaiementsNonPayes() {
        Contrat actif = creerActif();
        Contrat resilie = service.resilier(actif.getId(), actif.getVersion());
        assertEquals(StatutContrat.RESILIE, resilie.getStatut());
        assertEquals(StatutContrat.RESILIE, statutEnBase(actif.getId()));
        List<StatutPaiement> statuts = statutsPaiements(actif.getId());
        assertEquals(12, statuts.size());
        assertTrue(statuts.stream().allMatch(s -> s == StatutPaiement.ANNULE));
    }

    @Test
    void resilierGardeLesPaiementsDejaPayes() {
        Contrat actif = creerActif();
        transaction.executeWithoutResult(statut -> {
            Paiement premier = em.createQuery(
                            "SELECT p FROM Paiement p WHERE p.contrat.id = :id ORDER BY p.dateEcheance", Paiement.class)
                    .setParameter("id", actif.getId()).setMaxResults(1).getSingleResult();
            premier.payer(ModePaiement.VIREMENT, LocalDate.now());
        });
        service.resilier(actif.getId(), actif.getVersion());
        List<StatutPaiement> statuts = statutsPaiements(actif.getId());
        assertEquals(1, statuts.stream().filter(s -> s == StatutPaiement.PAYE).count());
        assertEquals(11, statuts.stream().filter(s -> s == StatutPaiement.ANNULE).count());
    }

    @Test
    void resilierUnContratEnAttenteReussitSansCreerDEcheance() {
        Contrat contrat = creer();
        Contrat resilie = service.resilier(contrat.getId(), contrat.getVersion());
        assertEquals(StatutContrat.RESILIE, resilie.getStatut());
        assertEquals(StatutContrat.RESILIE, statutEnBase(contrat.getId()));
        assertTrue(statutsPaiements(contrat.getId()).isEmpty());
    }

    // ----- Suspension, reprise, expiration -----

    @Test
    void suspendreEtReprendre() {
        Contrat actif = creerActif();
        Contrat suspendu = service.suspendre(actif.getId(), actif.getVersion());
        assertEquals(StatutContrat.SUSPENDU, statutEnBase(actif.getId()));
        Contrat repris = service.reprendre(suspendu.getId(), suspendu.getVersion());
        assertEquals(StatutContrat.ACTIF, repris.getStatut());
        assertEquals(StatutContrat.ACTIF, statutEnBase(actif.getId()));
    }

    @Test
    void reprendreUnContratActifEstRefuse() {
        Contrat actif = creerActif();
        assertThrows(RegleMetierException.class, () -> service.reprendre(actif.getId(), actif.getVersion()));
    }

    @Test
    void expirerEstRefuseTantQueLaFinNEstPasPassee() {
        Contrat actif = creerActif();
        assertThrows(RegleMetierException.class, () -> service.expirer(actif.getId(), actif.getVersion(), LocalDate.now()));
        assertThrows(RegleMetierException.class, () -> service.expirer(actif.getId(), actif.getVersion(), fin));
        assertEquals(StatutContrat.ACTIF, statutEnBase(actif.getId()));
    }

    @Test
    void expirerReussitUnefoisLaFinPassee() {
        Contrat actif = creerActif();
        service.expirer(actif.getId(), actif.getVersion(), fin.plusDays(1));
        assertEquals(StatutContrat.EXPIRE, statutEnBase(actif.getId()));
    }

    // ----- Renouvellement -----

    @Test
    void renouvelerCreeUnContratEnAttenteLieAvecLesMemesGaranties() {
        Contrat actif = creerActif();
        LocalDate nouveauDebut = fin.plusDays(1);
        Contrat suite = service.renouveler(actif.getId(), actif.getVersion(),
                nouveauDebut, nouveauDebut.plusYears(1), new BigDecimal("510.00"));
        contratsCrees.add(suite.getId());
        assertEquals(StatutContrat.EN_ATTENTE, suite.getStatut());
        Long precedent = enBase(base -> base.createQuery(
                        "SELECT c.contratPrecedent.id FROM Contrat c WHERE c.id = :id", Long.class)
                .setParameter("id", suite.getId()).getSingleResult());
        assertEquals(actif.getId(), precedent);
        assertEquals(Set.of(garantie1, garantie2), garantiesEnBase(suite.getId()));
        assertEquals(StatutContrat.ACTIF, statutEnBase(actif.getId()));
        assertEquals(Optional.of(suite.getId()),
                service.renouvellementDe(actif.getId()).map(Contrat::getId));
    }

    @Test
    void secondRenouvellementEstRefuse() {
        Contrat actif = creerActif();
        long version = actif.getVersion();
        LocalDate nouveauDebut = fin.plusDays(1);
        Contrat suite = service.renouveler(actif.getId(), version, nouveauDebut, nouveauDebut.plusYears(1), PRIME);
        contratsCrees.add(suite.getId());
        long avant = enBase(ContratServiceBaseTest::compterContrats);
        assertThrows(RegleMetierException.class, () -> service.renouveler(
                actif.getId(), version, nouveauDebut.plusDays(5), nouveauDebut.plusYears(1), PRIME));
        assertEquals(avant, enBase(ContratServiceBaseTest::compterContrats));
    }

    @Test
    void unRenouvellementResilieAvantActivationPermetDeRenouvelerDeNouveau() {
        Contrat actif = creerActif();
        long version = actif.getVersion();
        LocalDate nouveauDebut = fin.plusDays(1);
        Contrat abandonne = service.renouveler(actif.getId(), version, nouveauDebut, nouveauDebut.plusYears(1), PRIME);
        contratsCrees.add(abandonne.getId());
        service.resilier(abandonne.getId(), abandonne.getVersion());
        assertTrue(service.renouvellementDe(actif.getId()).isEmpty());
        Contrat suite = service.renouveler(actif.getId(), version, nouveauDebut, nouveauDebut.plusYears(1), PRIME);
        contratsCrees.add(suite.getId());
        assertEquals(Optional.of(suite.getId()), service.renouvellementDe(actif.getId()).map(Contrat::getId));
        assertEquals(StatutContrat.RESILIE, statutEnBase(abandonne.getId()));
    }

    /**
     * Une première transaction écrit un renouvellement sans le valider ; le service renouvelle le même contrat en
     * parallèle, bute sur la contrainte d'unicité une fois la première validée, et rend le même refus qu'un second
     * renouvellement ordinaire.
     */
    @Test
    void deuxRenouvellementsSimultanesDonnentUnMessageEtUneSeuleSuite() {
        Contrat actif = creerActif();
        LocalDate nouveauDebut = fin.plusDays(1);
        CompletableFuture<Contrat> seconde = transaction.execute(statut -> {
            Contrat suite = em.find(Contrat.class, actif.getId())
                    .renouveler("TEST-R-" + System.nanoTime() % 1_000_000_000L, nouveauDebut,
                            nouveauDebut.plusYears(1), PRIME);
            em.persist(suite);
            em.flush();
            contratsCrees.add(suite.getId());
            CompletableFuture<Contrat> autre = CompletableFuture.supplyAsync(() -> service.renouveler(
                    actif.getId(), actif.getVersion(), nouveauDebut, nouveauDebut.plusYears(1), PRIME));
            pause();
            return autre;
        });
        ExecutionException echec = assertThrows(ExecutionException.class, () -> seconde.get(30, TimeUnit.SECONDS));
        assertTrue(echec.getCause() instanceof RegleMetierException, String.valueOf(echec.getCause()));
        assertTrue(echec.getCause().getMessage().contains("déjà été renouvelé"), echec.getCause().getMessage());
        assertEquals(1L, (long) enBase(base -> base.createQuery(
                        "SELECT COUNT(c) FROM Contrat c WHERE c.contratPrecedent.id = :id", Long.class)
                .setParameter("id", actif.getId()).getSingleResult()));
    }

    /** Laisse à la transaction parallèle le temps d'atteindre le verrou. */
    private static void pause() {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Test
    void renouvelerUnContratEnAttenteEstRefuse() {
        Contrat contrat = creer();
        assertThrows(RegleMetierException.class, () -> service.renouveler(
                contrat.getId(), contrat.getVersion(), fin.plusDays(1), fin.plusYears(1), PRIME));
    }

    @Test
    void renouvelerAvecUnDebutAvantLaFinEstRefuse() {
        Contrat actif = creerActif();
        assertThrows(RegleMetierException.class, () -> service.renouveler(
                actif.getId(), actif.getVersion(), fin, fin.plusYears(1), PRIME));
    }

    // ----- Modification et verrou optimiste -----

    @Test
    void modifierChangeLaPeriodeEtLaPrimeEnBase() {
        Contrat contrat = creer();
        service.modifier(contrat.getId(), contrat.getVersion(), debut.plusDays(2), fin.plusDays(2), new BigDecimal("500.00"));
        Object[] ligne = enBase(base -> base.createQuery(
                        "SELECT c.dateDebut, c.dateFin, c.prime FROM Contrat c WHERE c.id = :id", Object[].class)
                .setParameter("id", contrat.getId()).getSingleResult());
        assertEquals(debut.plusDays(2), ligne[0]);
        assertEquals(fin.plusDays(2), ligne[1]);
        assertEquals(0, new BigDecimal("500.00").compareTo((BigDecimal) ligne[2]));
    }

    @Test
    void modifierUnContratActifEstRefuse() {
        Contrat actif = creerActif();
        assertThrows(RegleMetierException.class, () -> service.modifier(
                actif.getId(), actif.getVersion(), debut, fin, new BigDecimal("500.00")));
    }

    @Test
    void modifierAvecUneVersionPerimeeEstRefuseCommeConflit() {
        Contrat contrat = creer();
        long versionLue = contrat.getVersion();
        service.modifier(contrat.getId(), versionLue, debut, fin, new BigDecimal("500.00"));
        RegleMetierException erreur = assertThrows(RegleMetierException.class,
                () -> service.modifier(contrat.getId(), versionLue, debut, fin, new BigDecimal("700.00")));
        assertEquals(ContratService.MESSAGE_CONFLIT, erreur.getMessage());
        assertEquals(0, new BigDecimal("500.00").compareTo(primeEnBase(contrat.getId())));
    }

    /**
     * Le contrat est lu dans une transaction en cours (lecture périmée), une autre transaction le modifie et valide,
     * puis le service modifie le contrat dans la première transaction sans contrôle de version : le verrou
     * optimiste de JPA refuse l'écriture au flush, avec le message de conflit.
     */
    @Test
    void modifierSansControleDeVersionApresUneEcritureConcurrenteEstRefuseCommeConflit() {
        Contrat contrat = creer();
        RegleMetierException erreur = transaction.execute(statut -> {
            em.find(Contrat.class, contrat.getId());
            CompletableFuture.supplyAsync(() -> service.modifier(contrat.getId(), null, debut, fin,
                    new BigDecimal("500.00"))).join();
            RegleMetierException refus = assertThrows(RegleMetierException.class,
                    () -> service.modifier(contrat.getId(), null, debut, fin, new BigDecimal("700.00")));
            statut.setRollbackOnly();
            return refus;
        });
        assertEquals(ContratService.MESSAGE_CONFLIT, erreur.getMessage());
        assertEquals(0, new BigDecimal("500.00").compareTo(primeEnBase(contrat.getId())));
    }

    @Test
    void actionsAvecUneVersionPerimeeSontRefuseesEtNeChangentRien() {
        Contrat contrat = creer();
        long perimee = contrat.getVersion() + 1;
        assertThrows(RegleMetierException.class, () -> service.activer(contrat.getId(), perimee));
        assertEquals(StatutContrat.EN_ATTENTE, statutEnBase(contrat.getId()));
        assertTrue(statutsPaiements(contrat.getId()).isEmpty());
    }

    // ----- Garanties après création -----

    @Test
    void ajouterEtRetirerUneGarantie() {
        Contrat contrat = creer(garantie1);
        Contrat avecDeux = service.ajouterGarantie(contrat.getId(), contrat.getVersion(), garantie2);
        assertEquals(Set.of(garantie1, garantie2), garantiesEnBase(contrat.getId()));
        service.retirerGarantie(contrat.getId(), avecDeux.getVersion(), garantie1);
        assertEquals(Set.of(garantie2), garantiesEnBase(contrat.getId()));
    }

    @Test
    void retirerLaDerniereGarantieEstRefuseEtLaGarantieReste() {
        Contrat contrat = creer(garantie1);
        RegleMetierException e = assertThrows(RegleMetierException.class,
                () -> service.retirerGarantie(contrat.getId(), contrat.getVersion(), garantie1));
        assertTrue(e.getMessage().contains("dernière garantie"), e.getMessage());
        assertEquals(Set.of(garantie1), garantiesEnBase(contrat.getId()));
    }

    @Test
    void ajouterUneGarantieHorsTypeEstRefusee() {
        Contrat contrat = creer(garantie1);
        assertThrows(RegleMetierException.class,
                () -> service.ajouterGarantie(contrat.getId(), contrat.getVersion(), garantieHorsType));
        assertEquals(Set.of(garantie1), garantiesEnBase(contrat.getId()));
    }

    // ----- Lectures -----

    @Test
    void detailPourClientRenvoieVideSiLeContratAppartientAUnAutreClient() {
        Contrat contrat = creer();
        assertTrue(service.detailPourClient(contrat.getId(), autreClientId).isEmpty());
        Optional<Contrat> propre = service.detailPourClient(contrat.getId(), clientId);
        assertTrue(propre.isPresent());
        assertEquals(contrat.getNumero(), propre.get().getNumero());
    }

    @Test
    void detailAvecUnIdentifiantInconnuEstVide() {
        assertTrue(service.detail(ID_INCONNU).isEmpty());
    }

    @Test
    void contratsDuClientContientLesContratsCrees() {
        Contrat contrat = creer();
        assertTrue(ids(service.contratsDuClient(clientId)).contains(contrat.getId()));
        assertFalse(ids(service.contratsDuClient(autreClientId)).contains(contrat.getId()));
    }

    @Test
    void rechercherParNumeroSansTenirCompteDeLaCasse() {
        Contrat contrat = creer();
        List<Contrat> trouves = service.rechercher(contrat.getNumero().toLowerCase(), null, null, null);
        assertEquals(Set.of(contrat.getId()), ids(trouves));
        assertEquals(Set.of(contrat.getId()), ids(service.rechercher("  " + contrat.getNumero() + " ", null, null, null)));
    }

    @Test
    void rechercherParNomEtPrenomDuClient() {
        Contrat contrat = creer();
        Utilisateur client = enBase(base -> base.find(Utilisateur.class, clientId));
        assertTrue(ids(service.rechercher(client.getNom().toUpperCase(), null, null, null)).contains(contrat.getId()));
        assertTrue(ids(service.rechercher(client.getPrenom(), null, null, null)).contains(contrat.getId()));
        assertTrue(ids(service.rechercher(client.getPrenom() + " " + client.getNom(), null, null, null))
                .contains(contrat.getId()));
    }

    @Test
    void rechercherParStatutTypeEtClient() {
        Contrat attente = creer();
        Contrat actif = creerActif();
        Set<Long> actifs = ids(service.rechercher(null, StatutContrat.ACTIF, typeId, clientId));
        assertTrue(actifs.contains(actif.getId()));
        assertFalse(actifs.contains(attente.getId()));
        Set<Long> enAttente = ids(service.rechercher("", StatutContrat.EN_ATTENTE, typeId, clientId));
        assertTrue(enAttente.contains(attente.getId()));
        assertFalse(enAttente.contains(actif.getId()));
        assertFalse(ids(service.rechercher(null, null, null, autreClientId)).contains(attente.getId()));
        assertFalse(ids(service.rechercher(null, null, ID_INCONNU, clientId)).contains(attente.getId()));
    }

    @Test
    void rechercherSansCritereRenvoieAuMoinsLesContratsCrees() {
        Contrat contrat = creer();
        assertTrue(ids(service.rechercher(null, null, null, null)).contains(contrat.getId()));
    }

    // ----- Contrat introuvable -----

    @Test
    void lesActionsSurUnIdentifiantInconnuLevent() {
        assertThrows(ContratIntrouvableException.class, () -> service.activer(ID_INCONNU, null));
        assertThrows(ContratIntrouvableException.class, () -> service.suspendre(ID_INCONNU, null));
        assertThrows(ContratIntrouvableException.class, () -> service.reprendre(ID_INCONNU, null));
        assertThrows(ContratIntrouvableException.class, () -> service.resilier(ID_INCONNU, null));
        assertThrows(ContratIntrouvableException.class, () -> service.expirer(ID_INCONNU, null, LocalDate.now()));
        assertThrows(ContratIntrouvableException.class,
                () -> service.modifier(ID_INCONNU, null, debut, fin, PRIME));
        assertThrows(ContratIntrouvableException.class,
                () -> service.renouveler(ID_INCONNU, null, fin.plusDays(1), fin.plusYears(1), PRIME));
        assertThrows(ContratIntrouvableException.class,
                () -> service.ajouterGarantie(ID_INCONNU, null, garantie1));
    }

    @Test
    void lExceptionPorteLIdentifiantDemande() {
        ContratIntrouvableException erreur = assertThrows(ContratIntrouvableException.class,
                () -> service.activer(ID_INCONNU, null));
        assertTrue(erreur.getMessage().contains(String.valueOf(ID_INCONNU)));
    }

    @Test
    void leServiceResteUtilisableApresUneErreur() {
        assertThrows(ContratIntrouvableException.class, () -> service.activer(ID_INCONNU, null));
        Contrat contrat = creer();
        assertEquals(StatutContrat.EN_ATTENTE, statutEnBase(contrat.getId()));
    }
}
