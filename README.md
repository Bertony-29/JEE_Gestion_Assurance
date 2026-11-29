# JEE Gestion Assurance (versions J2EE et Spring Boot)

Plateforme web de gestion d'assurance (projet J2EE, ING2 GSI, CY Tech, 2026-2027) : clients, contrats, types
d'assurance et garanties, sinistres, paiements, statistiques et assistant client. Trois profils : client, agent,
administrateur.

L'application existe en **deux versions**, avec les mêmes adresses, les mêmes écrans et la même base : la version
**J2EE** à la racine du dépôt (sections 1 à 6) et la version **Spring Boot** dans le dossier `spring-boot/`
(section 7).

Technologies de la version J2EE : Java 21, Jakarta Servlet et JSP, Hibernate (Jakarta Persistence), Tomcat 10.1,
PostgreSQL (Supabase pour la base commune), Maven. Version Spring Boot : Spring Boot 3.5 (Spring MVC et Thymeleaf,
Spring Data JPA, Spring Security), Tomcat embarqué, même base PostgreSQL.

Documentation :

- [`docs/conception.md`](docs/conception.md) : diagramme de classes, MCD, machines à états, écarts avec le MCD initial ;
- [`docs/architecture.md`](docs/architecture.md) : paquets MVC, chemin d'une requête, pattern Strategy de la prime,
  correspondance J2EE → Spring Boot ;
- [`spring-boot/README.md`](spring-boot/README.md) : version Spring Boot (lancer, variables, tests, écrire un module) ;
- [`docs/connexion-supabase.md`](docs/connexion-supabase.md) : brancher l'application sur la base Supabase ;
- [`docs/assistant-ia.md`](docs/assistant-ia.md) : activer les réponses de l'assistant par l'API Groq ;
- [`docs/layout-commun.md`](docs/layout-commun.md) : gabarit JSP commun (en-tête, menu, pied de page) ;
- [`docs/integration.md`](docs/integration.md) : ce qui a changé dans le code de chaque module à l'intégration du 19 novembre 2026.

## Lancement rapide (les deux versions, sur la base commune)

Avec JDK 21, Maven 3.9 et Tomcat 10.1 installés (variable `CATALINA_HOME`, ou dossier `apache-tomcat-10.1*` à un
endroit habituel), depuis la racine du dépôt, dans Git Bash sous Windows ou un terminal sous Linux et macOS :

```bash
bash lancer.sh
```

Le script demande le mot de passe de la base (il ne s'affiche pas et n'est écrit dans aucun fichier), construit
les deux versions et les démarre sur la base commune Supabase :

- version J2EE : `http://localhost:8080/j2e_assurance/` ;
- version Spring Boot : `http://127.0.0.1:8085/j2e_assurance/`.

Les deux adresses n'ont pas le même nom d'hôte (`localhost` et `127.0.0.1`) : le navigateur garde ainsi une
session par version. `bash lancer.sh arreter` arrête tout. Le script ne modifie aucun fichier du dépôt : ce qu'il
crée est rangé dans les dossiers `target/`. Les sections suivantes décrivent le lancement à la main, pas à pas.

## 1. Lancer l'application en local

### Prérequis

- JDK 21 et Maven 3.9 ;
- Tomcat 10.1 (Tomcat 9 ne convient pas : le projet utilise `jakarta.*`, pas `javax.*`) ;
- PostgreSQL (le projet est essayé avec la version 17) et son client `psql`.

### Étape 1 : créer la base et jouer les scripts

