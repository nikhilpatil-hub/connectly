<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <title>Profile — Connectly</title>
</head>
<body>
<jsp:include page="/WEB-INF/views/includes/navbar.jsp">
    <jsp:param name="active" value="profile"/>
</jsp:include>
<jsp:include page="/WEB-INF/views/includes/flash.jsp"/>

<main class="page-container" style="max-width:960px;">
    <div class="page-header">
        <div style="display:flex; align-items:center; gap:16px;">
            <div class="tile-avatar-circle" style="width:64px; height:64px; font-size:1.5rem; background:${profileUser.avatarColor};">
                <c:out value="${profileUser.initials}"/>
            </div>
            <div>
                <h1><c:out value="${profileUser.name}"/></h1>
                <p>@<c:out value="${profileUser.username}"/> &bull; <c:out value="${profileUser.email}"/></p>
            </div>
        </div>
    </div>

    <div class="stats-grid" style="grid-template-columns: repeat(3, 1fr);">
        <div class="stat-card">
            <div class="stat-icon" style="background:rgba(249,115,22,0.16); color:var(--accent);"><i class="fa-solid fa-crown"></i></div>
            <div><div class="stat-value">${statHosted}</div><div class="stat-label">Hosted</div></div>
        </div>
        <div class="stat-card">
            <div class="stat-icon" style="background:rgba(59,130,246,0.16); color:#60a5fa;"><i class="fa-solid fa-video"></i></div>
            <div><div class="stat-value">${statJoined}</div><div class="stat-label">Joined</div></div>
        </div>
        <div class="stat-card">
            <div class="stat-icon" style="background:rgba(16,185,129,0.16); color:#34d399;"><i class="fa-solid fa-message"></i></div>
            <div><div class="stat-value">${statMessages}</div><div class="stat-label">Messages</div></div>
        </div>
    </div>

    <div class="dashboard-grid" style="grid-template-columns: 1fr 1fr;">
        <div class="card">
            <h3 style="margin:0 0 18px;">Edit Profile</h3>
            <form action="${pageContext.request.contextPath}/profile" method="post">
                <input type="hidden" name="action" value="profile">
                <div class="form-group">
                    <label class="form-label">Full Name</label>
                    <input class="form-control" type="text" name="name" value="<c:out value='${profileUser.name}'/>" required>
                </div>
                <div class="form-group">
                    <label class="form-label">Email Address</label>
                    <input class="form-control" type="email" name="email" value="<c:out value='${profileUser.email}'/>" required>
                </div>
                <div class="form-group">
                    <label class="form-label">Avatar Color</label>
                    <input type="color" name="avatarColor" value="${profileUser.avatarColor}"
                           style="width:64px; height:38px; border:none; border-radius:8px; background:transparent; cursor:pointer;">
                </div>
                <div class="form-group">
                    <label class="form-label">Bio</label>
                    <textarea class="form-control" name="bio" maxlength="255"><c:out value="${profileUser.bio}"/></textarea>
                </div>
                <button type="submit" class="btn btn-primary">Save Changes</button>
            </form>
        </div>

        <div class="card">
            <h3 style="margin:0 0 18px;">Change Password</h3>
            <form action="${pageContext.request.contextPath}/profile" method="post">
                <input type="hidden" name="action" value="password">
                <div class="form-group">
                    <label class="form-label">Current Password</label>
                    <input class="form-control" type="password" name="currentPassword" required>
                </div>
                <div class="form-group">
                    <label class="form-label">New Password</label>
                    <input class="form-control" type="password" name="newPassword" minlength="6" required>
                </div>
                <div class="form-group">
                    <label class="form-label">Confirm New Password</label>
                    <input class="form-control" type="password" name="confirmPassword" minlength="6" required>
                </div>
                <button type="submit" class="btn btn-secondary">Update Password</button>
            </form>
        </div>
    </div>
</main>
<script src="${pageContext.request.contextPath}/js/app.js"></script>
</body>
</html>
