<%--
  Badge coloré du statut d'un paiement (module P5), réutilisable par d'autres vues (ex. détail de contrat de P3).
  Inclusion statique, après avoir posé la variable statutBadge :
    <c:set var="statutBadge" value="${p.statut}"/>
    <%@ include file="/WEB-INF/views/paiement/fragment-badge-statut.jsp" %>
  Les couleurs reprennent les classes de statut de app.css (layout commun) : payé en vert (status-ACTIF),
  en attente en jaune (status-EN_ATTENTE), en retard en orange (status-SUSPENDU), annulé en gris (status-RESILIE).
--%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:choose><c:when test="${statutBadge == 'PAYE'}"><span class="status-badge status-ACTIF">Payé</span></c:when><c:when test="${statutBadge == 'EN_ATTENTE'}"><span class="status-badge status-EN_ATTENTE">En attente</span></c:when><c:when test="${statutBadge == 'EN_RETARD'}"><span class="status-badge status-SUSPENDU">En retard</span></c:when><c:when test="${statutBadge == 'ANNULE'}"><span class="status-badge status-RESILIE">Annulé</span></c:when><c:otherwise><span class="status-badge"><c:out value="${statutBadge}"/></span></c:otherwise></c:choose>
