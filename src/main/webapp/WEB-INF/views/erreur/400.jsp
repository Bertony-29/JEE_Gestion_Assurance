<%-- Page d'erreur 400 (requête mal formée, par exemple une adresse refusée par FiltreAcces), déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Requête invalide" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<section class="panel">
    <h1>Requête invalide</h1>
    <p>L'adresse ou les informations envoyées ne sont pas valides. Vérifiez l'adresse et réessayez.</p>
    <p><a href="${pageContext.request.contextPath}/">Retour à l'accueil</a></p>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
