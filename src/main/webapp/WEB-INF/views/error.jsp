<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <title>Error ${errorCode} — Connectly</title>
</head>
<body>
<jsp:include page="/WEB-INF/views/includes/navbar.jsp"/>
<main class="page-container" style="text-align:center; padding-top:90px;">
    <div style="font-size:4.5rem; font-weight:800; color:var(--accent); line-height:1;">${errorCode}</div>
    <h1 style="margin:12px 0 8px;">Oops! Something went off-track.</h1>
    <p style="color:var(--text-muted); max-width:480px; margin:0 auto 28px;"><c:out value="${errorMessage}"/></p>
    <a href="${pageContext.request.contextPath}/" class="btn btn-primary">
        <i class="fa-solid fa-house"></i> Back to Home
    </a>
</main>
</body>
</html>
