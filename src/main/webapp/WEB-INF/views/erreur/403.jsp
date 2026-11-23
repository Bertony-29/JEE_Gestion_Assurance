<%-- Page d'erreur 403, déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<c:set var="pageTitle" value="Accès refusé" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<ga:erreur code="403" titre="Accès refusé" message="Vous n'avez pas les droits nécessaires pour consulter cette page."/>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
