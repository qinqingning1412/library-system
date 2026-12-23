<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%
    // 首页直接进系统（未登录时 BookServlet 会把用户带到登录页）
    response.sendRedirect(request.getContextPath() + "/books");
%>
