<%--
  Liste des utilisateurs (administrateur). Adresse : GET /admin/utilisateurs.
  Attributs : utilisateurs, roles (chaque r.libelle), q (recherche), roleFiltre (libellé du rôle filtré),
  erreurs (Map, clé q), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ADMINISTRATION</p>
            <h1>Utilisateurs</h1>
            <p>Recherchez un compte, filtrez par rôle ou créez un utilisateur.</p>
        </div>
        <div class="contract-heading-actions">
            <a class="primary-button" href="${pageContext.request.contextPath}/admin/utilisateurs/nouveau">Nouvel utilisateur</a>
        </div>
    </div>

    <form class="contract-filters" method="get" action="${pageContext.request.contextPath}/admin/utilisateurs">
        <label>
            <span>Recherche (nom, prénom ou e-mail)</span>
            <input name="q" maxlength="100" value="<c:out value='${q}'/>">
            <c:if test="${not empty erreurs.q}"><small class="field-error"><c:out value="${erreurs.q}"/></small></c:if>
        </label>
        <label>
            <span>Rôle</span>
            <select name="role">
                <option value="">Tous</option>
                <c:forEach var="r" items="${roles}">
                    <option value="<c:out value='${r.libelle}'/>" ${r.libelle == roleFiltre ? 'selected' : ''}><c:out value="${r.libelle}"/></option>
                </c:forEach>
            </select>
        </label>
        <button class="secondary-button" type="submit">Filtrer</button>
    </form>

    <section class="contract-panel">
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Nom</th>
                    <th>Prénom</th>
                    <th>E-mail</th>
                    <th>Rôle</th>
                    <th>État</th>
                    <th>Fiche</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="u" items="${utilisateurs}">
                    <tr>
                        <td><c:out value="${u.nom}"/></td>
                        <td><c:out value="${u.prenom}"/></td>
                        <td><c:out value="${u.email}"/></td>
                        <td><c:out value="${u.role.libelle}"/></td>
                        <td><c:out value="${u.actif ? 'Actif' : 'Désactivé'}"/></td>
                        <td><a class="table-link" href="${pageContext.request.contextPath}/admin/utilisateurs/fiche?id=<c:out value='${u.id}'/>">Ouvrir</a></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty utilisateurs}">
                    <tr><td colspan="6" class="empty-table">Aucun utilisateur.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
