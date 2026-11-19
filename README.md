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

## Base de données Supabase

La connexion PostgreSQL utilise le Session pooler Supabase et une variable
d'environnement locale. Suivre
[`docs/connexion-supabase.md`](docs/connexion-supabase.md). Le mot de passe ne
doit jamais être ajouté au dépôt.

## Assistant client

L'assistant fonctionne sans configuration en mode démonstration. Pour activer
les réponses générées par Groq dans Tomcat, suivre
[`docs/assistant-ia.md`](docs/assistant-ia.md). Aucune clé API ne doit être
ajoutée au dépôt.
