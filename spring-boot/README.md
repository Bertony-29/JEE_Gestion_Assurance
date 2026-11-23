# Gestion Assurance, version Spring Boot

Portage de l'application J2EE (racine du dépôt) en Spring Boot 3.5.16 : Spring MVC et Thymeleaf, Spring Data JPA
(Hibernate 6.6), Spring Security (BCrypt), Bean Validation. Mêmes adresses, mêmes noms de champs, mêmes textes et même
base PostgreSQL que la version J2EE ; le chemin de contexte reste `/j2e_assurance`.

## Écrire ou modifier un module

Ce que le socle commun fournit (sécurité, gabarit, `application.properties`, entités, repositories, bean `vue`) et
comment s'en servir pour écrire un contrôleur, une vue, un service ou un test.

**Déclarer un contrôleur.** `@Controller` dans `controller/<module>/`, un par ancienne servlet (`ContratServlet` donne
`ContratController`), mêmes adresses. Identifiants reçus en `String` puis `ValidationUtil.identifiantOuNull(...)` :
un `@PathVariable Long` répondrait 400 là où la version J2EE et les parcours attendent 404. Un contrôleur par préfixe
porte un attrape-tout qui répond 404 pour les méthodes que la servlet traitait (sinon Spring répond 405 à
`POST /prefixe/inconnu` quand un `GET` existe sur la même forme d'adresse) ; une méthode que la servlet ne traitait pas
garde son 405 :

```java
@RequestMapping(value = "/admin/utilisateurs/**", method = {RequestMethod.GET, RequestMethod.POST})
public void inconnue() { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
```

Un attrape-tout ne sert que s'il existe une adresse à variable sous le préfixe, et il se limite au préfixe propre au
contrôleur : sur un préfixe partagé (`/espace-client/**`), il capturerait le 405 attendu sur les adresses d'un autre
module. Un paramètre présent deux fois (identifiant dans l'adresse `modifier?id=5` et en champ caché, comme dans les
formulaires de modification) arrive en `"5,5"` dans un `@RequestParam String` : le lire alors par
`request.getParameter("id")`, qui rend la première valeur comme la servlet.

Les règles par préfixe d'adresse sont dans `config/SecurityConfig` (anonyme : 302 vers `/connexion`, rôle
insuffisant : 403). Les contrôles fins se font dans le contrôleur, dans le même ordre que la servlet : objet absent
d'abord (404), puis `Acces.exiger(moi, UtilisateurConnecte.AGENT)` (403).

**Obtenir l'utilisateur connecté.** Paramètre `@AuthenticationPrincipal UtilisateurConnecte moi` : `moi.id()`,
`moi.role()`, `moi.prenom()`, `moi.nom()` ; rôles `UtilisateurConnecte.ADMIN`, `AGENT`, `CLIENT`. Prénom ou nom
modifiés : `connexions.mettreAJour(request, response, moi.avecIdentite(prenom, nom))` (bean `security/Connexions`).

**Poser un message flash.** Avant une redirection : `redirectAttributes.addFlashAttribute("flash",
Flash.succes("Contrat créé."))` puis `return "redirect:/contrats/" + id;` (`Flash.erreur(...)` pour une erreur). Une
servlet qui posait un message puis affichait directement la vue : `model.addAttribute("flash", Flash.erreur(...))`.
Le gabarit affiche le message en haut de `<main>` (`alerte-succes` ou `alerte-erreur`). Un nouveau message remplace le
précédent (`util/GestionnaireFlashUnique`), comme l'attribut de session de la version J2EE.

**Afficher une page dans le gabarit.** Le contrôleur pose `pageTitle` et `activePage` (entrée du menu en
surbrillance) puis rend la vue ; la vue ne contient que son bloc `contenu` :

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org"
      th:replace="~{fragments/layout :: page(${pageTitle}, ${activePage}, ~{::contenu})}">
<body>
<th:block th:fragment="contenu">
    <h1>Contrats</h1>
    ...
