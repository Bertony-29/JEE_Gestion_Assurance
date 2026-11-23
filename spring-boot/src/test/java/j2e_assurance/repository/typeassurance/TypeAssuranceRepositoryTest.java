package j2e_assurance.repository.typeassurance;

import static j2e_assurance.repository.typeassurance.DonneesDeTestTypeAssurance.codeUnique;
import static j2e_assurance.repository.typeassurance.DonneesDeTestTypeAssurance.compterAssociations;
import static j2e_assurance.repository.typeassurance.DonneesDeTestTypeAssurance.nomUnique;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.support.BaseLocale;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Lecture et écriture des types d'assurance et des garanties sur la base de test (script sql/02 joué). Chaque test
 * s'exécute dans une transaction annulée à sa fin : rien de ce que les tests créent ne reste en base. Les noms
 * créés sont tout de même préfixés TEST-P2-. Ignoré sans base de test (voir {@link BaseLocale}).
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@BaseLocale
class TypeAssuranceRepositoryTest {

    @Autowired
    private TypeAssuranceRepository types;

    @Autowired
    private GarantieRepository garanties;

    @Autowired
    private EntityManager em;

    /** Écrit une garantie, force l'écriture en base et vide le contexte ; renvoie son identifiant. */
    private Long creerGarantie(String nom) {
        Garantie garantie = garanties.saveAndFlush(new Garantie(nom, "Garantie de test"));
        em.clear();
        return garantie.getId();
    }

    /** Écrit un type (avec ses garanties), force l'écriture en base et vide le contexte ; renvoie son identifiant. */
    private Long creerType(String nom, String code, boolean actif, Long... garantieIds) {
        TypeAssurance type = new TypeAssurance(nom, "Type de test", new BigDecimal("123.45"));
        type.setCode(code);
        type.setActif(actif);
        for (Long id : garantieIds) {
            type.ajouterGarantie(em.getReference(Garantie.class, id));
        }
        types.saveAndFlush(type);
        em.clear();
        return type.getId();
    }

    @Test
    void lesTypesActifsChargentLeursGaranties() {
        List<TypeAssurance> actifs = types.trouverActifs();
        assertNotNull(actifs);
        for (TypeAssurance type : actifs) {
            type.getGaranties().forEach(garantie -> assertNotNull(garantie.getNom()));
            assertEquals(type.getId(), types.trouverParNom(type.getNom()).getId());
        }
    }

    @Test
    void lesGarantiesSontRetrouveesParLeurNom() {
        for (Garantie garantie : garanties.trouverToutesTriees()) {
            assertTrue(garanties.nomExisteDeja(garantie.getNom()));
        }
    }

    @Test
    void unTypeCreeAvecDeuxGarantiesRetrouveSonAssociation() {
        Long g1 = creerGarantie(nomUnique("g1"));
        Long g2 = creerGarantie(nomUnique("g2"));
        Long typeId = creerType(nomUnique("type"), codeUnique(), true, g1, g2);

        TypeAssurance relu = types.findById(typeId).orElseThrow();
        assertEquals(Set.of(g1, g2), relu.getGaranties().stream().map(Garantie::getId).collect(Collectors.toSet()));
        assertEquals(2, compterAssociations(em, typeId));
        Garantie premiere = em.find(Garantie.class, g1);
        assertTrue(relu.proposeGarantie(premiere));
        assertEquals(0, new BigDecimal("123.45").compareTo(relu.getPrixBase()));
        assertTrue(relu.isActif());
    }

    @Test
    void trouverParNomEtParCodeRetrouventLeType() {
        String nom = nomUnique("type");
        String code = codeUnique();
        Long typeId = creerType(nom, code, true);

        assertEquals(typeId, types.trouverParNom(nom).getId());
        assertEquals(typeId, types.trouverParCode(code).getId());
        assertTrue(types.nomExisteDeja(nom));
        assertNull(types.trouverParNom(nom + "-absent"));
        assertNull(types.trouverParCode("ABSENT_" + code));
        assertFalse(types.nomExisteDeja(nom + "-absent"));
    }

    @Test
    void nomPrisParUnAutreIgnoreLaCasseEtLeTypeExclu() {
        String nom = nomUnique("type");
        Long typeId = creerType(nom, null, true);

        assertTrue(types.nomPrisParUnAutre(nom, null));
        assertTrue(types.nomPrisParUnAutre(nom.toLowerCase(), null));
        assertTrue(types.nomPrisParUnAutre(nom.toUpperCase(), -5L));
        assertFalse(types.nomPrisParUnAutre(nom, typeId));
        assertFalse(types.nomPrisParUnAutre(nom.toLowerCase(), typeId));
        assertFalse(types.nomPrisParUnAutre(nom + "-autre", null));
    }

