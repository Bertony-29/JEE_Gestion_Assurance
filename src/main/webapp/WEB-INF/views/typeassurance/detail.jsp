<%--
  Détail d'un type d'assurance (administrateur), préparé par TypesAssuranceServlet.
  Attributs : type (TypeAssurance), garanties (List de Garantie triée : nom, description),
  primeIndicative (BigDecimal), explicationPrime (String), calculPropre (boolean), et ceux du
  layout commun (pageTitle, activePage).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <a class="retour" href="${ctx}/admin/types-assurance">Retour à la liste des types d'assurance</a>

    <div class="contract-heading">
        <div>
            <p class="eyebrow">TYPE D'ASSURANCE</p>
            <h1><c:out value="${type.nom}"/></h1>
        </div>
        <div class="contract-heading-actions">
            <a class="secondary-button" href="${ctx}/admin/types-assurance/modifier?id=${type.id}">Modifier</a>
            <form method="post" action="${ctx}/admin/types-assurance/activer">
                <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                <input type="hidden" name="id" value="<c:out value='${type.id}'/>">
                <input type="hidden" name="actif" value="${type.actif ? 'false' : 'true'}">
                <button class="secondary-button" type="submit">${type.actif ? 'Désactiver' : 'Activer'}</button>
            </form>
            <form method="post" action="${ctx}/admin/types-assurance/supprimer"
                  onsubmit="return confirm('Supprimer ce type ?')">
                <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                <input type="hidden" name="id" value="<c:out value='${type.id}'/>">
                <button class="danger-button" type="submit">Supprimer</button>
            </form>
        </div>
    </div>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Nom</dt><dd><c:out value="${type.nom}"/></dd></div>
            <div><dt>Code</dt><dd><c:out value="${empty type.code ? 'aucun' : type.code}"/></dd></div>
            <div><dt>Description</dt><dd><c:out value="${type.description}"/></dd></div>
            <div><dt>Prix de base</dt><dd><fmt:formatNumber value="${type.prixBase}" minFractionDigits="2" maxFractionDigits="2"/> €</dd></div>
            <div>
                <dt>État</dt>
                <dd>
                    <c:choose>
                        <c:when test="${type.actif}"><span class="status-badge status-ACTIF">Actif</span></c:when>
                        <c:otherwise><span class="status-badge status-EXPIRE">Inactif</span></c:otherwise>
                    </c:choose>
                </dd>
            </div>
        </dl>
    </section>

    <section class="contract-panel">
        <h2>Garanties disponibles</h2>
        <c:choose>
            <c:when test="${empty garanties}">
                <p class="muted-text">Aucune garantie.</p>
            </c:when>
            <c:otherwise>
                <ul class="coverage-list">
                    <c:forEach items="${garanties}" var="g">
                        <li>
                            <strong><c:out value="${g.nom}"/></strong>
                            <c:if test="${not empty g.description}">
                                <span class="muted-text"><c:out value="${g.description}"/></span>
                            </c:if>
                        </li>
                    </c:forEach>
                </ul>
            </c:otherwise>
        </c:choose>
    </section>

    <section class="contract-panel">
        <h2>Prime annuelle indicative</h2>
        <p><strong><fmt:formatNumber value="${primeIndicative}" minFractionDigits="2" maxFractionDigits="2"/> €</strong></p>
        <p><c:out value="${explicationPrime}"/></p>
        <p class="muted-text">${calculPropre ? 'Calcul propre à ce type' : 'Calcul par défaut'}</p>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
