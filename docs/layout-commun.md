# Utilisation du layout JSP commun

Le layout commun est composé de :

- `WEB-INF/jspf/header.jspf` : en-tête, menu selon le rôle, message flash ;
- `WEB-INF/jspf/footer.jspf` : pied de page, fenêtre de confirmation, scripts communs ;
- `WEB-INF/jspf/csrf.jspf` : champ caché du jeton anti-CSRF, à inclure dans chaque formulaire POST ;
- `WEB-INF/tags/date.tag` : affichage d'une date au format français (`<ga:date valeur="${...}"/>`) ;
- `assets/css/app.css` : feuille de style unique.

## Dans la servlet

Avant d'afficher la JSP, définir le titre et l'entrée de menu active :

```java
request.setAttribute("pageTitle", "Mes contrats");
request.setAttribute("activePage", "contrats");
request.getRequestDispatcher("/WEB-INF/views/contrat/liste.jsp")
        .forward(request, response);
```

Valeurs de `activePage` reconnues par le menu : `accueil`, `admin`, `agent`, `assistant`, `clients`,
`contrats`, `garanties`, `paiements`, `profil`, `roles`, `sinistres`, `statistiques`, `types-assurance`
et `utilisateurs`.

L'en-tête lit le rôle et le prénom dans la session (`sessionScope.role`, `sessionScope.prenom`) : ils sont
posés à la connexion (`ConnexionServlet`) et rafraîchis par `FiltreAcces` et `ProfilServlet`. Un message
à afficher après une redirection passe par `SessionUtil.flash(request, SessionUtil.SUCCES, "...")` (ou
`SessionUtil.ERREUR`) : l'en-tête l'affiche une fois en haut de la page suivante, puis le retire.

## Dans la JSP

La vue ne contient que le contenu propre à la page, placé entre les deux inclusions :

```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="carte">
    <h1>Contenu du module</h1>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
```
