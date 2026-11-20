# JEE Gestion Assurance

Plateforme web de gestion d'assurance (projet J2EE, ING2 GSI, CY Tech, 2026-2027) : clients, contrats, types
d'assurance et garanties, sinistres, paiements, statistiques et assistant client. Trois profils : client, agent,
administrateur.

Technologies : Java 21, Jakarta Servlet et JSP, Hibernate (Jakarta Persistence), Tomcat 10.1, PostgreSQL
(Supabase pour la base commune), Maven.

Documentation :

- [`docs/conception.md`](docs/conception.md) : diagramme de classes, MCD, machines à états, écarts avec le MCD initial ;
- [`docs/architecture.md`](docs/architecture.md) : paquets MVC, chemin d'une requête, pattern Strategy de la prime ;
- [`docs/connexion-supabase.md`](docs/connexion-supabase.md) : brancher l'application sur la base Supabase ;
- [`docs/assistant-ia.md`](docs/assistant-ia.md) : activer les réponses de l'assistant par l'API Groq ;
- [`docs/layout-commun.md`](docs/layout-commun.md) : gabarit JSP commun (en-tête, menu, pied de page).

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

`sql/stats.sql` n'est pas un script de création : il rassemble les requêtes du tableau de bord des statistiques,
pour les lire ou les essayer à la main.

Les scripts posent les trois rôles (CLIENT, AGENT, ADMIN), des garanties et des types d'assurance d'exemple, mais
**aucun compte** : créez un client par la page `/inscription`. Pour les comptes de démonstration (administrateur,
agent, clients avec contrats et sinistres), demandez à Maikel : ils ne sont pas dans le dépôt.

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

Le schéma de Supabase doit correspondre aux scripts `sql/01` à `05`. Les y rejouer est une décision du groupe :
voyez avec Maikel avant de le faire.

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
| P5 Paiements et statistiques | Maikel | `model.paiement`, `dao.paiement`, `dao.stats`, `servlet.paiement`, `servlet.stats`, `util.paiement` | `paiement/`, `stats/` | `05_paiements.sql`, `stats.sql` |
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

## 6. Ce qui a changé dans votre code (intégration du 19 novembre 2026)

Les branches de chacun ont été fusionnées dans une branche commune, puis harmonisées. Vos commits sont conservés à
votre nom. Voici ce qui a bougé, pour que vous retrouviez vos fichiers.

**Pour tout le monde**

- Une seule connexion à la base : `persistence/JpaManager` porte l'unique `EntityManagerFactory`, démarrée par
  `persistence/JpaContextListener`. `util/JPAUtil` reste le point d'accès à utiliser dans les DAO.
- Le schéma vient des scripts `sql/01` à `05`, rejouables. Hibernate ne crée ni ne modifie aucune table
  (`hibernate.hbm2ddl.auto=none` dans `persistence.xml`) ; en local, `ASSURANCE_HBM2DDL=validate` vérifie le schéma.
- Session commune (`util/SessionUtil`) : après connexion, la session contient `utilisateurId`, `role` (CLIENT,
  AGENT ou ADMIN), `prenom` et `nom`. Dans une servlet, `SessionUtil.exiger(req, resp, rôles...)` vérifie le rôle.
- Un filtre commun (`filter/FiltreAcces`) contrôle chaque adresse avant la servlet (voir la section 7).
- Validation commune des saisies : `util/ValidationUtil`.
- Les DAO et servlets sont rangés par module (`dao/<module>/`, `servlet/<module>/`).

**P1 (Bertony)** : `config/JpaLifeCycleListener` est remplacé par `persistence/JpaContextListener` et `JPAUtil` est
devenu une façade de `JpaManager`. `RoleDAO` et `UtilisateurDAO` sont dans `dao/utilisateur/` ; `ConnexionServlet`,
`InscriptionServlet` et `DeconnexionServlet` dans `servlet/auth/`. Les anciennes pages
`views/client/adminAccueil.jsp`, `agentAccueil.jsp`, `clientAccueil.jsp`, `views/utilisateur/listeUtilisateurs.jsp`
et `modifier.jsp` sont supprimées : les accueils sont `/admin`, `/agent` et `/espace-client`, la gestion des
utilisateurs est sous `/admin/utilisateurs`. Les tests du paquet `j2e.ing2.assurance`, qui visaient Supabase, sont
remplacés par des tests sur base locale. La variable `SUPABASE_MOT_DE_PASSE` marche encore.

**P2 (Allan)** : `GarantieDAO` et `TypeAssuranceDAO` sont dans `dao/typeassurance/`. Servlets et pages ajoutées
(gestion des types par l'admin, des garanties par l'agent). Nouvelle colonne `types_assurance.code` pour le calcul de
prime propre à chaque type (pattern Strategy, voir `docs/architecture.md`).

**P3 (Ryan)** : les contrats sont enregistrés en base. `service/contrat/demo/ContratDemoService` (service en
mémoire) et `dto/contrat/ContratVue` sont supprimés, remplacés par `service/contrat/ContratService` et
`dao/contrat/ContratDAO`. Nouvelle table `contrat_garanties` (garanties souscrites) et colonne `version` (deux
modifications simultanées ne s'écrasent pas). L'activation crée les échéances de paiement (une par mois couvert, 12
pour un contrat d'un an) et la résiliation annule les impayés, dans une seule transaction. Le jeton de formulaire
propre aux contrats est remplacé par le jeton commun (section 7).

**P4 (billly117)** : servlets et pages ajoutées (déclaration avec pièces, suivi client, traitement par l'agent
jusqu'à l'indemnisation). Les pièces sont contrôlées (type, taille, contenu) et rangées dans le dossier
`ASSURANCE_DOSSIER_PIECES`.

**P6 (Ryan)** : l'accueil client affiche les vraies données du client ; l'assistant répond aux questions du sujet
avec ses contrats, garanties et sinistres, même sans clé d'API.

## 7. Sécurité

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
