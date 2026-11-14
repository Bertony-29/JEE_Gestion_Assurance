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

## Assistant client

L'assistant fonctionne sans configuration en mode démonstration. Pour activer
les réponses générées par Groq dans Tomcat, suivre
[`docs/assistant-ia.md`](docs/assistant-ia.md). Aucune clé API ne doit être
ajoutée au dépôt.
