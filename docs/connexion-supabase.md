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

Hibernate est configuré avec `hibernate.hbm2ddl.auto=none`. Il ne crée, ne modifie et ne supprime donc aucune table automatiquement. Ne définissez jamais `ASSURANCE_HBM2DDL=update` sur Supabase : cette variable sert à la base locale (`validate` conseillé).

Le schéma attendu par le code est celui des scripts `sql/01_utilisateurs.sql` à `sql/05_paiements.sql`, joués dans l'ordre des numéros. Ils sont rejouables, mais les appliquer sur Supabase est une décision du groupe : voyez avec Maikel avant de le faire.

Le pool HikariCP conserve zéro connexion inutilisée et autorise au maximum deux connexions par application. Cette limite est adaptée aux six environnements de développement du groupe.

## Vérification

La console Tomcat doit contenir une ligne semblable à :

```text
Connexion PostgreSQL active : postgres.ijhizlqsurnohxecfryg via aws-0-eu-west-1.pooler.supabase.com:5432
```

Si le mot de passe est absent, aucune connexion n'est ouverte : le journal contient « Base de données non configurée (SUPABASE_DB_PASSWORD absente) » et les pages qui lisent la base répondent 503. Si Supabase est injoignable au démarrage, le journal contient « Connexion PostgreSQL indisponible » ; les pages répondent 503 et l'application retente la connexion à la demande, sans redémarrer Tomcat.

Tous les modules, contrats compris, lisent et écrivent dans cette base par `ContratService` et les autres services : il n'y a plus de service de démonstration en mémoire.
