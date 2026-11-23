<%-- Page d'erreur 404, déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<c:set var="pageTitle" value="Page introuvable" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<ga:erreur code="404" titre="Page introuvable" message="La page demandée n'existe pas ou n'est pas accessible."/>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
