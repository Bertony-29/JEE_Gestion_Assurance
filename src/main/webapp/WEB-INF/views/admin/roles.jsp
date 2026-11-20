<%--
  Gestion des rôles (administrateur). Adresse : GET /admin/roles ;
  formulaires POST /admin/roles/creer, /admin/roles/renommer, /admin/roles/supprimer.
  Attributs : roles (r.id, r.libelle, r.nombreUtilisateurs, r.protege, r.supprimable), erreurs (Map : libelle, renommer),
  libelle (saisie de création), renommerId, renommerLibelle, pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ADMINISTRATION</p>
            <h1>Rôles</h1>
            <p>Créez, renommez ou supprimez un rôle. Les rôles protégés ne sont pas modifiables.</p>
        </div>
    </div>

    <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/admin/roles/creer">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <div class="form-grid">
            <label>
                <span>Nouveau rôle *</span>
                <input name="libelle" maxlength="50" required value="<c:out value='${libelle}'/>">
                <c:if test="${not empty erreurs.libelle}"><small class="field-error"><c:out value="${erreurs.libelle}"/></small></c:if>
            </label>
        </div>
        <div class="form-actions">
            <button class="primary-button button-reset" type="submit">Créer le rôle</button>
        </div>
    </form>

    <section class="contract-panel">
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Libellé</th>
                    <th>Utilisateurs</th>
                    <th>Renommer</th>
                    <th>Suppression</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="r" items="${roles}">
                    <tr>
                        <td><c:out value="${r.libelle}"/></td>
                        <td><c:out value="${r.nombreUtilisateurs}"/></td>
                        <td>
                            <c:choose>
                                <c:when test="${not r.protege}">
                                    <form class="contract-actions" method="post" action="${pageContext.request.contextPath}/admin/roles/renommer">
                                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                                        <input type="hidden" name="id" value="<c:out value='${r.id}'/>">
                                        <input name="libelle" maxlength="50" required aria-label="Nouveau libellé"
                                               value="<c:out value='${renommerId == r.id ? renommerLibelle : r.libelle}'/>">
                                        <button class="secondary-button" type="submit">Renommer</button>
                                    </form>
                                    <c:if test="${renommerId == r.id and not empty erreurs.renommer}">
                                        <small class="field-error"><c:out value="${erreurs.renommer}"/></small>
                                    </c:if>
                                </c:when>
                                <c:otherwise><span class="muted-text">Protégé</span></c:otherwise>
                            </c:choose>
                        </td>
                        <td>
                            <c:if test="${r.supprimable}">
                                <form method="post" action="${pageContext.request.contextPath}/admin/roles/supprimer">
                                    <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                                    <input type="hidden" name="id" value="<c:out value='${r.id}'/>">
                                    <button class="danger-button" type="submit">Supprimer</button>
                                </form>
                            </c:if>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty roles}">
                    <tr><td colspan="4" class="empty-table">Aucun rôle.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
