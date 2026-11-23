package j2e_assurance.model.contrat;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.model.utilisateur.Utilisateur;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests des règles métier de {@link Contrat}, sans base de données. */
class ContratTest {

    private static final LocalDate DEBUT = LocalDate.of(2026, 1, 1);
    private static final LocalDate FIN = LocalDate.of(2026, 12, 31);
    private static final BigDecimal PRIME = new BigDecimal("480.00");

    private Utilisateur client;
    private TypeAssurance type;
    private Garantie vol;
    private Garantie incendie;
    private Garantie horsType;

    @BeforeEach
    void preparer() {
        client = new Utilisateur("Martin", "Sophie");
        type = new TypeAssurance("Habitation", "Logement", new BigDecimal("220.00"));
        type.setId(10L);
        vol = garantie(1L, "Vol");
        incendie = garantie(2L, "Incendie");
        horsType = garantie(3L, "Assistance");
        type.ajouterGarantie(vol);
        type.ajouterGarantie(incendie);
    }

    private static Garantie garantie(Long id, String nom) {
        Garantie garantie = new Garantie(nom, "Description " + nom);
        garantie.setId(id);
        return garantie;
    }

    private Contrat nouveau() {
        return new Contrat("ctr-2026-000001", DEBUT, FIN, PRIME, client, type);
    }

    private Contrat actif() {
        Contrat contrat = nouveau();
        contrat.activer();
        return contrat;
    }

    // ----- Constructeur -----

    @Test
    void constructeurPoseLesValeursEtLeStatutEnAttente() {
        Contrat contrat = nouveau();
        assertEquals("CTR-2026-000001", contrat.getNumero());
        assertEquals(DEBUT, contrat.getDateDebut());
        assertEquals(FIN, contrat.getDateFin());
        assertEquals(PRIME, contrat.getPrime());
        assertSame(client, contrat.getClient());
        assertSame(type, contrat.getTypeAssurance());
        assertEquals(StatutContrat.EN_ATTENTE, contrat.getStatut());
        assertTrue(contrat.getGaranties().isEmpty());
        assertNull(contrat.getContratPrecedent());
        assertTrue(contrat.isModifiable());
        assertTrue(contrat.isEnCours());
    }

    @Test
    void constructeurRefuseUneFinNonPosterieureAuDebut() {
        assertThrows(IllegalArgumentException.class,
                () -> new Contrat("CTR-1", FIN, DEBUT, PRIME, client, type));
        assertThrows(IllegalArgumentException.class,
                () -> new Contrat("CTR-1", DEBUT, DEBUT, PRIME, client, type));
    }

    @Test
    void constructeurRefuseUnePrimeNulleOuNegative() {
        assertThrows(IllegalArgumentException.class,
                () -> new Contrat("CTR-1", DEBUT, FIN, BigDecimal.ZERO, client, type));
        assertThrows(IllegalArgumentException.class,
                () -> new Contrat("CTR-1", DEBUT, FIN, new BigDecimal("-5.00"), client, type));
    }

    @Test
    void constructeurRefuseUnNumeroVideOuTropLong() {
        assertThrows(IllegalArgumentException.class,
                () -> new Contrat(null, DEBUT, FIN, PRIME, client, type));
        assertThrows(IllegalArgumentException.class,
                () -> new Contrat("   ", DEBUT, FIN, PRIME, client, type));
        assertThrows(IllegalArgumentException.class,
                () -> new Contrat("A".repeat(51), DEBUT, FIN, PRIME, client, type));
    }

    @Test
    void constructeurNormaliseLeNumero() {
        Contrat contrat = new Contrat("  ctr-abc  ", DEBUT, FIN, PRIME, client, type);
        assertEquals("CTR-ABC", contrat.getNumero());
    }

    @Test
    void constructeurRefuseLesValeursAbsentes() {
        assertThrows(NullPointerException.class, () -> new Contrat("CTR-1", null, FIN, PRIME, client, type));
        assertThrows(NullPointerException.class, () -> new Contrat("CTR-1", DEBUT, null, PRIME, client, type));
        assertThrows(NullPointerException.class, () -> new Contrat("CTR-1", DEBUT, FIN, null, client, type));
        assertThrows(NullPointerException.class,
                () -> new Contrat("CTR-1", DEBUT, FIN, PRIME, null, type));
        assertThrows(NullPointerException.class,
                () -> new Contrat("CTR-1", DEBUT, FIN, PRIME, client, (TypeAssurance) null));
    }

