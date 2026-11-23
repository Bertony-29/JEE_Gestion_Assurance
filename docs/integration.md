# Ce qui a changé dans le code de chaque module (intégration du 19 novembre 2026)

Les branches de chacun ont été fusionnées dans une branche commune, puis harmonisées. Vos commits sont conservés à
votre nom. Voici ce qui a bougé, pour que vous retrouviez vos fichiers.

**Pour tout le monde**

- Une seule connexion à la base : `persistence/JpaManager` porte l'unique `EntityManagerFactory`, démarrée par
  `persistence/JpaContextListener`. `util/JPAUtil` reste le point d'accès à utiliser dans les DAO.
- Le schéma vient des scripts `sql/01` à `05`, rejouables. Hibernate ne crée ni ne modifie aucune table
  (`hibernate.hbm2ddl.auto=none` dans `persistence.xml`) ; en local, `ASSURANCE_HBM2DDL=validate` vérifie le schéma.
- Session commune (`util/SessionUtil`) : après connexion, la session contient `utilisateurId`, `role` (CLIENT,
  AGENT ou ADMIN), `prenom` et `nom`. Dans une servlet, `SessionUtil.exiger(req, resp, rôles...)` vérifie le rôle.
- Un filtre commun (`filter/FiltreAcces`) contrôle chaque adresse avant la servlet (voir la section « Sécurité » du README).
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
propre aux contrats est remplacé par le jeton commun (section « Sécurité » du README).

**P4 (billly117)** : servlets et pages ajoutées (déclaration avec pièces, suivi client, traitement par l'agent
jusqu'à l'indemnisation). Les pièces sont contrôlées (type, taille, contenu) et rangées dans le dossier
`ASSURANCE_DOSSIER_PIECES`.

**P6 (Ryan)** : l'accueil client affiche les vraies données du client ; l'assistant répond aux questions du sujet
avec ses contrats, garanties et sinistres, même sans clé d'API.
