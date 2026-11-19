<%-- Tableau de bord provisoire de l'administrateur (/admin). Attributs : pageTitle, activePage. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<section class="panel">
    <h1>Tableau de bord administrateur</h1>
    <p>Bonjour <c:out value="${sessionScope.prenom}"/>. Choisissez une rubrique dans le menu.</p>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