    @Test
    void constructeurParIdentifiantDeTypeFabriqueUneReference() {
        Contrat contrat = new Contrat("CTR-1", DEBUT, FIN, PRIME, client, 42L);
        assertEquals(42L, contrat.getTypeAssuranceId());
        assertThrows(IllegalArgumentException.class, () -> new Contrat("CTR-1", DEBUT, FIN, PRIME, client, (Long) null));
        assertThrows(IllegalArgumentException.class, () -> new Contrat("CTR-1", DEBUT, FIN, PRIME, client, 0L));
    }

    @Test
    void getTypeAssuranceIdDonneLIdentifiantDuType() {
        assertEquals(10L, nouveau().getTypeAssuranceId());
        assertNull(new Contrat().getTypeAssuranceId());
    }

    // ----- Modification -----

    @Test
    void modifierChangeLaPeriodeEtLaPrimeQuandEnAttente() {
        Contrat contrat = nouveau();
        contrat.modifier(LocalDate.of(2026, 2, 1), LocalDate.of(2027, 1, 31), new BigDecimal("500.00"));
        assertEquals(LocalDate.of(2026, 2, 1), contrat.getDateDebut());
        assertEquals(LocalDate.of(2027, 1, 31), contrat.getDateFin());
        assertEquals(new BigDecimal("500.00"), contrat.getPrime());
    }

    @Test
    void modifierEstRefuseHorsEnAttente() {
        Contrat contrat = actif();
        assertThrows(IllegalStateException.class,
                () -> contrat.modifier(DEBUT, FIN, new BigDecimal("500.00")));
        assertEquals(PRIME, contrat.getPrime());
    }

    @Test
    void modifierRefuseUnePeriodeOuUnePrimeInvalideSansRienChanger() {
        Contrat contrat = nouveau();
        assertThrows(IllegalArgumentException.class, () -> contrat.modifier(FIN, DEBUT, PRIME));
        assertThrows(IllegalArgumentException.class, () -> contrat.modifier(DEBUT, FIN, BigDecimal.ZERO));
        assertEquals(DEBUT, contrat.getDateDebut());
        assertEquals(FIN, contrat.getDateFin());
        assertEquals(PRIME, contrat.getPrime());
    }

    // ----- Garanties -----

    @Test
    void ajouterGarantieDuTypeReussit() {
        Contrat contrat = nouveau();
        contrat.ajouterGarantie(vol);
        contrat.ajouterGarantie(incendie);
        assertEquals(2, contrat.getGaranties().size());
        assertEquals("Incendie", contrat.getGarantiesTriees().get(0).getNom());
        assertEquals("Vol", contrat.getGarantiesTriees().get(1).getNom());
    }

    @Test
    void ajouterGarantieHorsTypeEstRefusee() {
        Contrat contrat = nouveau();
        assertThrows(IllegalArgumentException.class, () -> contrat.ajouterGarantie(horsType));
        assertTrue(contrat.getGaranties().isEmpty());
    }

    @Test
    void ajouterGarantieEnDoubleEstRefusee() {
        Contrat contrat = nouveau();
        contrat.ajouterGarantie(vol);
        assertThrows(IllegalStateException.class, () -> contrat.ajouterGarantie(garantie(1L, "Vol")));
        assertEquals(1, contrat.getGaranties().size());
    }

    @Test
    void retirerGarantiePresenteReussitEtAbsenteEstRefusee() {
        Contrat contrat = nouveau();
        contrat.ajouterGarantie(vol);
        contrat.ajouterGarantie(incendie);
        contrat.retirerGarantie(vol);
        assertEquals(java.util.Set.of(incendie), contrat.getGaranties());
        assertThrows(IllegalStateException.class, () -> contrat.retirerGarantie(vol));
    }

