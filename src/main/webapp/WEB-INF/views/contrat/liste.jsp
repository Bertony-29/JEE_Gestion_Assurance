<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:set var="baseContrats" value="${vueClient ? '/espace-client/contrats' : '/contrats'}" />

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">${vueClient ? 'ESPACE CLIENT' : 'GESTION COMMERCIALE'}</p>
            <h1>${vueClient ? 'Mes contrats' : 'Contrats d’assurance'}</h1>
            <p>${vueClient ? 'Consultez vos couvertures et leurs échéances.' : 'Recherchez, créez et pilotez le cycle de vie des contrats.'}</p>
        </div>
        <div class="contract-heading-actions">
            <span class="demo-badge">Données de démonstration</span>
            <c:if test="${not vueClient}">
                <a class="primary-button" href="${pageContext.request.contextPath}/contrats/nouveau">Nouveau contrat</a>
            </c:if>
        </div>
    </div>

    <div class="contract-stats" aria-label="Résumé des contrats">
        <article><span>Total</span><strong>${nombreTotal}</strong></article>
        <article><span>Actifs</span><strong>${nombreActifs}</strong></article>
        <article><span>En attente</span><strong>${nombreEnAttente}</strong></article>
    </div>

    <section class="contract-panel">
        <form class="contract-filters" method="get" action="${pageContext.request.contextPath}${baseContrats}">
            <label>
                <span>Rechercher</span>
                <input type="search" name="q" value="<c:out value='${recherche}'/>"
                       placeholder="Numéro, client ou type d’assurance">
            </label>
            <label>
                <span>Statut</span>
                <select name="statut">
                    <option value="">Tous les statuts</option>
                    <option value="EN_ATTENTE" ${statutFiltre == 'EN_ATTENTE' ? 'selected' : ''}>En attente</option>
                    <option value="ACTIF" ${statutFiltre == 'ACTIF' ? 'selected' : ''}>Actif</option>
                    <option value="SUSPENDU" ${statutFiltre == 'SUSPENDU' ? 'selected' : ''}>Suspendu</option>
                    <option value="EXPIRE" ${statutFiltre == 'EXPIRE' ? 'selected' : ''}>Expiré</option>
                    <option value="RESILIE" ${statutFiltre == 'RESILIE' ? 'selected' : ''}>Résilié</option>
                </select>
            </label>
            <button class="secondary-button" type="submit">Filtrer</button>
        </form>

        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Contrat</th>
                    <c:if test="${not vueClient}"><th>Client</th></c:if>
                    <th>Type</th>
                    <th>Période</th>
                    <th>Prime</th>
                    <th>Statut</th>
                    <th><span class="visually-hidden">Consulter</span></th>
                </tr>
                </thead>
                <tbody>
                <c:forEach items="${contrats}" var="contrat">
                    <tr>
                        <td><strong><c:out value="${contrat.numero}" /></strong></td>
                        <c:if test="${not vueClient}"><td><c:out value="${contrat.clientNom}" /></td></c:if>
                        <td><c:out value="${contrat.typeAssurance}" /></td>
                        <td><span class="date-range">${contrat.dateDebut}<br>au ${contrat.dateFin}</span></td>
                        <td><strong><fmt:formatNumber value="${contrat.prime}" minFractionDigits="2" maxFractionDigits="2" /> €</strong></td>
                        <td><span class="status-badge status-${contrat.statut}">${contrat.statut}</span></td>
                        <td><a class="table-link" href="${pageContext.request.contextPath}${baseContrats}/${contrat.id}">Voir</a></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty contrats}">
                    <tr><td class="empty-table" colspan="${vueClient ? 6 : 7}">Aucun contrat ne correspond aux filtres.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
