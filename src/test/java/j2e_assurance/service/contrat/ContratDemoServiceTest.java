package j2e_assurance.service.contrat;

import j2e_assurance.dto.contrat.ContratForm;
import j2e_assurance.dto.contrat.ContratVue;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.service.contrat.demo.ContratDemoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ContratDemoServiceTest {
    private ContratDemoService service;

    @BeforeEach
    void setUp() {
        service = new ContratDemoService();
    }

    @Test
    void rechercheParClientTypeNumeroEtStatut() {
        assertEquals(2, service.rechercher("Ryan", null).size());
        assertEquals(1, service.rechercher("habitation", null).size());
        assertEquals(1, service.rechercher("1042", StatutContrat.ACTIF).size());
        assertTrue(service.rechercher("1042", StatutContrat.EN_ATTENTE).isEmpty());
    }

    @Test
    void creeUnContratEnAttenteAvecGarantiesDedoublonnees() {
        ContratVue cree = service.creer(formulaire(" auto-2027-9001 ",
                "Responsabilité civile, Assistance, assistance"));

        assertEquals("AUTO-2027-9001", cree.getNumero());
        assertEquals(StatutContrat.EN_ATTENTE, cree.getStatut());
        assertEquals(2, cree.getGaranties().size());
    }

    @Test
    void refuseUnNumeroDejaUtilise() {
        ContratForm doublon = new ContratForm("AUTO-2026-1042", "Autre Client",
                "Automobile", "2027-01-01", "2027-12-31", "600", "Vol");

        assertThrows(IllegalArgumentException.class, () -> service.creer(doublon));
    }

    @Test
    void neModifieQueLesContratsEnAttente() {
        ContratForm modification = formulaire("VOY-2027-0007", "Assistance");

        ContratVue modifie = service.modifier(3L, modification);
        assertEquals("Ryan Martin", modifie.getClientNom());
        assertThrows(IllegalStateException.class,
                () -> service.modifier(1L, formulaire("AUTO-2026-1042", "Vol")));
    }

    @Test
    void appliqueLesTransitionsEtRefuseCellesInterdites() {
        service.changerStatut(1L, StatutContrat.SUSPENDU);
        assertEquals(StatutContrat.SUSPENDU, service.trouver(1L).orElseThrow().getStatut());
        service.changerStatut(1L, StatutContrat.ACTIF);
        service.changerStatut(1L, StatutContrat.RESILIE);

        assertThrows(IllegalStateException.class,
                () -> service.changerStatut(1L, StatutContrat.ACTIF));
    }

    @Test
    void renouvelleEnConservantLeLienEtBloqueUnSecondRenouvellement() {
        ContratForm renouvellement = new ContratForm("AUTO-2027-1042", "Ryan Martin",
                "Automobile", "2027-01-15", "2028-01-14", "700,00",
                "Responsabilité civile, Assistance");

        ContratVue nouveau = service.renouveler(1L, renouvellement);

        assertEquals(StatutContrat.EN_ATTENTE, nouveau.getStatut());
        assertEquals("AUTO-2026-1042", nouveau.getNumeroContratPrecedent());
        assertThrows(IllegalStateException.class,
                () -> service.renouveler(1L, new ContratForm("AUTO-2028-1042", "Ryan Martin",
                        "Automobile", "2028-01-15", "2029-01-14", "720", "Assistance")));
    }

    @Test
    void valideTousLesChampsDuFormulaire() {
        ContratForm invalide = new ContratForm("!", "", "", "2027-05-10",
                "2027-05-01", "-4,123", "");

        Map<String, String> erreurs = invalide.valider();

        assertAll(
                () -> assertTrue(erreurs.containsKey("numero")),
                () -> assertTrue(erreurs.containsKey("clientNom")),
                () -> assertTrue(erreurs.containsKey("typeAssurance")),
                () -> assertTrue(erreurs.containsKey("dateFin")),
                () -> assertTrue(erreurs.containsKey("prime"))
        );
    }

    private ContratForm formulaire(String numero, String garanties) {
        return new ContratForm(numero, "Ryan Martin", "Automobile",
                "2027-06-01", "2028-05-31", "750,00", garanties);
    }
}
