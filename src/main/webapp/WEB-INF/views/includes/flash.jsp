<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="flash-container" id="flashContainer">
    <c:if test="${not empty flashSuccess}">
        <div class="flash-toast success">
            <i class="fa-solid fa-circle-check" style="color: var(--green);"></i>
            <span><c:out value="${flashSuccess}"/></span>
            <button class="flash-close" onclick="this.parentElement.remove()">&times;</button>
        </div>
    </c:if>
    <c:if test="${not empty flashError}">
        <div class="flash-toast error">
            <i class="fa-solid fa-circle-exclamation" style="color: var(--red);"></i>
            <span><c:out value="${flashError}"/></span>
            <button class="flash-close" onclick="this.parentElement.remove()">&times;</button>
        </div>
    </c:if>
    <c:if test="${not empty flashInfo}">
        <div class="flash-toast info">
            <i class="fa-solid fa-circle-info" style="color: var(--blue);"></i>
            <span><c:out value="${flashInfo}"/></span>
            <button class="flash-close" onclick="this.parentElement.remove()">&times;</button>
        </div>
    </c:if>
</div>
