<%--
  Pastille du statut d'un paiement (module P5), réutilisable par d'autres vues (ex. détail de contrat de P3).
  Inclusion statique, après avoir posé la variable statutBadge :
    <c:set var="statutBadge" value="${p.statut}"/>
    <%@ include file="/WEB-INF/views/paiement/fragment-badge-statut.jsp" %>
  Les couleurs et la forme du point viennent de app.css (classes pastille-PAYE, pastille-EN_ATTENTE,
  pastille-EN_RETARD, pastille-ANNULE) : payé en vert, en attente en ambre, en retard en rouge, annulé en gris.
  L'encodage se déclare dans chaque fichier, inclus compris : sans pageEncoding (ou le jsp-config de web.xml),
  Tomcat lirait ce fichier en ISO-8859-1 et afficherait « PayÃ© ».
--%>
<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:choose><c:when test="${statutBadge == 'PAYE'}"><span class="pastille pastille-PAYE">Payé</span></c:when><c:when test="${statutBadge == 'EN_ATTENTE'}"><span class="pastille pastille-EN_ATTENTE">En attente</span></c:when><c:when test="${statutBadge == 'EN_RETARD'}"><span class="pastille pastille-EN_RETARD">En retard</span></c:when><c:when test="${statutBadge == 'ANNULE'}"><span class="pastille pastille-ANNULE">Annulé</span></c:when><c:otherwise><span class="pastille"><c:out value="${statutBadge}"/></span></c:otherwise></c:choose>