</th:block>
</body>
</html>
```

Un script propre à la page (`assistant.js`, `statistiques.js`) se place à la fin du bloc `contenu` :
`<script th:src="@{/assets/js/assistant.js}"></script>`.

**Formater une date ou un montant.** Bean `vue` (`config/VueFormat`) : `th:text="${@vue.date(c.dateDebut)}"`
(`20/11/2026`, ou `20/11/2026 à 14:05` pour une date et une heure ; accepte aussi `java.sql.Date` et `Timestamp`),
`${@vue.euros(m)}` (`1 234,50 €`, séparateur U+202F comme JSTL), `${@vue.decimal(x, 2)}`, `${@vue.dateIso('2026-11-20')}`.
Pastille de paiement : `<th:block th:replace="~{fragments/paiement :: badge(${p.statut})}"/>`. Aide sous un nouveau mot
de passe : `<th:block th:replace="~{fragments/aide-mot-de-passe :: aide}"/>`.

**Écrire un formulaire avec jeton.** `<form method="post" th:action="@{/contrats/{id}/suspendre(id=${c.id})}">` :
Thymeleaf ajoute lui-même `<input type="hidden" name="_csrf" value="...">` (jeton de 43 caractères, le même pour
toute la session). Ne jamais écrire ce champ à la main, et toujours passer par `th:action`. Formulaire avec fichiers :
jeton dans l'adresse, `th:action="@{/espace-client/sinistres/declarer(_csrf=${_csrf.token})}"`, et lecture par
`request.getParts()` (API `Part` gardée, résolveur multipart de Spring coupé, voir `config/MultipartConfig`).

**Lever une erreur métier.** Les services lèvent `RegleMetierException` (message destiné à l'utilisateur ;
`service/sinistre/RefusSinistreException` et `service/contrat/ContratIntrouvableException` en héritent). Le contrôleur l'attrape et réaffiche le
formulaire (avec `response.setStatus(400)` si la servlet le faisait) ou pose un flash d'erreur. Objet absent :
`throw new ResponseStatusException(HttpStatus.NOT_FOUND)`. Base injoignable : rien à faire, `ErreursAdvice` répond
503. Les pages d'erreur sont toujours en HTML, avec le menu du rôle (`controller/ErreurController`, y compris pour curl). Transactions : `@Transactional` sur les méthodes de service publiques ; `saveAndFlush` ou `flush` dans la méthode
pour attraper une erreur d'unicité ou de version ; attraper à la fois `PersistenceException | DataAccessException` et
`OptimisticLockException | OptimisticLockingFailureException` ; jamais d'appel d'une méthode `@Transactional` depuis
sa propre classe. Les services exposent des noms français (`trouverParContrat`), les repositories aussi (requêtes
`@Query` recopiées du J2EE).

**Transactions qui rattrapent une erreur, verrous, lecture seule.** Une méthode qui rattrape un refus de la base
(23505, 23503) pour rendre un résultat au lieu de relancer ne peut pas être `@Transactional` : la violation au
`flush` marque la transaction « à annuler » et le `commit` échoue (`UnexpectedRollbackException`). Elle passe par un
`TransactionTemplate` : l'erreur arrive au `catch` après l'annulation (`service/typeassurance/TypeAssuranceService`).
Verrou d'une ligne : `em.find(..., LockModeType.PESSIMISTIC_WRITE)` ou `em.lock(...)` sur l'`EntityManager` partagé
(`@PersistenceContext`), ou `PaiementRepository.verrouiller`, toujours dans une transaction. Une entité lue par une
méthode `@Transactional(readOnly = true)` reste en lecture seule jusqu'à la fin de la requête (`open-in-view`) : si le
contrôleur la relit avant d'écrire dans la même requête, Hibernate ignore la modification au `flush`. Écrire d'abord
et ne relire qu'après ; une ligne déjà chargée dans la requête se relit (`em.refresh`) après son verrou
(`PaiementService.payer`).

**Pièges de conversion JSP vers Thymeleaf** : une chaîne vide et une liste vide sont *vraies*
pour `th:if` (`${not #strings.isEmpty(s)}`, `${not #lists.isEmpty(l)}`, `${not #maps.isEmpty(erreurs)}`) ; objet du
formulaire absent au premier affichage : `th:value="${saisie?.nom} ?: ''"` (garde `value=""` comme la JSP) ; `${erreurs['nom']}` et non `${erreurs.nom}` ;
une énumération se compare par `${statut.name() == 'PAYE'}` ; `${param.x}` est un tableau ; `th:selected` et
`th:checked` pour les attributs booléens ; un texte fixe reste dans le gabarit (un texte passé par `th:text` échappe
l'apostrophe en `&#39;`) ; classes CSS, `id`, `name` et textes recopiés à l'identique (les parcours les cherchent).

**Tester.** MockMvc sans base, en nommant toujours le contrôleur testé : `@WebMvcTest` sans argument charge tous les
contrôleurs de l'application, donc tous leurs services, à simuler un par un.

```java
@WebMvcTest(ContratController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class ContratControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean UtilisateurRepository utilisateurs;   // relecture du compte à chaque requête
    @MockitoBean ContratService contrats;
    // when(utilisateurs.roleSiActif(2L)).thenReturn(Optional.of("AGENT"));
    // mvc.perform(post("/contrats/1/suspendre").param("_csrf", SessionDeTest.JETON)
    //         .session(SessionDeTest.session(2L, "AGENT")))
}
```

Dans ces tests : chaque compte simulé a besoin de `when(utilisateurs.roleSiActif(id)).thenReturn(Optional.of(role))`
(sans lui, le filtre de rafraîchissement ferme la session) ; une redirection vers la connexion se vérifie par
`redirectedUrlPattern("**/connexion")` (Spring Security écrit une adresse absolue) ; un envoi de fichiers s'écrit
`multipart(...).part(new MockPart(...))` **avant** `.param(...)` (`param` rend un constructeur sans `part`), avec des
`MockPart` (lues par `getParts()`) et non des `MockMultipartFile` ; un bean qui n'est pas un service à simuler (comme
`AssistantServiceFactory.Selection`) se fournit par un `@TestConfiguration` importé.

Repository sur base : `@DataJpaTest` + `@AutoConfigureTestDatabase(replace = NONE)` + `@BaseLocale` (et `@Import`
des classes `@Repository` comme `StatsRepository`). Service sur base : `@SpringBootTest(webEnvironment = NONE)` +
`@BaseLocale`, sans `@Transactional` sur la classe quand le test vérifie un vrai `commit`. `@BaseLocale` ignore le test
sans `ASSURANCE_TESTS_BASE_URL` et refuse toute base qui n'est pas sur `localhost`. Exemples : `config/SecuriteWebTest`,
`repository/utilisateur/RoleRepositoryTest`, `DemarrageApplicationTest`.

## Lancer

Java 21 et Maven 3.9, depuis la racine du dépôt :

```bash
mvn -q -f spring-boot/pom.xml -DskipTests package
java -Xmx384m -jar spring-boot/target/j2e_assurance_spring.jar
```

Adresse : `http://localhost:8085/j2e_assurance/` (port changé par `--server.port=8090`). Le schéma n'est jamais
modifié : l'application vérifie au démarrage que les tables correspondent aux entités (`ddl-auto=validate`) et
s'arrête avec un message clair si la base est injoignable ou différente. Les tables se créent avec les scripts `sql/`
de la racine, comme pour la version J2EE.

Sans `SUPABASE_DB_PASSWORD` (ni `SUPABASE_MOT_DE_PASSE`), le démarrage s'arrête en quelques secondes avec le code 1,
sans servir de page (la version J2EE démarrait et répondait 503) ; la première ligne `ERROR` du journal donne la cause
renvoyée par PostgreSQL, par exemple « The server requested SCRAM-based authentication, but no password was provided ».

## Variables d'environnement

Les mêmes noms que la version J2EE (voir `.env.example` à la racine) ; aucun secret dans le dépôt.

| Variable | Rôle | Défaut |
|---|---|---|
| `SUPABASE_DB_URL` | adresse JDBC de la base | base Supabase commune |
| `SUPABASE_DB_USER` | utilisateur | utilisateur Supabase commun |
| `SUPABASE_DB_PASSWORD` | mot de passe (repli : `SUPABASE_MOT_DE_PASSE`) | aucun |
| `ASSURANCE_DOSSIER_PIECES` | dossier des pièces justificatives | `<temp>/assurance-pieces` |
| `GROQ_API_KEY` | clé de l'assistant (absente : assistant simulé) | aucune |
| `GROQ_MODEL` | modèle demandé à Groq (vide : défaut) | `openai/gpt-oss-20b` |

## Tests

```bash
mvn -q -f spring-boot/pom.xml test
```

Sans base, seuls les tests purs et MockMvc tournent ; les tests sur base sont ignorés. Avec une base PostgreSQL
**locale** (les tests écrivent et nettoient leurs données), définir `ASSURANCE_TESTS_BASE_URL`
(`jdbc:postgresql://localhost:5432/...`), `ASSURANCE_TESTS_BASE_UTILISATEUR` et `ASSURANCE_TESTS_BASE_MOT_DE_PASSE`.
