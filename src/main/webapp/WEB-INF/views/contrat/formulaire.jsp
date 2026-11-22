<%--
  Formulaire de création et de modification d'un contrat (module P3), préparé par ContratServlet.
  Attributs : mode (creation ou modification), contrat (modification), form, erreurs, clients et types (création).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page contract-form-page">
    <a class="retour" href="${ctx}/contrats">Retour à la liste des contrats</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">GESTION DES CONTRATS</p>
            <h1>${mode == 'creation' ? 'Nouveau contrat' : 'Modifier le contrat'}</h1>
            <c:if test="${mode == 'modification'}">
                <p>Contrat <c:out value="${contrat.numero}"/></p>
            </c:if>
        </div>
    </div>

    <c:if test="${not empty erreurs.global}">
        <p class="alert alert-error"><c:out value="${erreurs.global}"/></p>
    </c:if>

    <c:choose>
        <c:when test="${mode == 'creation'}">
            <c:set var="actionForm" value="${ctx}/contrats/nouveau"/>
            <c:set var="annulerVers" value="${ctx}/contrats"/>
        </c:when>
        <c:otherwise>
            <c:set var="actionForm" value="${ctx}/contrats/${contrat.id}/modifier"/>
            <c:set var="annulerVers" value="${ctx}/contrats/${contrat.id}"/>
        </c:otherwise>
    </c:choose>

    <form class="contract-form contract-panel" method="post" action="${actionForm}">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <c:if test="${mode == 'modification'}">
            <input type="hidden" name="version" value="${contrat.version}">
        </c:if>
        <div class="form-grid">
            <c:choose>
                <c:when test="${mode == 'creation'}">
                    <label>
                        <span>Client *</span>
                        <select name="clientId" required>
                            <option value="">Choisir</option>
                            <c:forEach var="c" items="${clients}">
                                <option value="${c.id}" ${form.clientId eq c.id.toString() ? 'selected' : ''}><c:out value="${c.prenom} ${c.nom} (${c.email})"/></option>
                            </c:forEach>
                        </select>
                        <c:if test="${not empty erreurs.clientId}"><small class="field-error"><c:out value="${erreurs.clientId}"/></small></c:if>
                    </label>
                    <label>
                        <span>Type d'assurance *</span>
                        <select name="typeId" required>
                            <option value="">Choisir</option>
                            <c:forEach var="t" items="${types}">
                                <option value="${t.id}" ${form.typeId eq t.id.toString() ? 'selected' : ''}><c:out value="${t.nom}"/></option>
                            </c:forEach>
                        </select>
                        <c:if test="${not empty erreurs.typeId}"><small class="field-error"><c:out value="${erreurs.typeId}"/></small></c:if>
                    </label>
                </c:when>
                <c:otherwise>
                    <label>
                        <span>Client</span>
                        <input type="text" readonly value="<c:out value='${contrat.client.prenom} ${contrat.client.nom}'/>">
                    </label>
                    <label>
                        <span>Type d'assurance</span>
                        <input type="text" readonly value="<c:out value='${contrat.typeAssurance.nom}'/>">
                    </label>
                </c:otherwise>
            </c:choose>
            <label>
                <span>Date de début *</span>
                <input type="date" name="dateDebut" required value="<c:out value='${form.dateDebut}'/>">
                <c:if test="${not empty erreurs.dateDebut}"><small class="field-error"><c:out value="${erreurs.dateDebut}"/></small></c:if>
            </label>
            <label>
                <span>Date de fin *</span>
                <input type="date" name="dateFin" required value="<c:out value='${form.dateFin}'/>">
                <c:if test="${not empty erreurs.dateFin}"><small class="field-error"><c:out value="${erreurs.dateFin}"/></small></c:if>
            </label>
            <label>
                <span>Prime annuelle (€) *</span>
                <input type="text" name="prime" inputmode="decimal" required value="<c:out value='${form.prime}'/>" placeholder="750,00">
                <c:if test="${not empty erreurs.prime}"><small class="field-error"><c:out value="${erreurs.prime}"/></small></c:if>
            </label>
        </div>

        <c:if test="${mode == 'creation'}">
            <div class="form-field-wide">
                <h2>Garanties</h2>
                <p class="muted-text">Cochez seulement des garanties du type choisi.</p>
                <c:if test="${not empty erreurs.garantieIds}"><p class="form-error"><c:out value="${erreurs.garantieIds}"/></p></c:if>
                <c:forEach var="t" items="${types}">
                    <fieldset>
                        <legend><c:out value="${t.nom}"/></legend>
                        <c:forEach var="g" items="${t.garantiesTriees}">
                            <label>
                                <input type="checkbox" name="garantieIds" value="${g.id}" ${form.estCochee(g.id) ? 'checked' : ''}>
                                <span><c:out value="${g.nom}"/></span>
                            </label>
                        </c:forEach>
                        <c:if test="${empty t.garanties}"><p class="muted-text">Aucune garantie pour ce type.</p></c:if>
                    </fieldset>
                </c:forEach>
            </div>
        </c:if>

        <div class="form-actions">
            <a class="secondary-button" href="${annulerVers}">Annuler</a>
            <button class="primary-button button-reset" type="submit">${mode == 'creation' ? 'Créer le contrat' : 'Enregistrer'}</button>
        </div>
    </form>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
