package j2e_assurance.service.typeassurance;

import j2e_assurance.dao.typeassurance.DonneesDeTestTypeAssurance;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.persistence.BaseDeTest;
import j2e_assurance.service.typeassurance.TypeAssuranceService.Suppression;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static j2e_assurance.dao.typeassurance.DonneesDeTestTypeAssurance.codeUnique;
import static j2e_assurance.dao.typeassurance.DonneesDeTestTypeAssurance.compterAssociations;
import static j2e_assurance.dao.typeassurance.DonneesDeTestTypeAssurance.compterTypesParNom;
import static j2e_assurance.dao.typeassurance.DonneesDeTestTypeAssurance.nomUnique;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Règles métier des types d'assurance et des garanties sur la base de test.
 * Tout ce que les tests créent porte un nom préfixé TEST-P2- et est supprimé après chaque test ;
 * aucune donnée existante n'est modifiée. Ignoré sans base de test (voir {@link BaseDeTest}).
 */
class TypeAssuranceServiceBaseTest extends BaseDeTest {

    private static final Long ID_INCONNU = Long.MAX_VALUE;

    private final TypeAssuranceService service = new TypeAssuranceService();

    @AfterEach
    void nettoyer() {
        try (EntityManager em = nouvelEntityManager()) {
            DonneesDeTestTypeAssurance.nettoyer(em);
        }
    }

    private Long creerGarantie(String etiquette) {
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long id = service.enregistrerGarantie(null,
                new FormulaireGarantie(nomUnique(etiquette), "Garantie de test"), erreurs);
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertNotNull(id);
        return id;
    }

    private static FormulaireTypeAssurance formulaire(String nom, String code, Long... garanties) {
        String[] ids = new String[garanties.length];
        for (int i = 0; i < garanties.length; i++) {
            ids[i] = String.valueOf(garanties[i]);
        }
        FormulaireTypeAssurance formulaire = new FormulaireTypeAssurance(nom, "Type de test", "250,50", code, ids);
        assertTrue(formulaire.valider().isEmpty());
        return formulaire;
    }

    private Long creerType(String etiquette, Long... garanties) {
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long id = service.enregistrerType(null, formulaire(nomUnique(etiquette), codeUnique(), garanties), erreurs);
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertNotNull(id);
        return id;
    }

    private static Set<Long> idsDesGaranties(TypeAssurance type) {
        return type.getGaranties().stream().map(Garantie::getId).collect(Collectors.toSet());
    }

    // ---------------------------------------------------------------- création et modification

    @Test
    void creerUnTypeAvecDeuxGarantiesRelitLAssociation() {
        Long g1 = creerGarantie("g1");
        Long g2 = creerGarantie("g2");
        String nom = nomUnique("type");
        String code = codeUnique();
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long id = service.enregistrerType(null, formulaire(nom, code, g1, g2), erreurs);

        assertTrue(erreurs.isEmpty());
        assertNotNull(id);
        TypeAssurance relu = service.trouverType(id);
        assertEquals(nom, relu.getNom());
        assertEquals(code, relu.getCode());
        assertEquals(0, new BigDecimal("250.50").compareTo(relu.getPrixBase()));
        assertTrue(relu.isActif());
        assertEquals(Set.of(g1, g2), idsDesGaranties(relu));
        try (EntityManager em = nouvelEntityManager()) {
            assertEquals(2, compterAssociations(em, id));
        }
        assertTrue(service.listerTypes().stream().anyMatch(t -> t.getId().equals(id)));
    }

    @Test
    void modifierLeNomEtRetirerDesGaranties() {
        Long g1 = creerGarantie("g1");
        Long g2 = creerGarantie("g2");
        Long id = creerType("type", g1, g2);
        String nouveauNom = nomUnique("renomme");
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerType(id, formulaire(nouveauNom, codeUnique(), g1), erreurs);

        assertEquals(id, resultat);
        assertTrue(erreurs.isEmpty());
        TypeAssurance relu = service.trouverType(id);
        assertEquals(nouveauNom, relu.getNom());
        assertEquals(Set.of(g1), idsDesGaranties(relu));

        assertEquals(id, service.enregistrerType(id, formulaire(nouveauNom, codeUnique()), erreurs));
        assertTrue(service.trouverType(id).getGaranties().isEmpty());
        try (EntityManager em = nouvelEntityManager()) {
            assertEquals(0, compterAssociations(em, id));
        }
        assertNotNull(service.trouverGarantie(g2));
    }

