# Utilisation du layout JSP commun

Le layout commun est composé de :

- `WEB-INF/jspf/header.jspf`
- `WEB-INF/jspf/footer.jspf`
- `assets/css/app.css`

## Dans la servlet

Avant d'afficher la JSP, définir le titre et l'entrée de menu active :

```java
request.setAttribute("pageTitle", "Mes contrats");
request.setAttribute("activePage", "contrats");
request.getRequestDispatcher("/WEB-INF/views/contrat/liste.jsp")
        .forward(request, response);
```

Valeurs prévues pour `activePage` : `accueil`, `contrats`, `sinistres`,
`paiements`, `statistiques`, `agent`, `admin` et `utilisateurs`.

Tant que l'authentification n'est pas intégrée, la servlet peut aussi fournir :

```java
request.setAttribute("roleUtilisateur", "CLIENT");
request.setAttribute("prenomClient", "Prénom de test");
```

Quand P1 aura livré l'authentification, le layout utilisera automatiquement
`sessionScope.utilisateurConnecte`, son prénom et `role.libelle`.

## Dans la JSP

La vue ne doit contenir que le contenu propre à la page, placé entre les deux
inclusions :

```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="panel">
    <h1>Contenu du module</h1>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
```

Les modules conservent leurs propres packages, servlets et JSP. Les changements
du header, du footer ou de la feuille de style commune passent par P6 afin
d'éviter les conflits Git.
