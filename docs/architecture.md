# Architecture MVC

L'application suit le modèle **MVC** (Modèle, Vue, Contrôleur) : les **servlets** reçoivent la requête et décident
(contrôleur), les **JSP** affichent (vue), les **entités** et les **services** portent les données et les règles
métier (modèle). Tout le code Java est sous `src/main/java/j2e_assurance/`, rangé par module (sous-paquet `contrat`,
`sinistre`, `paiement`...) à l'intérieur de chaque couche.

## Les paquets

| Paquet | Rôle | Exemple |
|---|---|---|
| `model` | Entités Hibernate (une classe = une table) et énumérations de statut, avec leurs règles (transitions autorisées). | `model/contrat/Contrat.java` |
| `dao` | Accès à la base : requêtes JPQL ou SQL, une classe DAO par entité. `GenericDAO` fournit le CRUD commun. | `dao/contrat/ContratDAO.java` |
| `service` | Règles métier qui touchent plusieurs objets, ouvertes dans une **transaction** (tout réussit ou rien n'est écrit). | `service/contrat/ContratService.java` |
| `servlet` | Contrôleurs `@WebServlet` : lisent les paramètres, valident la saisie, appellent le service, choisissent la vue. | `servlet/contrat/ContratServlet.java` |
| `filter` | `FiltreAcces` : contrôle d'accès commun à toutes les adresses. `FiltreCsrf` : vérification du jeton des formulaires. | `filter/FiltreAcces.java` |
| `persistence` | Connexion à la base : lecture des variables d'environnement (`DatabaseConfig`), unique fabrique JPA (`JpaManager`), démarrage et arrêt avec Tomcat (`JpaContextListener`). | `persistence/JpaManager.java` |
| `util` | Outils communs : `JPAUtil` (façade de `JpaManager`), `SessionUtil` (session et rôles), `ValidationUtil` (contrôle des saisies). | `util/SessionUtil.java` |
| `dto` | Objets de formulaire, un sous-paquet par module (`FormulaireContrat`, `FormulaireSinistre`, `FormulaireGarantie`, `FormulaireTypeAssurance`, `FormulaireUtilisateur`, `QuestionAssistant`) : les valeurs saisies et leur contrôle, avant leur conversion en entité. | `dto/contrat/FormulaireContrat.java` |
| `exceptions` | Erreurs métier communes (authentification, email déjà utilisé, règle métier violée). `RegleMetierException` porte tout refus à montrer à l'utilisateur ; `RefusSinistreException` (P4) et `ContratIntrouvableException` (P3, réponse 404) en héritent, et les servlets n'ont qu'un `catch` pour elles. | `exceptions/RegleMetierException.java` |

Les vues sont dans `src/main/webapp/WEB-INF/views/<module>/*.jsp`. Placées sous `WEB-INF`, elles ne sont jamais
accessibles directement par une adresse : seule une servlet peut les afficher. Le gabarit commun (en-tête, menu par
rôle, pied de page) est dans `WEB-INF/jspf/header.jspf` et `footer.jspf`, le jeton anti-CSRF dans
`WEB-INF/jspf/csrf.jspf`. Les pages d'erreur (403, 404, 500, 503) sont déclarées dans `WEB-INF/web.xml`.

Le module P5 (paiements) suit le même découpage : ses servlets appellent `service/paiement/PaiementService`, qui porte
les règles (règlement, annulation, génération de l'échéancier, totaux) et ouvre les transactions ; `PaiementDAO`
ne fait que les requêtes. `PaiementDAO` et `StatsDAO` reçoivent une fabrique d'EntityManager (celle des tests, ou
`JPAUtil` par défaut) au lieu d'un EntityManager unique. `StatsDAO` exécute ses requêtes d'agrégation en JDBC :
la session Hibernate prête sa connexion (`Session.doReturningWork`), chaque requête part dans un `PreparedStatement`
et le `ResultSet` est lu colonne par colonne.

## Le chemin d'une requête

Exemple : un agent enregistre une garantie (`POST /garanties/nouveau`).

```mermaid
sequenceDiagram
    participant N as Navigateur
    participant F as Filtres (FiltreAcces, FiltreCsrf)
    participant S as GarantiesServlet
    participant V as ValidationUtil
    participant M as TypeAssuranceService
    participant D as GarantieDAO
    participant B as PostgreSQL
    N->>F: POST /garanties/nouveau
    F->>F: connecte ? role AGENT ou ADMIN ? jeton _csrf valide ?
    F->>S: requete acceptee (sinon 302 vers /connexion ou 403)
    S->>V: controle des champs saisis
    S->>M: creer la garantie
    M->>D: enregistrer dans une transaction
    D->>B: INSERT INTO garanties
    S-->>N: redirection vers la liste (ou JSP du formulaire avec les erreurs)
```

1. **Filtres.** `FiltreAcces` (`@WebFilter("/*")`) s'exécute avant chaque servlet : il refuse une adresse suspecte
   (400), relit en base l'état et le rôle de l'utilisateur connecté, renvoie vers `/connexion` si personne n'est
   connecté, répond 403 si le rôle n'a pas le droit, et transforme une base injoignable en page 503. `FiltreCsrf`
   refuse (403) tout formulaire POST sans jeton valide.
2. **Servlet.** Elle vérifie encore le rôle (`SessionUtil.exiger(...)`), lit les paramètres et les fait contrôler par
   `ValidationUtil`. L'identifiant de l'utilisateur vient toujours de la session, jamais d'un paramètre.
3. **Service.** Il applique les règles métier (par exemple « une garantie n'entre dans un contrat que si son type la
   propose ») et ouvre une transaction quand plusieurs tables changent ensemble (activation d'un contrat et création
   de ses échéances, une par mois couvert, résiliation et annulation des impayés).
4. **DAO.** Il lance la requête avec l'`EntityManager` que le service a ouvert par `JPAUtil.lire` ou
   `JPAUtil.ecrire` (un par opération, refermé ensuite) ; une même transaction peut couvrir plusieurs DAO. Les
   servlets n'ouvrent jamais d'`EntityManager` elles-mêmes.
5. **Vue.** Après un POST réussi, la servlet redirige (une actualisation de la page ne renvoie pas le formulaire) ;
   pour un GET ou un formulaire en erreur, elle transmet les données à la JSP par `req.setAttribute(...)` puis
   `getRequestDispatcher("/WEB-INF/views/...").forward(...)`.

## Le pattern Strategy du calcul de prime (exigence 2.3 du sujet)

Le sujet demande qu'on puisse ajouter un type d'assurance sans réécrire l'application. Deux mécanismes y répondent :

- un type d'assurance est **une ligne en base** (`types_assurance`), pas une énumération Java : l'administrateur en
  crée un depuis `/admin/types-assurance` ;
- le calcul de la prime indicative d'un type suit le **pattern Strategy** : une interface, plusieurs
  implémentations interchangeables, choisies à l'exécution.

```mermaid
classDiagram
    class CalculPrime {
        <<interface>>
        +code() String
        +calculer(TypeAssurance type) BigDecimal
        +explication() String
    }
    class CalculPrimeParDefaut
    class CalculPrimeAutomobile
    class CalculPrimeHabitation
    class CalculPrimeSante
    class CalculPrimeVoyage
    class CalculPrimeProfessionnelle
    class RegistreCalculsPrime {
        +pour(TypeAssurance type) CalculPrime
        +estConnu(String code) boolean
    }
    CalculPrime <|.. CalculPrimeParDefaut
    CalculPrimeParDefaut <|-- CalculPrimeAutomobile
    CalculPrimeParDefaut <|-- CalculPrimeHabitation
    CalculPrimeParDefaut <|-- CalculPrimeSante
    CalculPrimeParDefaut <|-- CalculPrimeVoyage
    CalculPrimeParDefaut <|-- CalculPrimeProfessionnelle
    RegistreCalculsPrime ..> CalculPrime : choisit selon TypeAssurance.code
```

Les classes sont dans `service/typeassurance/`. `CalculPrimeParDefaut` calcule
`prix de base x coefficient + supplément x nombre de garanties` ; chaque sous-classe ne change que le coefficient,
le supplément et le motif (par exemple `CalculPrimeAutomobile` : code `AUTO`, coefficient 1,15, 25 euros par
garantie). `RegistreCalculsPrime.pour(type)` choisit le calcul d'après `TypeAssurance.code`, et retombe sur le calcul
par défaut pour un code inconnu ou absent. La fiche d'un type (`TypesAssuranceServlet`) affiche la prime calculée et
son explication.

Ajouter un type : une ligne en base suffit (calcul par défaut). Lui donner un calcul propre : une classe de plus et
une ligne dans la liste `CALCULS` de `RegistreCalculsPrime`, sans toucher au reste du code.

## Correspondance J2EE → Spring Boot

La version Spring Boot (`spring-boot/src/main/java/j2e_assurance/`) garde le découpage par module et les mêmes
entités ; chaque brique J2EE y a son équivalent Spring, sans changer les adresses ni les règles métier :

| J2EE (racine du dépôt) | Spring Boot (`spring-boot/`) |
|---|---|
| servlets `@WebServlet` (`servlet/<module>/`) | contrôleurs `@Controller` (`controller/<module>/`), un par servlet, mêmes adresses |
| DAO (`dao/<module>/`, `GenericDAO`), transactions ouvertes par `JPAUtil` | repositories Spring Data JPA (`repository/<module>/`, interfaces `JpaRepository`), transactions par `@Transactional` sur les services |
| filtres `FiltreAcces` et `FiltreCsrf` | Spring Security : règles par adresse dans `config/SecurityConfig`, relecture du compte par `security/RafraichissementCompteFiltre`, jeton `_csrf` par `security/JetonCsrfRepository` |
| JSP (`WEB-INF/views/`, gabarit `WEB-INF/jspf/`) | vues Thymeleaf (`src/main/resources/templates/`, gabarit `fragments/layout.html`) |
| écouteurs `MarquageRetardsListener` et `JpaContextListener` | tâche `@Scheduled` de `service/paiement/MarquageRetards` ; démarrage et arrêt de JPA par Spring Boot |
| `persistence.xml` et `persistence/DatabaseConfig` | `application.properties` (mêmes variables d'environnement, schéma vérifié par `ddl-auto=validate`) |
