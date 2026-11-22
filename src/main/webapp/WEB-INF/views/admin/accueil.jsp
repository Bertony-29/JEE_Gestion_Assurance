<%--
  Tableau de bord de l'administrateur. Adresse : GET /admin.
  Attributs : compteurs (Map ordonnée libellé vers nombre, Map<String,Long>), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ADMINISTRATION</p>
            <h1>Tableau de bord administrateur</h1>
        </div>
    </div>

    <section class="contract-panel">
        <dl class="detail-list">
            <c:forEach var="c" items="${compteurs}">
                <div><dt><c:out value="${c.key}"/></dt><dd><c:out value="${c.value}"/></dd></div>
            </c:forEach>
        </dl>
        <c:if test="${empty compteurs}"><p class="muted-text">Aucune donnée à afficher.</p></c:if>
    </section>

    <nav class="contract-heading-actions" aria-label="Accès rapides">
        <a class="secondary-button" href="${pageContext.request.contextPath}/admin/utilisateurs">Utilisateurs</a>
        <a class="secondary-button" href="${pageContext.request.contextPath}/admin/roles">Rôles</a>
        <a class="secondary-button" href="${pageContext.request.contextPath}/admin/types-assurance">Types d'assurance</a>
        <a class="secondary-button" href="${pageContext.request.contextPath}/garanties">Garanties</a>
        <a class="secondary-button" href="${pageContext.request.contextPath}/contrats">Contrats</a>
        <a class="secondary-button" href="${pageContext.request.contextPath}/sinistres">Sinistres</a>
        <a class="secondary-button" href="${pageContext.request.contextPath}/paiements">Paiements</a>
        <a class="secondary-button" href="${pageContext.request.contextPath}/statistiques">Statistiques</a>
    </nav>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
