
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<html>
<head>
    <title>j2e_assurance - Connexion</title>
</head>
<body>
    <form action = <%=request.getContextPath()+"/connexion"%> method="post">
        E-mail: <input type="text" name="email"/>
        Mot de passe: <input type="password" name="motDePasse"/>
        <input type="submit" value="Connexion"/>
    </form>

    <%
        String erreurI = (String) request.getAttribute("erreurI");
        String erreurV = (String) request.getAttribute("erreurV");
        String erreurR = (String) request.getAttribute("erreurR");
        if (erreurI != null){
            out.println("<p>" + erreurI + "</p>");
        } else if (erreurV != null){
            out.println("<p>" + erreurV + "</p>");
        }else if (erreurR != null){
            out.println("<p>" + erreurR + "</p>");
        }
    %>
</body>
</html>