    @Test
    void retirerLaDerniereGarantieEstRefuse() {
        Contrat contrat = nouveau();
        contrat.ajouterGarantie(vol);
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> contrat.retirerGarantie(vol));
        assertTrue(e.getMessage().contains("dernière garantie"), e.getMessage());
        assertEquals(java.util.Set.of(vol), contrat.getGaranties());
    }

    @Test
    void garantiesFigeesQuandResilie() {
        Contrat contrat = actif();
        contrat.ajouterGarantie(vol);
        contrat.resilier();
        assertThrows(IllegalStateException.class, () -> contrat.ajouterGarantie(incendie));
        assertThrows(IllegalStateException.class, () -> contrat.retirerGarantie(vol));
        assertEquals(1, contrat.getGaranties().size());
    }

    @Test
    void garantiesFigeesQuandExpire() {
        Contrat contrat = actif();
        contrat.ajouterGarantie(vol);
        contrat.expirer(FIN.plusDays(1));
        assertThrows(IllegalStateException.class, () -> contrat.ajouterGarantie(incendie));
        assertThrows(IllegalStateException.class, () -> contrat.retirerGarantie(vol));
    }

    @Test
    void garantiesModifiablesQuandActifOuSuspendu() {
        Contrat contrat = actif();
        contrat.ajouterGarantie(vol);
        contrat.suspendre();
        contrat.ajouterGarantie(incendie);
        contrat.retirerGarantie(vol);
        assertEquals(1, contrat.getGaranties().size());
    }

    // ----- Statuts -----

    @Test
    void cycleDeVieNormal() {
        Contrat contrat = nouveau();
        contrat.activer();
        assertEquals(StatutContrat.ACTIF, contrat.getStatut());
        assertFalse(contrat.isModifiable());
        contrat.suspendre();
        assertEquals(StatutContrat.SUSPENDU, contrat.getStatut());
        contrat.reprendre();
        assertEquals(StatutContrat.ACTIF, contrat.getStatut());
        contrat.resilier();
        assertEquals(StatutContrat.RESILIE, contrat.getStatut());
        assertFalse(contrat.isEnCours());
    }

    @Test
    void transitionsInterditesLeveUneIllegalStateException() {
        assertThrows(IllegalStateException.class, () -> nouveau().suspendre());
        Contrat actif = actif();
        assertThrows(IllegalStateException.class, actif::activer);
        Contrat resilie = actif();
        resilie.resilier();
        assertThrows(IllegalStateException.class, resilie::activer);
        assertThrows(IllegalStateException.class, resilie::suspendre);
    }

    @Test
    void reprendreEstRefuseHorsSuspendu() {
        assertThrows(IllegalStateException.class, () -> nouveau().reprendre());
        Contrat actif = actif();
        assertThrows(IllegalStateException.class, actif::reprendre);
    }

    @Test
    void resilierDepuisEnAttenteEstPossible() {
        Contrat contrat = nouveau();
        contrat.resilier();
        assertEquals(StatutContrat.RESILIE, contrat.getStatut());
        assertFalse(contrat.isEnCours());
    }

    @Test
    void resilierUnRenouvellementEnAttenteLeDetacheDeLAncienContrat() {
        Contrat precedent = actif();
        precedent.ajouterGarantie(vol);
        Contrat suite = precedent.renouveler("CTR-S", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME);
        suite.resilier();
        assertEquals(StatutContrat.RESILIE, suite.getStatut());
        assertNull(suite.getContratPrecedent());
    }

    @Test
    void resilierUnRenouvellementActiveGardeLeLien() {
        Contrat precedent = actif();
        precedent.ajouterGarantie(vol);
        Contrat suite = precedent.renouveler("CTR-S", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME);
        suite.activer();
        suite.resilier();
        assertSame(precedent, suite.getContratPrecedent());
    }

    @Test
    void resilierDepuisSuspenduEstPossible() {
        Contrat contrat = actif();
        contrat.suspendre();
        contrat.resilier();
        assertEquals(StatutContrat.RESILIE, contrat.getStatut());
    }

    @Test
    void expirerEstRefuseTantQueLaFinNEstPasPassee() {
        Contrat contrat = actif();
        assertThrows(IllegalStateException.class, () -> contrat.expirer(FIN));
        assertThrows(IllegalStateException.class, () -> contrat.expirer(FIN.minusDays(10)));
        assertEquals(StatutContrat.ACTIF, contrat.getStatut());
    }

    @Test
    void expirerReussitLeLendemainDeLaFin() {
        Contrat contrat = actif();
        contrat.expirer(FIN.plusDays(1));
        assertEquals(StatutContrat.EXPIRE, contrat.getStatut());
        assertFalse(contrat.isEnCours());
    }

    @Test
    void expirerEstRefuseDepuisEnAttente() {
        Contrat contrat = nouveau();
        assertThrows(IllegalStateException.class, () -> contrat.expirer(FIN.plusDays(1)));
    }

    // ----- Renouvellement -----

    private static final LocalDate NOUVEAU_DEBUT = FIN.plusDays(1);
    private static final LocalDate NOUVELLE_FIN = FIN.plusYears(1);
    private static final BigDecimal NOUVELLE_PRIME = new BigDecimal("510.00");

    @Test
    void renouvelerDepuisActifCopieClientTypeEtGaranties() {
        Contrat contrat = actif();
        contrat.ajouterGarantie(vol);
        contrat.ajouterGarantie(incendie);
        Contrat suite = contrat.renouveler("ctr-suite", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME);
        assertEquals("CTR-SUITE", suite.getNumero());
        assertEquals(StatutContrat.EN_ATTENTE, suite.getStatut());
        assertSame(client, suite.getClient());
        assertSame(type, suite.getTypeAssurance());
        assertSame(contrat, suite.getContratPrecedent());
        assertEquals(contrat.getGaranties(), suite.getGaranties());
        assertEquals(NOUVEAU_DEBUT, suite.getDateDebut());
        assertEquals(NOUVELLE_FIN, suite.getDateFin());
        assertEquals(NOUVELLE_PRIME, suite.getPrime());
    }

    @Test
    void renouvelerNeRecopiePasUneGarantieQueLeTypeNeProposePlus() {
        Contrat contrat = actif();
        contrat.ajouterGarantie(vol);
        contrat.ajouterGarantie(incendie);
        type.retirerGarantie(vol);
        Contrat suite = contrat.renouveler("CTR-SUITE", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME);
        assertEquals(java.util.Set.of(incendie), suite.getGaranties());
        assertEquals(2, contrat.getGaranties().size());
    }

    @Test
    void renouvelerEstRefuseSiAucuneGarantieNEstEncoreProposee() {
        Contrat contrat = actif();
        contrat.ajouterGarantie(vol);
        type.retirerGarantie(vol);
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> contrat.renouveler("CTR-SUITE", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME));
        assertTrue(e.getMessage().contains("créez un nouveau contrat"), e.getMessage());
        assertNull(contrat.getContratPrecedent());
    }

    @Test
    void renouvelerNeDonnePasLeMemeEnsembleDeGaranties() {
        Contrat contrat = actif();
        contrat.ajouterGarantie(vol);
        Contrat suite = contrat.renouveler("CTR-SUITE", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME);
        suite.ajouterGarantie(incendie);
        assertEquals(1, contrat.getGaranties().size());
        assertEquals(2, suite.getGaranties().size());
    }

    @Test
    void renouvelerDepuisExpireReussit() {
        Contrat contrat = actif();
        contrat.ajouterGarantie(vol);
        contrat.expirer(FIN.plusDays(1));
        Contrat suite = contrat.renouveler("CTR-SUITE", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME);
        assertSame(contrat, suite.getContratPrecedent());
        assertEquals(StatutContrat.EN_ATTENTE, suite.getStatut());
    }

    @Test
    void renouvelerEstRefuseDepuisEnAttenteSuspenduEtResilie() {
        assertThrows(IllegalStateException.class,
                () -> nouveau().renouveler("CTR-S", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME));
        Contrat suspendu = actif();
        suspendu.suspendre();
        assertThrows(IllegalStateException.class,
                () -> suspendu.renouveler("CTR-S", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME));
        Contrat resilie = actif();
        resilie.resilier();
        assertThrows(IllegalStateException.class,
                () -> resilie.renouveler("CTR-S", NOUVEAU_DEBUT, NOUVELLE_FIN, NOUVELLE_PRIME));
    }

    @Test
    void renouvelerEstRefuseSiLeDebutNEstPasApresLaFin() {
        Contrat contrat = actif();
        assertThrows(IllegalArgumentException.class,
                () -> contrat.renouveler("CTR-S", FIN, NOUVELLE_FIN, NOUVELLE_PRIME));
        assertThrows(IllegalArgumentException.class,
                () -> contrat.renouveler("CTR-S", FIN.minusDays(5), NOUVELLE_FIN, NOUVELLE_PRIME));
    }

    @Test
    void renouvelerRefuseUnePrimeInvalideOuUneFinAvantLeDebut() {
        Contrat contrat = actif();
        assertThrows(IllegalArgumentException.class,
                () -> contrat.renouveler("CTR-S", NOUVEAU_DEBUT, NOUVELLE_FIN, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> contrat.renouveler("CTR-S", NOUVEAU_DEBUT, NOUVEAU_DEBUT, NOUVELLE_PRIME));
    }
}
