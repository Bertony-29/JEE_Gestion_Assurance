package j2e_assurance.service.typeassurance;

import static j2e_assurance.repository.typeassurance.DonneesDeTestTypeAssurance.codeUnique;
import static j2e_assurance.repository.typeassurance.DonneesDeTestTypeAssurance.compterAssociations;
import static j2e_assurance.repository.typeassurance.DonneesDeTestTypeAssurance.compterTypesParNom;
import static j2e_assurance.repository.typeassurance.DonneesDeTestTypeAssurance.nomUnique;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import j2e_assurance.dto.typeassurance.FormulaireGarantie;
import j2e_assurance.dto.typeassurance.FormulaireTypeAssurance;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.repository.typeassurance.DonneesDeTestTypeAssurance;
import j2e_assurance.service.typeassurance.TypeAssuranceService.Suppression;
import j2e_assurance.support.BaseLocale;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Règles métier des types d'assurance et des garanties sur la base de test locale, avec de vraies transactions
 * validées (pas de {@code @Transactional} sur la classe). Tout ce que les tests créent porte un nom préfixé
 * {@code TEST-P2-} et est supprimé après chaque test ; aucune donnée existante n'est modifiée. Ignoré sans base de
 * test (voir {@link BaseLocale}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@BaseLocale
class TypeAssuranceServiceBaseTest {

    private static final Long ID_INCONNU = Long.MAX_VALUE;

    @Autowired
    private TypeAssuranceService service;

    @Autowired
    private PlatformTransactionManager gestionnaire;

    @PersistenceContext
    private EntityManager em;

    @AfterEach
    void nettoyer() {
        new TransactionTemplate(gestionnaire).executeWithoutResult(
                statut -> DonneesDeTestTypeAssurance.nettoyer(em));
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

    private long associations(Long typeId) {
        return compterAssociations(em, typeId);
    }

    private long typesNommes(String nom) {
        return compterTypesParNom(em, nom);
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
        assertEquals(2, associations(id));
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
        assertEquals(0, associations(id));
        assertNotNull(service.trouverGarantie(g2));
    }

    @Test
    void retirerUneGarantieCouverteParUnContratDuTypeEstRefuse() {
        Long g1 = creerGarantie("couverte");
        Long g2 = creerGarantie("libre");
        Long id = creerType("type", g1, g2);
        Long contratId = creerContratDeTest(id, g1);
        assumeTrue(contratId != null, "Aucun client en base : cas non testable.");
        try {
            Map<String, String> erreurs = new LinkedHashMap<>();

            assertNull(service.enregistrerType(id, formulaire(nomUnique("retrait"), codeUnique(), g2), erreurs));

            assertTrue(erreurs.get("garanties").contains("1 contrat"), erreurs.toString());
            assertEquals(Set.of(g1, g2), idsDesGaranties(service.trouverType(id)));

            erreurs.clear();
            assertEquals(id, service.enregistrerType(id, formulaire(nomUnique("retrait"), codeUnique(), g1), erreurs));
            assertEquals(Set.of(g1), idsDesGaranties(service.trouverType(id)));
        } finally {
            supprimerContratDeTest(contratId);
        }
    }

    /** Crée en base un contrat de test du type, couvrant la garantie ; null s'il n'y a aucun client. */
    private Long creerContratDeTest(Long typeId, Long garantieId) {
        return new TransactionTemplate(gestionnaire).execute(statut -> {
            List<?> clients = em.createNativeQuery("SELECT id FROM utilisateurs ORDER BY id")
                    .setMaxResults(1)
                    .getResultList();
            if (clients.isEmpty()) {
                return null;
            }
            Number contratId = (Number) em.createNativeQuery("INSERT INTO contrats (numero, date_debut, date_fin,"
                            + " prime, statut, client_id, type_assurance_id) VALUES (:numero, DATE '2026-01-01',"
                            + " DATE '2026-12-31', 100, 'ACTIF', :client, :type) RETURNING id")
                    .setParameter("numero", codeUnique())
                    .setParameter("client", ((Number) clients.get(0)).longValue())
                    .setParameter("type", typeId)
                    .getSingleResult();
            em.createNativeQuery("INSERT INTO contrat_garanties (contrat_id, garantie_id) VALUES (:c, :g)")
                    .setParameter("c", contratId.longValue())
                    .setParameter("g", garantieId)
                    .executeUpdate();
            return contratId.longValue();
        });
    }

    private void supprimerContratDeTest(Long contratId) {
        new TransactionTemplate(gestionnaire).executeWithoutResult(statut ->
                em.createNativeQuery("DELETE FROM contrats WHERE id = :id").setParameter("id", contratId)
                        .executeUpdate());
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
        assertEquals(1, typesNommes(nom));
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
        assertEquals(0, typesNommes(nom));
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
        assertEquals(0, associations(id));
        assertNotNull(service.trouverGarantie(g1));
        assertNotNull(service.trouverGarantie(g2));
    }

    @Test
    void supprimerUnTypeUtiliseParUnContratEstRefuse() {
        Long typeId = typeAvecContrat();
        assumeTrue(typeId != null, "Aucun contrat en base : cas non testable.");
        long avant = associations(typeId);

        assertEquals(Suppression.UTILISEE, service.supprimerType(typeId));

        assertNotNull(service.trouverType(typeId));
        assertEquals(avant, associations(typeId));
    }

    @Test
    void supprimerUnTypeInconnuRenvoieIntrouvable() {
        assertEquals(Suppression.INTROUVABLE, service.supprimerType(ID_INCONNU));
    }

    /** Identifiant d'un type référencé par un contrat (lecture seule), ou null s'il n'y en a pas. */
    private Long typeAvecContrat() {
        List<?> ids = em.createNativeQuery("SELECT type_assurance_id FROM contrats ORDER BY id")
                .setMaxResults(1)
                .getResultList();
        return ids.isEmpty() ? null : ((Number) ids.get(0)).longValue();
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
