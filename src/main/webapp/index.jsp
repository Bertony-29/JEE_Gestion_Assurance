<%-- Adresse racine : renvoie vers l'accueil du rôle connecté, sinon vers la connexion. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:choose>
    <c:when test="${sessionScope.role == 'ADMIN'}"><c:redirect url="/admin"/></c:when>
    <c:when test="${sessionScope.role == 'AGENT'}"><c:redirect url="/agent"/></c:when>
    <c:when test="${sessionScope.role == 'CLIENT'}"><c:redirect url="/espace-client"/></c:when>
    <c:otherwise><c:redirect url="/connexion"/></c:otherwise>
</c:choose>
