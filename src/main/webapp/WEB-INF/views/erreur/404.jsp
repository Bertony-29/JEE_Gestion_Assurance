<%-- Page d'erreur 404, déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Page introuvable" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<section class="panel">
    <h1>Page introuvable</h1>
    <p>La page demandée n'existe pas ou n'est pas accessible.</p>
    <p><a href="${pageContext.request.contextPath}/">Retour à l'accueil</a></p>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
