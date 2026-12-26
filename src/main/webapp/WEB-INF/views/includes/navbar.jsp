<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<nav class="top-nav">
    <a class="brand" href="${pageContext.request.contextPath}/">
        <div class="brand-icon"><i class="fa-solid fa-video"></i></div>
        <span>Connect<em>ly</em></span>
    </a>

    <div class="nav-links">
        <c:choose>
            <c:when test="${isLoggedIn}">
                <a class="nav-link ${param.active eq 'home' ? 'active' : ''}" href="${pageContext.request.contextPath}/home">
                    <i class="fa-solid fa-house"></i><span>Dashboard</span>
                </a>
                <a class="nav-link ${param.active eq 'chat' ? 'active' : ''}" href="${pageContext.request.contextPath}/chat">
                    <i class="fa-solid fa-comments"></i><span>Team Chat</span>
                </a>
                <a class="nav-link ${param.active eq 'history' ? 'active' : ''}" href="${pageContext.request.contextPath}/history">
                    <i class="fa-solid fa-clock-rotate-left"></i><span>History</span>
                </a>
                <a class="nav-link ${param.active eq 'profile' ? 'active' : ''}" href="${pageContext.request.contextPath}/profile">
                    <span class="nav-avatar" style="background: ${currentUserColor};"><c:out value="${currentUserInitials}"/></span>
                    <span><c:out value="${currentUserName}"/></span>
                </a>
                <form action="${pageContext.request.contextPath}/logout" method="post" style="display:inline; margin:0;">
                    <button type="submit" class="btn btn-ghost btn-sm" title="Sign Out">
                        <i class="fa-solid fa-right-from-bracket"></i><span>Logout</span>
                    </button>
                </form>
            </c:when>
            <c:otherwise>
                <a class="nav-link ${param.active eq 'chat' ? 'active' : ''}" href="${pageContext.request.contextPath}/chat">
                    <i class="fa-solid fa-comments"></i><span>Public Chat</span>
                </a>
                <a class="nav-link" href="${pageContext.request.contextPath}/lobby/welcome-room">
                    <i class="fa-solid fa-user-clock"></i><span>Join as Guest</span>
                </a>
                <a class="btn btn-ghost btn-sm" href="${pageContext.request.contextPath}/auth?mode=register">Register</a>
                <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/auth">Sign In</a>
            </c:otherwise>
        </c:choose>
    </div>
</nav>
