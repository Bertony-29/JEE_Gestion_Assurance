<%--
  Liste des types d'assurance (administrateur), préparée par TypesAssuranceServlet.
  Attributs : types (List de TypeAssurance : id, nom, code, prixBase, actif, garanties), et ceux
  du layout commun (pageTitle, activePage).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ADMINISTRATION</p>
            <h1>Types d'assurance</h1>
        </div>
        <div class="contract-heading-actions">
            <a class="primary-button" href="${ctx}/admin/types-assurance/nouveau">Nouveau type</a>
        </div>
    </div>

    <section class="contract-panel">
        <c:choose>
            <c:when test="${empty types}">
                <p class="muted-text">Aucun type d'assurance.</p>
            </c:when>
            <c:otherwise>
                <div class="contract-table-wrapper">
                    <table class="contract-table">
                        <thead>
                            <tr>
                                <th>Nom</th>
                                <th>Code</th>
                                <th>Prix de base</th>
                                <th>Garanties</th>
                                <th>État</th>
                            </tr>
                        </thead>
                        <tbody>
                            <c:forEach items="${types}" var="t">
                                <tr>
                                    <td><a class="table-link" href="${ctx}/admin/types-assurance/detail?id=${t.id}"><c:out value="${t.nom}"/></a></td>
                                    <td><c:out value="${t.code}"/></td>
                                    <td class="sans-retour"><fmt:formatNumber value="${t.prixBase}" minFractionDigits="2" maxFractionDigits="2"/> €</td>
                                    <td>${fn:length(t.garanties)}</td>
                                    <td>
                                        <c:choose>
                                            <c:when test="${t.actif}"><span class="status-badge status-ACTIF">Actif</span></c:when>
                                            <c:otherwise><span class="status-badge status-EXPIRE">Inactif</span></c:otherwise>
                                        </c:choose>
                                    </td>
                                </tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
