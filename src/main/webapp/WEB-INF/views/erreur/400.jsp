<%-- Page d'erreur 400 (requête mal formée, par exemple une adresse refusée par FiltreAcces), déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<c:set var="pageTitle" value="Requête invalide" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<ga:erreur code="400" titre="Requête invalide" message="L'adresse ou les informations envoyées ne sont pas valides. Vérifiez l'adresse et réessayez."/>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