    @Test
    void modifierUnTypeSansChangerSonNomNiSonCodeEstAccepte() {
        Long id = creerType("type");
        TypeAssurance type = service.trouverType(id);
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerType(id, formulaire(type.getNom().toLowerCase(), type.getCode()), erreurs);

        assertEquals(id, resultat);
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertEquals(type.getNom().toLowerCase(), service.trouverType(id).getNom());
    }

    @Test
    void unNomDejaPrisEstRefuseSansTenirCompteDeLaCasse() {
        Long id = creerType("type");
        String nom = service.trouverType(id).getNom();
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerType(null, formulaire(nom.toLowerCase(), codeUnique()), erreurs);

        assertNull(resultat);
        assertTrue(erreurs.containsKey("nom"));
        try (EntityManager em = nouvelEntityManager()) {
            assertEquals(1, compterTypesParNom(em, nom));
        }
    }

    @Test
    void unCodeDejaPrisEstRefuse() {
        Long id = creerType("type");
        String code = service.trouverType(id).getCode();
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerType(null, formulaire(nomUnique("double"), code), erreurs);

        assertNull(resultat);
        assertTrue(erreurs.containsKey("code"));
        assertFalse(erreurs.containsKey("nom"));
    }

    @Test
    void uneGarantieCocheeInexistanteEstRefusee() {
        Long g1 = creerGarantie("g1");
        String nom = nomUnique("type");
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerType(null, formulaire(nom, codeUnique(), g1, ID_INCONNU), erreurs);

        assertNull(resultat);
        assertTrue(erreurs.containsKey("garanties"));
        try (EntityManager em = nouvelEntityManager()) {
            assertEquals(0, compterTypesParNom(em, nom));
        }
    }

    @Test
    void modifierUnTypeInconnuEstRefuse() {
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerType(ID_INCONNU, formulaire(nomUnique("type"), codeUnique()), erreurs);

        assertNull(resultat);
        assertTrue(erreurs.containsKey("id"));
    }

    @Test
    void uneErreurNEcritRienMemePourLesAutresChamps() {
        Long g1 = creerGarantie("g1");
        Long id = creerType("type", g1);
        TypeAssurance avant = service.trouverType(id);
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerType(id, formulaire(nomUnique("nouveau"), codeUnique(), ID_INCONNU), erreurs);

        assertNull(resultat);
        TypeAssurance apres = service.trouverType(id);
        assertEquals(avant.getNom(), apres.getNom());
        assertEquals(Set.of(g1), idsDesGaranties(apres));
    }

    // ---------------------------------------------------------------- activation

    @Test
    void activerEtDesactiverUnType() {
        Long id = creerType("type");

        assertTrue(service.changerActivation(id, false));
        assertFalse(service.trouverType(id).isActif());
        assertTrue(service.changerActivation(id, true));
        assertTrue(service.trouverType(id).isActif());
    }

    @Test
    void changerLActivationDUnIdInconnuRenvoieFaux() {
        assertFalse(service.changerActivation(ID_INCONNU, false));
        assertFalse(service.changerActivation(ID_INCONNU, true));
    }

    // ---------------------------------------------------------------- suppression d'un type

    @Test
    void supprimerUnTypeLibreRetireSesAssociations() {
        Long g1 = creerGarantie("g1");
        Long g2 = creerGarantie("g2");
        Long id = creerType("type", g1, g2);

        assertEquals(Suppression.SUPPRIMEE, service.supprimerType(id));

        assertNull(service.trouverType(id));
        try (EntityManager em = nouvelEntityManager()) {
            assertEquals(0, compterAssociations(em, id));
        }
        assertNotNull(service.trouverGarantie(g1));
        assertNotNull(service.trouverGarantie(g2));
    }

    @Test
    void supprimerUnTypeUtiliseParUnContratEstRefuse() {
        Long typeId = typeAvecContrat();
        assumeTrue(typeId != null, "Aucun contrat en base : cas non testable.");
        long associations;
        try (EntityManager em = nouvelEntityManager()) {
            associations = compterAssociations(em, typeId);
        }

        assertEquals(Suppression.UTILISEE, service.supprimerType(typeId));

        assertNotNull(service.trouverType(typeId));
        try (EntityManager em = nouvelEntityManager()) {
            assertEquals(associations, compterAssociations(em, typeId));
        }
    }

    @Test
    void supprimerUnTypeInconnuRenvoieIntrouvable() {
        assertEquals(Suppression.INTROUVABLE, service.supprimerType(ID_INCONNU));
    }

