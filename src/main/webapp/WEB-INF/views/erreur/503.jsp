<%-- Page d'erreur 503, déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<c:set var="pageTitle" value="Service indisponible" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<ga:erreur code="503" titre="Service indisponible" message="La base de données est momentanément indisponible. Réessayez dans quelques instants."/>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
