<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <title>Transcript: <c:out value="${meetingCode}"/> — Connectly</title>
</head>
<body>
<jsp:include page="/WEB-INF/views/includes/navbar.jsp">
    <jsp:param name="active" value="history"/>
</jsp:include>

<main class="page-container" style="max-width:860px;">
    <div class="page-header">
        <div>
            <h1><c:out value="${not empty meeting ? meeting.title : meetingCode}"/></h1>
            <p>Saved chat transcript for room <span class="code-pill"><c:out value="${meetingCode}"/></span></p>
        </div>
        <div style="display:flex; gap:8px;">
            <a href="${pageContext.request.contextPath}/transcript/${meetingCode}?download=1" class="btn btn-primary btn-sm">
                <i class="fa-solid fa-download"></i> Download .TXT
            </a>
            <a href="${pageContext.request.contextPath}/chat?room=${meetingCode}" class="btn btn-secondary btn-sm">
                <i class="fa-solid fa-comments"></i> Open Live Chat
            </a>
            <a href="${pageContext.request.contextPath}/lobby/${meetingCode}" class="btn btn-ghost btn-sm">Rejoin Call</a>
        </div>
    </div>

    <div class="card">
        <c:choose>
            <c:when test="${not empty messages}">
                <div style="display:flex; flex-direction:column; gap:14px;">
                    <c:forEach var="msg" items="${messages}">
                        <div style="padding:12px 14px; border-radius:11px; background:var(--surface); border:1px solid var(--border);">
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:4px;">
                                <strong style="color:#fdba74;"><c:out value="${msg.senderName}"/></strong>
                                <span style="font-size:0.78rem; color:var(--text-muted);">${msg.formattedDateTime}</span>
                            </div>
                            <div style="font-size:0.94rem; white-space:pre-wrap;"><c:out value="${msg.content}"/></div>
                            <c:if test="${msg.hasAttachment()}">
                                <div style="margin-top:8px;">
                                    <c:choose>
                                        <c:when test="${msg.imageAttachment}">
                                            <a href="${pageContext.request.contextPath}/api/attachment/${msg.attachmentStoredName}" target="_blank">
                                                <img src="${pageContext.request.contextPath}/api/attachment/${msg.attachmentStoredName}"
                                                     alt="<c:out value='${msg.attachmentName}'/>"
                                                     style="max-width:260px; max-height:180px; border-radius:8px; border:1px solid var(--border);">
                                            </a>
                                        </c:when>
                                        <c:otherwise>
                                            <a href="${pageContext.request.contextPath}/api/attachment/${msg.attachmentStoredName}"
                                               class="btn btn-secondary btn-sm" target="_blank">
                                                <i class="fa-solid fa-paperclip"></i>
                                                <c:out value="${msg.attachmentName}"/> (${msg.formattedAttachmentSize})
                                            </a>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                            </c:if>
                        </div>
                    </c:forEach>
                </div>
            </c:when>
            <c:otherwise>
                <div class="empty-state">
                    <i class="fa-regular fa-message"></i>
                    <p>No public chat messages were recorded for this meeting.</p>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</main>
<script src="${pageContext.request.contextPath}/js/app.js"></script>
</body>
</html>