    @Test
    void codePrisParUnAutreDistingueLeTypeExclu() {
        String code = codeUnique();
        Long typeId = creerType(nomUnique("type"), code, true);

        assertTrue(types.codePrisParUnAutre(code, null));
        assertFalse(types.codePrisParUnAutre(code, typeId));
        assertFalse(types.codePrisParUnAutre(code + "_X", null));
    }

    @Test
    void lesTypesActifsExcluentLesTypesDesactives() {
        Long actif = creerType(nomUnique("actif"), null, true);
        Long inactif = creerType(nomUnique("inactif"), null, false);

        Set<Long> idsActifs = types.trouverActifs().stream().map(TypeAssurance::getId).collect(Collectors.toSet());
        assertTrue(idsActifs.contains(actif));
        assertFalse(idsActifs.contains(inactif));
        Set<Long> tous = types.trouverTousTries().stream().map(TypeAssurance::getId).collect(Collectors.toSet());
        assertTrue(tous.contains(actif));
        assertTrue(tous.contains(inactif));
    }

    @Test
    void uneModificationEstRelueApresEcriture() {
        Long typeId = creerType(nomUnique("avant"), null, true);
        String nouveauNom = nomUnique("apres");

        TypeAssurance type = types.findById(typeId).orElseThrow();
        type.setNom(nouveauNom);
        type.setActif(false);
        em.flush();
        em.clear();

        TypeAssurance relu = types.findById(typeId).orElseThrow();
        assertEquals(nouveauNom, relu.getNom());
        assertFalse(relu.isActif());
    }

    @Test
    void supprimerUnTypeRetireSesAssociationsMaisPasSesGaranties() {
        Long g1 = creerGarantie(nomUnique("g1"));
        Long typeId = creerType(nomUnique("type"), null, true, g1);

        types.deleteById(typeId);
        em.flush();
        em.clear();

        assertTrue(types.findById(typeId).isEmpty());
        assertEquals(0, compterAssociations(em, typeId));
        assertTrue(garanties.findById(g1).isPresent());
    }

    @Test
    void trouverUneGarantieParNomEtParId() {
        String nom = nomUnique("garantie");
        Long id = creerGarantie(nom);

        assertEquals(id, garanties.trouverParNom(nom).getId());
        assertNull(garanties.trouverParNom(nom + "-absente"));
        assertEquals(nom, garanties.findById(id).orElseThrow().getNom());
        assertTrue(garanties.trouverToutesTriees().stream().anyMatch(g -> g.getId().equals(id)));
    }

    @Test
    void nomPrisParUneAutreIgnoreLaCasseEtLaGarantieExclue() {
        String nom = nomUnique("garantie");
        Long id = creerGarantie(nom);

        assertTrue(garanties.nomPrisParUneAutre(nom, null));
        assertTrue(garanties.nomPrisParUneAutre(nom.toLowerCase(), null));
        assertTrue(garanties.nomPrisParUneAutre(nom.toUpperCase(), -5L));
        assertFalse(garanties.nomPrisParUneAutre(nom, id));
        assertFalse(garanties.nomPrisParUneAutre(nom.toLowerCase(), id));
        assertFalse(garanties.nomPrisParUneAutre(nom + "-autre", null));
    }

    @Test
    void uneGarantieEstUtiliseeSeulementSiUnTypeLaPropose() {
        Long libre = creerGarantie(nomUnique("libre"));
        Long proposee = creerGarantie(nomUnique("proposee"));
        creerType(nomUnique("type"), null, true, proposee);

        assertFalse(garanties.estUtilisee(libre));
        assertTrue(garanties.estUtilisee(proposee));
    }

    @Test
    void trouverParIdsIgnoreLesIdentifiantsInconnusEtAccepteLaListeVide() {
        Long g1 = creerGarantie(nomUnique("g1"));
        Long g2 = creerGarantie(nomUnique("g2"));

        assertTrue(garanties.trouverParIds(List.of()).isEmpty());
        Set<Long> trouvees = garanties.trouverParIds(List.of(g1, g2, Long.MAX_VALUE)).stream()
                .map(Garantie::getId).collect(Collectors.toSet());
        assertEquals(Set.of(g1, g2), trouvees);
    }
}
