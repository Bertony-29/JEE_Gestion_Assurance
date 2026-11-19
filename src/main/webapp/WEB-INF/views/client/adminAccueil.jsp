<%--
  Created by IntelliJ IDEA.
  User: cytech
  Date: 17/11/2026
  Time: 00:06
  To change this template use File | Settings | File Templates.
--%>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<html>
<head>
    <title>Title</title>
</head>
<body>
    <% String nom = (String) request.getAttribute("nom");
        out.println("<p> Bienvenue, Admin "+ nom +"</p>");
    %>
</body>
</html>
