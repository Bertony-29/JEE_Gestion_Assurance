# Connexion locale à Supabase

Le projet utilise le Session pooler Supabase afin de fonctionner sur les réseaux IPv4. La connexion est initialisée une seule fois au démarrage de Tomcat et fermée proprement à son arrêt.

## Paramètres communs

Ces paramètres ne sont pas secrets et sont déjà fournis par la configuration du projet :

```text
Hôte : aws-0-eu-west-1.pooler.supabase.com
Port : 5432
Base : postgres
Utilisateur : postgres.ijhizlqsurnohxecfryg
SSL : obligatoire
```

## Configuration dans IntelliJ

1. Ouvrir **Run**, puis **Edit Configurations**.
2. Sélectionner la configuration Tomcat du projet.
3. Décocher **Store as project file** afin de garder le secret local.
4. Ouvrir **Startup Connection**.
5. Ajouter la variable `SUPABASE_DB_PASSWORD` avec le mot de passe de la base.
6. Valider, arrêter complètement Tomcat, puis relancer la configuration.

Les variables `SUPABASE_DB_URL` et `SUPABASE_DB_USER` sont facultatives. Elles permettent de remplacer les paramètres communs pour un environnement particulier.

## Sécurité du schéma partagé

Hibernate est configuré avec `hibernate.hbm2ddl.auto=none`. Il ne crée, ne modifie et ne supprime donc aucune table automatiquement. Les évolutions du schéma doivent être décidées par le groupe et appliquées avec une migration SQL commune.

Le pool HikariCP conserve zéro connexion inutilisée et autorise au maximum deux connexions par application. Cette limite est adaptée aux six environnements de développement du groupe.

## Vérification

La console Tomcat doit contenir une ligne semblable à :

```text
Connexion Supabase active : postgres.ijhizlqsurnohxecfryg via aws-0-eu-west-1.pooler.supabase.com:5432
```

Si le mot de passe est absent ou si Supabase est inaccessible, l'application reste disponible en mode démonstration et une erreur est inscrite dans les journaux Tomcat.

La P3 utilise encore `ContratDemoService`. Son branchement sur `ContratService` sera effectué lorsque la table `contrats` contiendra toutes les colonnes prévues par le modèle commun.