Les scripts du dossier `sql/` créent les tables. Ils se jouent **dans l'ordre des numéros**, car chacun dépend des
tables du précédent (un contrat a besoin d'un type d'assurance, un sinistre d'un contrat...). Ils sont rejouables :
les relancer ne casse rien.

```bash
createdb -U postgres assurance
psql -U postgres -d assurance -v ON_ERROR_STOP=1 -f sql/01_utilisateurs.sql
psql -U postgres -d assurance -v ON_ERROR_STOP=1 -f sql/02_types_garanties.sql
psql -U postgres -d assurance -v ON_ERROR_STOP=1 -f sql/03_contrats.sql
psql -U postgres -d assurance -v ON_ERROR_STOP=1 -f sql/04_sinistres.sql
psql -U postgres -d assurance -v ON_ERROR_STOP=1 -f sql/05_paiements.sql
```

Les scripts posent les trois rôles (CLIENT, AGENT, ADMIN), des garanties et des types d'assurance d'exemple, mais
**aucun compte** : créez un client par la page `/inscription`. Pour les comptes de démonstration (administrateur,
agent, clients avec contrats et sinistres), demandez-les au groupe : ils ne sont pas dans le dépôt.

### Étape 2 : définir les variables d'environnement

L'application lit sa configuration dans des variables d'environnement, jamais dans un fichier du dépôt. Le modèle
est `.env.example` (valeurs d'exemple seulement). Dans IntelliJ : **Run**, **Edit Configurations**, configuration
Tomcat, onglet **Startup/Connection**, **Environment variables**.

| Variable | Obligatoire | Rôle |
|---|---|---|
| `SUPABASE_DB_PASSWORD` | oui | Mot de passe de la base. Sans elle, aucune connexion n'est ouverte et les pages qui lisent la base répondent 503. L'ancien nom `SUPABASE_MOT_DE_PASSE` est encore accepté. |
| `SUPABASE_DB_URL` | non | Adresse JDBC de la base. En local : `jdbc:postgresql://localhost:5432/assurance`. Absente : la base Supabase commune. |
| `SUPABASE_DB_USER` | non | Utilisateur de la base. En local : `postgres`. Absente : l'utilisateur Supabase du projet. |
| `ASSURANCE_HBM2DDL` | non | `none`, `validate` ou `update`. Conseillé en local : `validate` (Hibernate vérifie au démarrage que les tables correspondent aux entités, sans rien modifier). Absente : `none`. |
| `ASSURANCE_DOSSIER_PIECES` | non | Dossier où sont rangées les pièces justificatives des sinistres, hors de l'application. Absente : `assurance-pieces` dans le dossier temporaire du système. |
| `GROQ_API_KEY` | non | Clé de l'API Groq pour l'assistant. Absente : l'assistant répond en mode simulé, à partir des données du client. |
| `GROQ_MODEL` | non | Modèle Groq utilisé. Absente : `openai/gpt-oss-20b`. |

Les noms viennent du code : `persistence/DatabaseConfig.java`, `service/sinistre/StockagePieces.java`,
`service/assistant/AssistantServiceFactory.java`.

### Étape 3 : construire et déployer

```bash
mvn clean package
```

Le fichier `target/j2e_assurance.war` est produit. Déposez-le dans le dossier `webapps` de Tomcat 10.1 (ou
ajoutez l'artefact war du projet dans l'onglet **Deployment** de la configuration Tomcat d'IntelliJ, avec le
contexte `/j2e_assurance`), puis démarrez Tomcat.
L'application répond à `http://localhost:8080/j2e_assurance/`. Au démarrage, le journal de Tomcat contient
`Connexion PostgreSQL active : ...` si la base est joignable.

Ouvrez `/connexion` : chaque rôle est envoyé vers son accueil (`/admin`, `/agent`, `/espace-client`).

## 2. Brancher l'application sur Supabase

La base commune du groupe est sur Supabase. Il suffit de ne pas définir `SUPABASE_DB_URL` ni `SUPABASE_DB_USER`
et de définir `SUPABASE_DB_PASSWORD` avec le mot de passe de la base (à demander au groupe, jamais écrit dans le
dépôt). Le détail est dans [`docs/connexion-supabase.md`](docs/connexion-supabase.md).

Le schéma de Supabase doit correspondre aux scripts `sql/01` à `05`. Les y rejouer est une décision à prendre
en groupe avant de le faire.

## 3. Lancer les tests

```bash
mvn clean test
```

Les tests JUnit 5 sont dans `src/test/java/`. Ceux qui ont besoin d'une base (DAO, services) ne tournent que si trois
variables désignent une base PostgreSQL **locale** (`localhost` ou `127.0.0.1` ; une autre adresse est refusée pour
ne jamais toucher à Supabase) ; sans elles, ils sont ignorés (« skipped ») et les autres tournent quand même :

| Variable | Exemple |
|---|---|
| `ASSURANCE_TESTS_BASE_URL` | `jdbc:postgresql://localhost:5432/assurance` |
| `ASSURANCE_TESTS_BASE_UTILISATEUR` | `postgres` |
| `ASSURANCE_TESTS_BASE_MOT_DE_PASSE` | mot de passe de votre PostgreSQL local |

Utilisez une base dédiée aux tests : ils écrivent et effacent des données.

## 4. Organisation par module

Chaque membre a un module de bout en bout. Dans chaque couche, le code d'un module est dans son sous-paquet de
`src/main/java/j2e_assurance/`, et ses vues dans `src/main/webapp/WEB-INF/views/<dossier>/`.

| Module | Responsable | Sous-paquets | Vues | Script SQL |
|---|---|---|---|---|
| P1 Socle, authentification, utilisateurs et rôles | Bertony | `model.utilisateur`, `dao.utilisateur`, `service.utilisateur`, `servlet.auth`, `servlet.utilisateur`, `service.AuthService` | `auth/`, `admin/`, `agent/` | `01_utilisateurs.sql` |
| P2 Types d'assurance et garanties | Allan | `model.typeassurance`, `dao.typeassurance`, `service.typeassurance`, `servlet.typeassurance` | `typeassurance/`, `garantie/` | `02_types_garanties.sql` |
| P3 Contrats | Ryan | `model.contrat`, `dao.contrat`, `service.contrat`, `servlet.contrat`, `dto.contrat` | `contrat/` | `03_contrats.sql` |
| P4 Sinistres | billly117 | `model.sinistre`, `dao.sinistre`, `service.sinistre`, `servlet.sinistre`, `dto.sinistre` | `sinistre/` | `04_sinistres.sql` |
| P5 Paiements et statistiques | Maikel | `model.paiement`, `dao.paiement`, `dao.stats`, `service.paiement`, `servlet.paiement`, `servlet.stats` | `paiement/`, `stats/` | `05_paiements.sql` |
| P6 Espace client, assistant, gabarit commun | Ryan | `model.assistant`, `dao.assistant`, `service.assistant`, `servlet.client` | `client/`, `WEB-INF/jspf/` | aucun |

Le socle commun (`filter`, `persistence`, `util`, `exceptions`, `dao.GenericDAO`, pages d'erreur) est partagé.

## 5. Adresses par rôle

Toutes les adresses sont relatives à `http://localhost:8080/j2e_assurance`. Le filtre d'accès renvoie vers
`/connexion` une personne non connectée et répond 403 à un rôle qui n'a pas le droit.

| Rôle | Capacité (sujet, section 2.1) | Adresse |
|---|---|---|
| Client | Créer un compte | `/inscription` |
| Client | Se connecter | `/connexion` |
| Client | Modifier ses informations | `/profil` (mot de passe : `/profil/mot-de-passe`) |
| Client | Consulter ses contrats | `/espace-client/contrats` |
| Client | Consulter ses garanties | `/espace-client/contrats/{id}` |
| Client | Consulter et régler ses paiements | `/espace-client/paiements`, `/espace-client/paiements/payer` |
| Client | Déclarer un sinistre avec pièces | `/espace-client/sinistres/declarer` |
| Client | Suivre l'état d'un sinistre | `/espace-client/sinistres/{id}` |
| Client | Historique de ses demandes | `/espace-client/sinistres?statut=` |
| Client | Assistant | `/espace-client/assistant` |
| Agent | Consulter les clients | `/agent/clients` |
| Agent | Créer et modifier des contrats | `/contrats/nouveau`, `/contrats/{id}/...` |
| Agent | Consulter les sinistres | `/sinistres`, `/sinistres/{id}` |
| Agent | Changer l'état, commenter, indemniser | `/sinistres/{id}/statut`, `/sinistres/{id}/commentaires`, `/sinistres/{id}/indemnisation` |
| Agent | Gérer les garanties | `/garanties` |
| Agent | Enregistrer les paiements | `/paiements`, `/paiements/enregistrer` |
| Agent | Consulter les statistiques | `/statistiques` |
| Admin | Gérer les utilisateurs | `/admin/utilisateurs` |
| Admin | Gérer les rôles | `/admin/roles` |
| Admin | Gérer les types d'assurance | `/admin/types-assurance` |
| Admin | Voir tous les contrats et tous les sinistres | `/contrats`, `/sinistres` (lecture seule) |
| Admin | Statistiques globales et indicateurs | `/statistiques` |

## 6. Sécurité

- **Contrôle d'accès.** `filter/FiltreAcces` s'applique à toutes les adresses : il relit en base le compte connecté
  à chaque requête (un compte désactivé est déconnecté, un rôle changé est pris en compte), renvoie vers
  `/connexion` si personne n'est connecté et répond 403 si le rôle n'a pas le droit. Chaque servlet vérifie en plus
  le rôle par `SessionUtil.exiger(...)`.
- **Mots de passe.** Ils sont hachés avec BCrypt (coût 12) dans `service/AuthService` ; la base ne contient que le
  haché (`utilisateurs.mot_de_passe_hash`), jamais le mot de passe.
- **Jeton anti-CSRF.** Une attaque CSRF fait envoyer un formulaire par le navigateur d'une personne connectée,
  depuis un autre site. Pour l'empêcher, chaque session reçoit un jeton secret (attribut de session `jetonCsrf`) ;
  tout formulaire POST doit le renvoyer dans le champ `_csrf`, sinon la requête est refusée (403). **Dans tout
  nouveau formulaire POST**, incluez le fragment commun juste après la balise `<form>` :

  ```jsp
  <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
  ```

- **Secrets.** Aucun mot de passe ni clé d'API dans le dépôt : tout passe par les variables d'environnement
  (section 1). `.env.example` ne contient que des valeurs d'exemple.

## 7. Version Spring Boot

Le dossier `spring-boot/` contient la même application portée en Spring Boot : mêmes adresses, mêmes noms de champs,
mêmes textes, même chemin de contexte `/j2e_assurance`. Elle partage la base de la version J2EE : les tables se créent
avec les mêmes scripts `sql/` (étape 1) et les mêmes variables d'environnement s'appliquent (étape 2). Elle ne modifie
jamais le schéma : au démarrage, elle vérifie que les tables correspondent aux entités et s'arrête avec un message
clair si la base est injoignable ou différente.

```bash
mvn -q -f spring-boot/pom.xml -DskipTests package
java -jar spring-boot/target/j2e_assurance_spring.jar
```

Tomcat est embarqué dans le jar, rien à déployer. L'application répond à `http://localhost:8085/j2e_assurance/`
(autre port : `--server.port=...`). Les tests se lancent par `mvn -f spring-boot/pom.xml test`, avec les mêmes
variables `ASSURANCE_TESTS_BASE_*` que la section 3. Organisation du code, variables et tests :
[`spring-boot/README.md`](spring-boot/README.md) ; correspondance des briques J2EE et Spring :
[`docs/architecture.md`](docs/architecture.md).
