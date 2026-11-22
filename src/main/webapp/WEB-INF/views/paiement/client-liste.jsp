<%--
  Page « Mes paiements » du client connecté (module P5), préparée par ClientPaiementsServlet.
  Attributs : filtre, paiements, totaux (paye, du, total), modes, nomsTypes (identifiant de type vers nom),
  erreurs, ligneEnErreur (après un refus), flash, et ceux du layout commun (pageTitle, activePage...).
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
            <p class="eyebrow">ESPACE CLIENT</p>
            <h1>Mes paiements</h1>
            <p>Consultez vos échéances et réglez celles qui sont dues.</p>
        </div>
        <nav class="contract-heading-actions" aria-label="Filtres des paiements">
            <a href="${ctx}/espace-client/paiements?filtre=tout" class="${filtre == 'tout' ? 'primary-button' : 'secondary-button'}">Tous</a>
            <a href="${ctx}/espace-client/paiements?filtre=effectues" class="${filtre == 'effectues' ? 'primary-button' : 'secondary-button'}">Effectués</a>
            <a href="${ctx}/espace-client/paiements?filtre=attente" class="${filtre == 'attente' ? 'primary-button' : 'secondary-button'}">En attente</a>
            <a href="${ctx}/espace-client/paiements?filtre=echeances" class="${filtre == 'echeances' ? 'primary-button' : 'secondary-button'}">Échéances à 30 jours</a>
        </nav>
    </div>

    <c:if test="${not empty flash}">
        <p class="alert alert-success"><c:out value="${flash}"/></p>
    </c:if>

    <c:if test="${not empty erreurs}">
        <div class="alert alert-error">
            <ul>
                <c:forEach var="e" items="${erreurs}">
                    <li><c:if test="${not empty e.key}"><c:out value="${e.key}"/> : </c:if><c:out value="${e.value}"/></li>
                </c:forEach>
            </ul>
        </div>
    </c:if>

    <div class="contract-stats" aria-label="Totaux de la liste affichée">
        <article><span>Payé</span><strong><fmt:formatNumber value="${totaux.paye}" pattern="#,##0.00 €"/></strong></article>
        <article><span>Reste dû</span><strong><fmt:formatNumber value="${totaux.du}" pattern="#,##0.00 €"/></strong></article>
        <article><span>Total hors annulés</span><strong><fmt:formatNumber value="${totaux.total}" pattern="#,##0.00 €"/></strong></article>
    </div>

    <section class="contract-panel">
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Échéance</th>
                    <th>Contrat</th>
                    <th>Montant</th>
                    <th>Statut</th>
                    <th>Règlement</th>
                    <th>Action</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="p" items="${paiements}">
                    <tr>
                        <td>
                            <fmt:parseDate value="${p.dateEcheance}" pattern="yyyy-MM-dd" var="dateEcheance"/>
                            <fmt:formatDate value="${dateEcheance}" pattern="dd/MM/yyyy"/>
                        </td>
                        <td><strong><c:out value="${p.contrat.numero}"/></strong> (<c:out value="${nomsTypes[p.contrat.typeAssuranceId]}"/>)</td>
                        <td class="sans-retour"><strong><fmt:formatNumber value="${p.montant}" pattern="#,##0.00 €"/></strong></td>
                        <td>
                            <c:set var="statutBadge" value="${p.statut}"/>
                            <%@ include file="/WEB-INF/views/paiement/fragment-badge-statut.jsp" %>
                        </td>
                        <td>
                            <c:if test="${p.statut == 'PAYE'}">
                                <fmt:parseDate value="${p.datePaiement}" pattern="yyyy-MM-dd" var="datePaiement"/>
                                <span class="date-range">le <fmt:formatDate value="${datePaiement}" pattern="dd/MM/yyyy"/>,
                                <c:out value="${p.mode.libelle}"/></span>
                            </c:if>
                        </td>
                        <td>
                            <c:if test="${p.statut.estDu()}">
                                <form class="contract-actions" method="post" action="${ctx}/espace-client/paiements/payer">
                                    <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                                    <input type="hidden" name="id" value="<c:out value='${p.id}'/>">
                                    <input type="hidden" name="filtre" value="<c:out value='${filtre}'/>">
                                    <select name="mode" aria-label="Mode de paiement">
                                        <c:forEach var="m" items="${modes}">
                                            <option value="<c:out value='${m}'/>"
                                                ${ligneEnErreur == p.id and m.name() == param.mode ? 'selected' : ''}><c:out value="${m.libelle}"/></option>
                                        </c:forEach>
                                    </select>
                                    <button class="secondary-button" type="submit">Payer</button>
                                </form>
                            </c:if>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty paiements}">
                    <tr><td class="empty-table" colspan="6">Aucun paiement pour ce filtre.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
