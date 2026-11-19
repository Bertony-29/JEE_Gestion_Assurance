<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:set var="baseContrats" value="${vueClient ? '/espace-client/contrats' : '/contrats'}" />

<section class="contract-page">
    <a class="back-link" href="${pageContext.request.contextPath}${baseContrats}">← Retour aux contrats</a>
    <div class="contract-detail-heading">
        <div>
            <p class="eyebrow">CONTRAT <c:out value="${contrat.numero}" /></p>
            <h1><c:out value="${contrat.typeAssurance}" /></h1>
            <p>Souscrit par <strong><c:out value="${contrat.clientNom}" /></strong></p>
        </div>
        <span class="status-badge status-${contrat.statut}">${contrat.statut}</span>
    </div>

    <c:if test="${not empty param.succes}"><p class="alert alert-success"><c:out value="${param.succes}" /></p></c:if>
    <c:if test="${not empty param.erreur}"><p class="alert alert-error"><c:out value="${param.erreur}" /></p></c:if>

    <div class="contract-detail-grid">
        <section class="contract-panel contract-information">
            <h2>Informations du contrat</h2>
            <dl class="detail-list">
                <div><dt>Numéro</dt><dd><c:out value="${contrat.numero}" /></dd></div>
                <div><dt>Date de début</dt><dd>${contrat.dateDebut}</dd></div>
                <div><dt>Date de fin</dt><dd>${contrat.dateFin}</dd></div>
                <div><dt>Prime</dt><dd><fmt:formatNumber value="${contrat.prime}" minFractionDigits="2" maxFractionDigits="2" /> €</dd></div>
                <c:if test="${not empty contrat.numeroContratPrecedent}">
                    <div><dt>Renouvellement de</dt><dd><c:out value="${contrat.numeroContratPrecedent}" /></dd></div>
                </c:if>
            </dl>
        </section>

        <section class="contract-panel">
            <h2>Garanties</h2>
            <c:choose>
                <c:when test="${empty contrat.garanties}"><p class="muted-text">Aucune garantie associée.</p></c:when>
                <c:otherwise>
                    <ul class="coverage-list">
                        <c:forEach items="${contrat.garanties}" var="garantie">
                            <li><span>✓</span><c:out value="${garantie}" /></li>
                        </c:forEach>
                    </ul>
                </c:otherwise>
            </c:choose>
        </section>
    </div>

    <c:if test="${not vueClient}">
        <section class="contract-panel contract-actions-panel">
            <div><p class="eyebrow">ACTIONS</p><h2>Gérer le cycle de vie</h2></div>
            <div class="contract-actions">
                <c:if test="${contrat.modifiable}">
                    <a class="secondary-button" href="${pageContext.request.contextPath}/contrats/${contrat.id}/modifier">Modifier</a>
                </c:if>
                <c:if test="${contrat.renouvelable}">
                    <a class="secondary-button" href="${pageContext.request.contextPath}/contrats/${contrat.id}/renouveler">Renouveler</a>
                </c:if>
                <c:if test="${contrat.activable}">
                    <form method="post" action="${pageContext.request.contextPath}/contrats/${contrat.id}/statut">
                        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                        <input type="hidden" name="action" value="activer">
                        <button class="primary-button button-reset" type="submit">Activer</button>
                    </form>
                </c:if>
                <c:if test="${contrat.suspendable}">
                    <form method="post" action="${pageContext.request.contextPath}/contrats/${contrat.id}/statut">
                        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                        <input type="hidden" name="action" value="suspendre">
                        <button class="secondary-button" type="submit">Suspendre</button>
                    </form>
                </c:if>
                <c:if test="${contrat.resiliable}">
                    <form method="post" action="${pageContext.request.contextPath}/contrats/${contrat.id}/statut"
                          onsubmit="return confirm('Confirmer la résiliation définitive de ce contrat ?');">
                        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                        <input type="hidden" name="action" value="resilier">
                        <button class="danger-button" type="submit">Résilier</button>
                    </form>
                </c:if>
            </div>
        </section>
    </c:if>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