    /** Identifiant d'un type référencé par un contrat (lecture seule), ou null s'il n'y en a pas. */
    private Long typeAvecContrat() {
        try (EntityManager em = nouvelEntityManager()) {
            List<?> ids = em.createNativeQuery("SELECT type_assurance_id FROM contrats ORDER BY id")
                    .setMaxResults(1)
                    .getResultList();
            return ids.isEmpty() ? null : ((Number) ids.get(0)).longValue();
        }
    }

    // ---------------------------------------------------------------- garanties

    @Test
    void creerPuisModifierUneGarantie() {
        String nom = nomUnique("garantie");
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long id = service.enregistrerGarantie(null, new FormulaireGarantie(nom, "  Texte  "), erreurs);

        assertNotNull(id);
        assertTrue(erreurs.isEmpty());
        Garantie creee = service.trouverGarantie(id);
        assertEquals(nom, creee.getNom());
        assertEquals("Texte", creee.getDescription());
        assertTrue(service.listerGaranties().stream().anyMatch(g -> g.getId().equals(id)));

        String nouveauNom = nomUnique("renommee");
        assertEquals(id, service.enregistrerGarantie(id, new FormulaireGarantie(nouveauNom, null), erreurs));
        Garantie modifiee = service.trouverGarantie(id);
        assertEquals(nouveauNom, modifiee.getNom());
        assertNull(modifiee.getDescription());
    }

    @Test
    void unNomDeGarantieDejaPrisEstRefuseSansTenirCompteDeLaCasse() {
        Long id = creerGarantie("garantie");
        String nom = service.trouverGarantie(id).getNom();
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerGarantie(null, new FormulaireGarantie(nom.toLowerCase(), null), erreurs);

        assertNull(resultat);
        assertTrue(erreurs.containsKey("nom"));
        assertEquals(1, service.listerGaranties().stream().filter(g -> g.getNom().equalsIgnoreCase(nom)).count());
    }

    @Test
    void modifierUneGarantieSansChangerSonNomEstAccepte() {
        Long id = creerGarantie("garantie");
        String nom = service.trouverGarantie(id).getNom();
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerGarantie(id, new FormulaireGarantie(nom.toLowerCase(), "Autre"), erreurs);

        assertEquals(id, resultat);
        assertTrue(erreurs.isEmpty());
        assertEquals("Autre", service.trouverGarantie(id).getDescription());
    }

    @Test
    void modifierUneGarantieInconnueEstRefuse() {
        Map<String, String> erreurs = new LinkedHashMap<>();

        Long resultat = service.enregistrerGarantie(ID_INCONNU, new FormulaireGarantie(nomUnique("g"), null), erreurs);

        assertNull(resultat);
        assertTrue(erreurs.containsKey("id"));
    }

    @Test
    void trouverUneGarantieInconnueRenvoieNull() {
        assertNull(service.trouverGarantie(ID_INCONNU));
        assertNull(service.trouverType(ID_INCONNU));
    }

    @Test
    void supprimerUneGarantieProposeeParUnTypeEstRefuse() {
        Long garantie = creerGarantie("garantie");
        Long typeId = creerType("type", garantie);

        assertEquals(Suppression.UTILISEE, service.supprimerGarantie(garantie));

        assertNotNull(service.trouverGarantie(garantie));
        assertEquals(Set.of(garantie), idsDesGaranties(service.trouverType(typeId)));
    }

    @Test
    void supprimerUneGarantieLibreReussit() {
        Long garantie = creerGarantie("garantie");

        assertEquals(Suppression.SUPPRIMEE, service.supprimerGarantie(garantie));

        assertNull(service.trouverGarantie(garantie));
    }

    @Test
    void uneGarantieRedevientSupprimableQuandLeTypeNeLaProposePlus() {
        Long garantie = creerGarantie("garantie");
        Long typeId = creerType("type", garantie);
        assertEquals(Suppression.UTILISEE, service.supprimerGarantie(garantie));

        Map<String, String> erreurs = new LinkedHashMap<>();
        service.enregistrerType(typeId, formulaire(service.trouverType(typeId).getNom(),
                service.trouverType(typeId).getCode()), erreurs);

        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertEquals(Suppression.SUPPRIMEE, service.supprimerGarantie(garantie));
    }

    @Test
    void supprimerUneGarantieInconnueRenvoieIntrouvable() {
        assertEquals(Suppression.INTROUVABLE, service.supprimerGarantie(ID_INCONNU));
    }
}
