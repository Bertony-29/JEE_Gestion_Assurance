# Configuration de l'assistant IA

L'assistant choisit automatiquement son mode au démarrage de Tomcat :

- avec `GROQ_API_KEY`, il appelle l'API Responses de Groq ;
- sans cette variable, il reste en mode démonstration local.

## Configuration dans IntelliJ IDEA

1. Ouvrir **Run > Edit Configurations**.
2. Sélectionner la configuration Tomcat utilisée par le projet.
3. Dans **Environment variables**, ajouter `GROQ_API_KEY` avec la clé du projet.
4. Facultatif : ajouter `GROQ_MODEL=openai/gpt-oss-20b` pour choisir explicitement le modèle.
5. Redémarrer complètement Tomcat afin qu'il relise les variables.

Le fichier `.env.example` sert seulement de modèle. Java et Tomcat ne chargent
pas automatiquement un fichier `.env`, et une vraie clé ne doit jamais être
enregistrée dans le dépôt Git.

## Comportement et limites

- Les réponses sont limitées à 600 jetons de sortie afin de préserver le quota et de terminer correctement les réponses.
- Le SDK Java OpenAI est utilisé uniquement comme client compatible, avec l'URL de base Groq.
- Le niveau gratuit de `openai/gpt-oss-20b` est actuellement limité à 30 requêtes
  par minute, 1 000 par jour, 8 000 jetons par minute et 200 000 jetons par jour.
- Les données du client connecté (contrats, garanties, sinistres, échéances, retards
  et catalogue des garanties, sans identifiant technique ni courriel) sont jointes
  à chaque appel. L'historique de la conversation reste côté serveur.
- Sans clé, le mode simulé répond aux six questions du sujet avec ces mêmes données.
- L'appel distant a un délai de 15 secondes et une reprise ; ensuite, l'assistant
  se replie sur le mode simulé.
- Une question compte 500 caractères au plus ; au-delà, elle est refusée (réponse 400).
- L'historique est limité à 20 messages, gardés en session.
- Si l'appel distant échoue, une réponse locale de secours est affichée et le
  détail technique est écrit dans les journaux Tomcat.
- Les formulaires sont protégés par un jeton CSRF et une session ne peut pas
  envoyer plus de 12 questions par minute.
