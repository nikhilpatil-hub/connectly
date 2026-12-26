<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <title>Meeting History — Connectly</title>
</head>
<body>
<jsp:include page="/WEB-INF/views/includes/navbar.jsp">
    <jsp:param name="active" value="history"/>
</jsp:include>
<jsp:include page="/WEB-INF/views/includes/flash.jsp"/>

<main class="page-container">
    <div class="page-header">
        <div>
            <h1>Meeting History &amp; Transcripts</h1>
            <p>Review past calls, check durations, download saved chats, or jump back in.</p>
        </div>
        <form action="${pageContext.request.contextPath}/history" method="get" style="display:flex; gap:8px;">
            <input class="form-control" type="text" name="q" value="<c:out value='${searchQuery}'/>"
                   placeholder="Search by code or title..." style="width:260px;">
            <button type="submit" class="btn btn-secondary"><i class="fa-solid fa-magnifying-glass"></i></button>
        </form>
    </div>

    <div class="card">
        <c:choose>
            <c:when test="${not empty historyList}">
                <div class="table-wrap">
                    <table class="data-table">
                        <thead>
                            <tr>
                                <th>Meeting</th>
                                <th>Code</th>
                                <th>Role</th>
                                <th>Joined At</th>
                                <th>Duration</th>
                                <th>Chat Messages</th>
                                <th style="text-align:right;">Actions</th>
                            </tr>
                        </thead>
                        <tbody>
                            <c:forEach var="h" items="${historyList}">
                                <tr>
                                    <td><strong><c:out value="${h.meetingTitle}"/></strong></td>
                                    <td><span class="code-pill"><c:out value="${h.meetingCode}"/></span></td>
                                    <td><span class="badge ${h.role eq 'HOST' ? 'badge-host' : 'badge-participant'}">${h.role}</span></td>
                                    <td><fmt:formatDate value="${h.joinedAt}" pattern="dd MMM yyyy, hh:mm a"/></td>
                                    <td>${h.formattedDuration}</td>
                                    <td>
                                        <a href="${pageContext.request.contextPath}/transcript/${h.meetingCode}" style="color:#93c5fd; font-weight:600;">
                                            <i class="fa-regular fa-message"></i> ${h.messageCount} messages
                                        </a>
                                    </td>
                                    <td style="text-align:right; white-space:nowrap;">
                                        <a href="${pageContext.request.contextPath}/lobby/${h.meetingCode}" class="btn btn-primary btn-sm">Rejoin</a>
                                        <a href="${pageContext.request.contextPath}/attendance/${h.meetingCode}.csv" class="btn btn-secondary btn-sm" title="Download Attendance CSV">
                                            <i class="fa-solid fa-file-csv"></i>
                                        </a>
                                        <a href="${pageContext.request.contextPath}/transcript/${h.meetingCode}?download=1" class="btn btn-ghost btn-sm" title="Download Chat Transcript">
                                            <i class="fa-solid fa-download"></i>
                                        </a>
                                        <form action="${pageContext.request.contextPath}/history/delete" method="post" style="display:inline;"
                                              onsubmit="return confirm('Remove this history record?');">
                                            <input type="hidden" name="historyId" value="${h.id}">
                                            <button type="submit" class="btn btn-danger btn-sm" title="Delete"><i class="fa-solid fa-trash"></i></button>
                                        </form>
                                    </td>
                                </tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:when>
            <c:otherwise>
                <div class="empty-state">
                    <i class="fa-solid fa-clock-rotate-left"></i>
                    <p>No meeting history found.</p>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</main>
<script src="${pageContext.request.contextPath}/js/app.js"></script>
</body>
</html>
