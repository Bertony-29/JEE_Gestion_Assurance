<%-- Page d'erreur 403, déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Accès refusé" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<section class="panel">
    <h1>Accès refusé</h1>
    <p>Vous n'avez pas les droits nécessaires pour consulter cette page.</p>
    <p><a href="${pageContext.request.contextPath}/">Retour à l'accueil</a></p>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
