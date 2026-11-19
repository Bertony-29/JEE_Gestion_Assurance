<%--
  Liste des clients (agent). Adresse : GET /agent/clients.
  Attributs : clients (nom, prenom, email, numero, id, actif), q (recherche), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ESPACE AGENT</p>
            <h1>Clients</h1>
            <p>Recherchez un client par nom, prénom ou e-mail.</p>
        </div>
    </div>

    <form class="contract-filters" method="get" action="${pageContext.request.contextPath}/agent/clients">
        <label>
            <span>Recherche</span>
            <input name="q" maxlength="100" value="<c:out value='${q}'/>">
        </label>
        <span></span>
        <button class="secondary-button" type="submit">Rechercher</button>
    </form>

    <section class="contract-panel">
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Nom</th>
                    <th>Prénom</th>
                    <th>E-mail</th>
                    <th>Téléphone</th>
                    <th>État</th>
                    <th>Fiche</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="c" items="${clients}">
                    <tr>
                        <td><c:out value="${c.nom}"/></td>
                        <td><c:out value="${c.prenom}"/></td>
                        <td><c:out value="${c.email}"/></td>
                        <td><c:out value="${c.numero}"/></td>
                        <td><c:out value="${c.actif ? 'Actif' : 'Désactivé'}"/></td>
                        <td><a class="table-link" href="${pageContext.request.contextPath}/agent/clients/fiche?id=<c:out value='${c.id}'/>">Ouvrir</a></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty clients}">
                    <tr><td colspan="6" class="empty-table">Aucun client.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
