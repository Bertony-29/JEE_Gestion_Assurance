<%--
  Contenu d'une page d'erreur (pages de WEB-INF/views/erreur, déclarées dans web.xml) : le code en grand,
  un titre, une explication et un lien vers l'accueil, mis en forme par les classes page-erreur de app.css.

      <ga:erreur code="404" titre="Page introuvable" message="La page demandée n'existe pas."/>

  Les trois valeurs sont écrites en dur dans les pages d'erreur : rien à échapper.
--%>
<%@ tag body-content="empty" pageEncoding="UTF-8" %>
<%@ attribute name="code" required="true" %>
<%@ attribute name="titre" required="true" %>
<%@ attribute name="message" required="true" %>
<section class="page-erreur">
    <p class="page-erreur-code">${code}</p>
    <h1>${titre}</h1>
    <p>${message}</p>
    <a class="bouton" href="${pageContext.request.contextPath}/">Retour à l'accueil</a>
</section>
