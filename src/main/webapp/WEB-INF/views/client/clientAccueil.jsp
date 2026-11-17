
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<html>
<head>
    <title>Title</title>
</head>
<body>
    <% String nom = (String) request.getAttribute("nom");
        out.println("<p> Bienvenue, Client "+ nom +" </p>");
    %>
</body>
</html>
