<%--
  Liste des contrats avec recherche et filtres (module P3), préparée par ContratServlet.
  Attributs : contrats, q, statutChoisi, typeIdChoisi, clientIdChoisi, statuts, types, erreurs, peutEcrire.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">GESTION DES CONTRATS</p>
            <h1>Contrats d'assurance</h1>
            <p>Recherchez un contrat par numéro, client ou type, puis ouvrez sa fiche.</p>
        </div>
        <div class="contract-heading-actions">
            <c:if test="${peutEcrire}">
                <a class="primary-button" href="${ctx}/contrats/nouveau">Nouveau contrat</a>
            </c:if>
        </div>
    </div>

    <c:if test="${not empty erreurs.global}">
        <p class="alert alert-error"><c:out value="${erreurs.global}"/></p>
    </c:if>

    <section class="contract-panel">
        <form class="contract-filters" method="get" action="${ctx}/contrats">
            <label>
                <span>Recherche</span>
                <input type="text" name="q" value="<c:out value='${q}'/>" placeholder="Numéro, client, type">
                <c:if test="${not empty erreurs.q}"><small class="field-error"><c:out value="${erreurs.q}"/></small></c:if>
            </label>
            <label>
                <span>Statut</span>
                <select name="statut">
                    <option value="">Tous</option>
                    <c:forEach var="s" items="${statuts}">
                        <option value="<c:out value='${s}'/>" ${statutChoisi == s.name() ? 'selected' : ''}><c:out value="${s.libelle}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty erreurs.statut}"><small class="field-error"><c:out value="${erreurs.statut}"/></small></c:if>
            </label>
            <label>
                <span>Type d'assurance</span>
                <select name="typeId">
                    <option value="">Tous</option>
                    <c:forEach var="t" items="${types}">
                        <option value="${t.id}" ${typeIdChoisi == t.id ? 'selected' : ''}><c:out value="${t.nom}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty erreurs.typeId}"><small class="field-error"><c:out value="${erreurs.typeId}"/></small></c:if>
            </label>
            <c:if test="${not empty clientIdChoisi}">
                <input type="hidden" name="clientId" value="${clientIdChoisi}">
            </c:if>
            <button class="secondary-button" type="submit">Filtrer</button>
        </form>
        <c:if test="${not empty clientIdChoisi}">
            <p class="muted-text">
                Contrats d'un seul client.
                <a class="back-link" href="${ctx}/contrats">Retirer le filtre client</a>
            </p>
        </c:if>
        <c:if test="${not empty erreurs.clientId}">
            <p class="form-error"><c:out value="${erreurs.clientId}"/></p>
        </c:if>
    </section>

    <section class="contract-panel">
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Numéro</th>
                    <th>Client</th>
                    <th>Type</th>
                    <th>Début</th>
                    <th>Fin</th>
                    <th>Prime</th>
                    <th>Statut</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="c" items="${contrats}">
                    <tr>
                        <td><a class="table-link" href="${ctx}/contrats/${c.id}"><c:out value="${c.numero}"/></a></td>
                        <td><c:out value="${c.client.prenom} ${c.client.nom}"/></td>
                        <td><c:out value="${c.typeAssurance.nom}"/></td>
                        <td><c:out value="${c.dateDebut}"/></td>
                        <td><c:out value="${c.dateFin}"/></td>
                        <td><fmt:formatNumber value="${c.prime}" pattern="#,##0.00 €"/></td>
                        <td><span class="status-badge status-<c:out value='${c.statut}'/>"><c:out value="${c.statut.libelle}"/></span></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty contrats}">
                    <tr><td colspan="7" class="empty-table">Aucun contrat.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
