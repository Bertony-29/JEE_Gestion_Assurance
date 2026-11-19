# JEE Gestion Assurance

Application Java EE de gestion d'assurance réalisée avec Jakarta Servlet/JSP,
Maven, Tomcat 10 et PostgreSQL.

## Construire et tester

Prérequis : JDK 21 et Maven.

```powershell
mvn clean test
mvn package
```

Le WAR généré se trouve dans `target/j2e_assurance.war`.

## Lancer en local

1. Créer une base PostgreSQL locale puis jouer les scripts `sql/01_utilisateurs.sql` à
   `sql/05_paiements.sql` dans l'ordre des numéros.
2. Définir les variables d'environnement (modèle : `.env.example`) : `SUPABASE_DB_URL`,
   `SUPABASE_DB_USER`, `SUPABASE_DB_PASSWORD`, `ASSURANCE_HBM2DDL=validate`.
3. Construire avec `mvn clean package` et déployer `target/j2e_assurance.war` dans Tomcat 10.
4. Ouvrir `/connexion` : chaque rôle est redirigé vers son accueil (`/admin`, `/agent`,
   `/espace-client`). Sans base joignable, les pages répondent 503.

Tests avec base : définir `ASSURANCE_TESTS_BASE_URL`, `ASSURANCE_TESTS_BASE_UTILISATEUR` et
`ASSURANCE_TESTS_BASE_MOT_DE_PASSE` (base locale uniquement) ; sans elles, ces tests sont ignorés.

## Base de données Supabase

En production, la connexion utilise le Session pooler Supabase. Suivre
[`docs/connexion-supabase.md`](docs/connexion-supabase.md). Le mot de passe ne
doit jamais être ajouté au dépôt.

## Assistant client

L'assistant fonctionne sans configuration en mode démonstration. Pour activer
les réponses générées par Groq dans Tomcat, suivre
[`docs/assistant-ia.md`](docs/assistant-ia.md). Aucune clé API ne doit être
ajoutée au dépôt.
