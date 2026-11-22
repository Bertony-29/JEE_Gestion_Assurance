<%--
  Fiche d'un contrat côté agent et admin (module P3), préparée par ContratServlet.
  Attributs : contrat, garantiesDisponibles, renouvellement, peutEcrire, peutExpirer, peutRenouveler.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">GESTION DES CONTRATS</p>
            <h1>Contrat <c:out value="${contrat.numero}"/></h1>
            <p><a class="retour" href="${ctx}/contrats">Retour à la liste des contrats</a></p>
        </div>
    </div>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Numéro</dt><dd><c:out value="${contrat.numero}"/></dd></div>
            <div><dt>Statut</dt><dd><span class="status-badge status-<c:out value='${contrat.statut}'/>"><c:out value="${contrat.statut.libelle}"/></span></dd></div>
            <div>
                <dt>Client</dt>
                <dd><a class="table-link" href="${ctx}/contrats?clientId=${contrat.client.id}"><c:out value="${contrat.client.prenom} ${contrat.client.nom}"/></a></dd>
            </div>
            <div><dt>Type d'assurance</dt><dd><c:out value="${contrat.typeAssurance.nom}"/></dd></div>
            <div><dt>Début</dt><dd><ga:date valeur="${contrat.dateDebut}"/></dd></div>
            <div><dt>Fin</dt><dd><ga:date valeur="${contrat.dateFin}"/></dd></div>
            <div><dt>Prime</dt><dd><fmt:formatNumber value="${contrat.prime}" pattern="#,##0.00 €"/></dd></div>
        </dl>
        <c:if test="${not empty contrat.contratPrecedent}">
            <p>Renouvelle le contrat
                <a class="table-link" href="${ctx}/contrats/${contrat.contratPrecedent.id}"><c:out value="${contrat.contratPrecedent.numero}"/></a>.</p>
        </c:if>
        <c:if test="${not empty renouvellement}">
            <p>Renouvelé par le contrat
                <a class="table-link" href="${ctx}/contrats/${renouvellement.id}"><c:out value="${renouvellement.numero}"/></a>.</p>
        </c:if>
        <p>
            <a class="secondary-button" href="${ctx}/paiements?contratId=${contrat.id}">Échéancier</a>
            <a class="secondary-button" href="${ctx}/sinistres?contratId=${contrat.id}">Sinistres</a>
        </p>
    </section>

    <c:if test="${peutEcrire}">
        <section class="contract-panel">
            <h2>Actions</h2>
            <div class="contract-actions">
                <c:if test="${contrat.statut == 'EN_ATTENTE'}">
                    <form method="post" action="${ctx}/contrats/${contrat.id}/activer">
                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                        <input type="hidden" name="version" value="${contrat.version}">
                        <button class="primary-button button-reset" type="submit">Activer</button>
                    </form>
                </c:if>
                <c:if test="${contrat.statut == 'ACTIF'}">
                    <form method="post" action="${ctx}/contrats/${contrat.id}/suspendre">
                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                        <input type="hidden" name="version" value="${contrat.version}">
                        <button class="secondary-button button-reset" type="submit">Suspendre</button>
                    </form>
                </c:if>
                <c:if test="${contrat.statut == 'SUSPENDU'}">
                    <form method="post" action="${ctx}/contrats/${contrat.id}/reprendre">
                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                        <input type="hidden" name="version" value="${contrat.version}">
                        <button class="primary-button button-reset" type="submit">Reprendre</button>
                    </form>
                </c:if>
                <c:if test="${contrat.statut == 'EN_ATTENTE' or contrat.statut == 'ACTIF' or contrat.statut == 'SUSPENDU'}">
                    <form method="post" action="${ctx}/contrats/${contrat.id}/resilier">
                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                        <input type="hidden" name="version" value="${contrat.version}">
                        <button class="danger-button" type="submit">Résilier</button>
                    </form>
                </c:if>
                <c:if test="${peutExpirer}">
                    <form method="post" action="${ctx}/contrats/${contrat.id}/expirer">
                        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                        <input type="hidden" name="version" value="${contrat.version}">
                        <button class="secondary-button button-reset" type="submit">Marquer comme expiré</button>
                    </form>
                </c:if>
                <c:if test="${contrat.modifiable}">
                    <a class="secondary-button" href="${ctx}/contrats/${contrat.id}/modifier">Modifier</a>
                </c:if>
                <c:if test="${peutRenouveler}">
                    <a class="secondary-button" href="${ctx}/contrats/${contrat.id}/renouveler">Renouveler</a>
                </c:if>
            </div>
        </section>
    </c:if>

    <section class="contract-panel">
        <h2>Garanties du contrat</h2>
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Garantie</th>
                    <th>Description</th>
                    <c:if test="${peutEcrire and contrat.enCours}"><th>Action</th></c:if>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="g" items="${contrat.garantiesTriees}">
                    <tr>
                        <td><c:out value="${g.nom}"/></td>
                        <td><c:out value="${g.description}"/></td>
                        <c:if test="${peutEcrire and contrat.enCours}">
                            <td>
                                <form method="post" action="${ctx}/contrats/${contrat.id}/garanties/retirer">
                                    <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                                    <input type="hidden" name="garantieId" value="${g.id}">
                                    <input type="hidden" name="version" value="${contrat.version}">
                                    <button class="danger-button" type="submit">Retirer</button>
                                </form>
                            </td>
                        </c:if>
                    </tr>
                </c:forEach>
                <c:if test="${empty contrat.garantiesTriees}">
                    <tr><td colspan="3" class="empty-table">Aucune garantie.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
        <c:if test="${peutEcrire and contrat.enCours and not empty garantiesDisponibles}">
            <form class="contract-filters" method="post" action="${ctx}/contrats/${contrat.id}/garanties/ajouter">
                <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                <input type="hidden" name="version" value="${contrat.version}">
                <label>
                    <span>Ajouter une garantie</span>
                    <select name="garantieId" required>
                        <c:forEach var="g" items="${garantiesDisponibles}">
                            <option value="${g.id}"><c:out value="${g.nom}"/></option>
                        </c:forEach>
                    </select>
                </label>
                <button class="primary-button button-reset" type="submit">Ajouter</button>
            </form>
        </c:if>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
