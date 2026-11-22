<%--
  Liste des paiements côté agent et admin (module P5), préparée par AgentPaiementsServlet.
  Attributs : filtre, contrat (null pour la liste globale), paiements, totaux (paye, du, total),
  peutGenerer, modes, aujourdhui (AAAA-MM-JJ), nomsTypes (identifiant de type vers nom), erreurs,
  ligneEnErreur (après un refus), flash, et ceux du layout commun (pageTitle, activePage...).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <c:choose>
        <c:when test="${empty contrat}">
            <div class="contract-heading">
                <div>
                    <p class="eyebrow">GESTION DES PAIEMENTS</p>
                    <h1>Paiements</h1>
                    <p>Enregistrez les règlements, annulez une échéance ou ouvrez l'échéancier d'un contrat.</p>
                </div>
                <nav class="contract-heading-actions" aria-label="Filtres des paiements">
                    <a href="${ctx}/paiements?filtre=tout" class="${filtre == 'tout' ? 'primary-button' : 'secondary-button'}">Tous</a>
                    <a href="${ctx}/paiements?filtre=effectues" class="${filtre == 'effectues' ? 'primary-button' : 'secondary-button'}">Effectués</a>
                    <a href="${ctx}/paiements?filtre=attente" class="${filtre == 'attente' ? 'primary-button' : 'secondary-button'}">En attente</a>
                    <a href="${ctx}/paiements?filtre=echeances" class="${filtre == 'echeances' ? 'primary-button' : 'secondary-button'}">Échéances à 30 jours</a>
                </nav>
            </div>
            <form class="contract-filters" method="get" action="${ctx}/paiements">
                <label>
                    <span>Échéancier du contrat (identifiant)</span>
                    <input type="number" min="1" name="contratId" value="<c:out value='${param.contratId}'/>">
                </label>
                <button class="secondary-button" type="submit">Afficher</button>
            </form>
        </c:when>
        <c:otherwise>
            <div class="contract-heading">
                <div>
                    <p class="eyebrow">ÉCHÉANCIER</p>
                    <h1>Échéancier du contrat <c:out value="${contrat.numero}"/></h1>
                    <p><a class="retour" href="${ctx}/paiements">Retour à la liste des paiements</a></p>
                </div>
                <c:if test="${peutGenerer}">
                    <form class="contract-heading-actions" method="post" action="${ctx}/paiements/generer">
                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                        <input type="hidden" name="contratId" value="<c:out value='${contrat.id}'/>">
                        <button class="primary-button button-reset" type="submit">Générer les échéances</button>
                    </form>
                </c:if>
            </div>
            <section class="contract-panel">
                <dl class="detail-list">
                    <div><dt>Client</dt><dd><c:out value="${contrat.client.prenom} ${contrat.client.nom}"/></dd></div>
                    <div><dt>Type</dt><dd><c:out value="${nomsTypes[contrat.typeAssuranceId]}"/></dd></div>
                    <div><dt>Prime annuelle</dt><dd><fmt:formatNumber value="${contrat.prime}" pattern="#,##0.00 €"/></dd></div>
                    <fmt:parseDate value="${contrat.dateDebut}" pattern="yyyy-MM-dd" var="debutContrat"/>
                    <div><dt>Début</dt><dd><fmt:formatDate value="${debutContrat}" pattern="dd/MM/yyyy"/></dd></div>
                    <div><dt>Statut du contrat</dt><dd><span class="status-badge status-<c:out value='${contrat.statut}'/>"><c:out value="${contrat.statut.libelle}"/></span></dd></div>
                </dl>
                <c:if test="${peutGenerer}">
                    <p class="muted-text">Ce contrat n'a aucune échéance, hors échéances annulées : une mensualité par mois couvert sera créée à partir de sa date de début.</p>
                </c:if>
            </section>
        </c:otherwise>
    </c:choose>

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
                    <th>Client</th>
                    <th>Montant</th>
                    <th>Statut</th>
                    <th>Règlement</th>
                    <th>Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="p" items="${paiements}">
                    <c:set var="enErreur" value="${ligneEnErreur == p.id}"/>
                    <tr>
                        <td>
                            <fmt:parseDate value="${p.dateEcheance}" pattern="yyyy-MM-dd" var="dateEcheance"/>
                            <fmt:formatDate value="${dateEcheance}" pattern="dd/MM/yyyy"/>
                        </td>
                        <td><a class="table-link" href="${ctx}/paiements?contratId=<c:out value='${p.contrat.id}'/>"><c:out value="${p.contrat.numero}"/></a></td>
                        <td><c:out value="${p.contrat.client.prenom} ${p.contrat.client.nom}"/></td>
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
                                <div class="contract-actions">
                                    <form method="post" action="${ctx}/paiements/enregistrer">
                                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                                        <input type="hidden" name="id" value="<c:out value='${p.id}'/>">
                                        <input type="hidden" name="filtre" value="<c:out value='${filtre}'/>">
                                        <c:if test="${not empty contrat}">
                                            <input type="hidden" name="contratId" value="<c:out value='${contrat.id}'/>">
                                        </c:if>
                                        <select name="mode" aria-label="Mode de paiement">
                                            <c:forEach var="m" items="${modes}">
                                                <option value="<c:out value='${m}'/>"
                                                    ${enErreur and m.name() == param.mode ? 'selected' : ''}><c:out value="${m.libelle}"/></option>
                                            </c:forEach>
                                        </select>
                                        <input type="date" name="date" max="<c:out value='${aujourdhui}'/>" aria-label="Date de paiement"
                                               value="<c:out value='${enErreur ? param.date : aujourdhui}'/>">
                                        <button class="secondary-button" type="submit">Enregistrer</button>
                                    </form>
                                    <form method="post" action="${ctx}/paiements/annuler"
                                          onsubmit="return confirm('Annuler cette échéance ?');">
                                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                                        <input type="hidden" name="id" value="<c:out value='${p.id}'/>">
                                        <input type="hidden" name="filtre" value="<c:out value='${filtre}'/>">
                                        <c:if test="${not empty contrat}">
                                            <input type="hidden" name="contratId" value="<c:out value='${contrat.id}'/>">
                                        </c:if>
                                        <button class="danger-button" type="submit">Annuler</button>
                                    </form>
                                </div>
                            </c:if>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty paiements}">
                    <tr><td class="empty-table" colspan="7">Aucun paiement à afficher.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
