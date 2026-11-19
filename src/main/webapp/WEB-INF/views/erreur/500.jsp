<%-- Page d'erreur 500, déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Erreur interne" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<section class="panel">
    <h1>Erreur interne</h1>
    <p>Une erreur inattendue est survenue. Réessayez plus tard.</p>
    <p><a href="${pageContext.request.contextPath}/">Retour à l'accueil</a></p>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
