package com.connectly.servlet;

import com.connectly.dao.MessageDAO;
import com.connectly.model.ChatMessage;
import com.connectly.util.FileSecurityUtil;
import com.connectly.util.MeetingCodeUtil;
import com.connectly.util.ValidationUtil;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;

/**
 * Secure multipart chat attachment upload & download servlet.
 * Protects against XSS (.html/.svg/.jsp), executable uploads, oversized payloads,
 * and directory traversal attacks via strict allowlist + UUID filenames + canonical path checks.
 */
@WebServlet(urlPatterns = {"/api/upload-attachment", "/api/attachment/*"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,      // 1 MB in memory threshold
        maxFileSize = 10 * 1024 * 1024,       // 10 MB per file
        maxRequestSize = 12 * 1024 * 1024     // 12 MB total request
)
public class FileServlet extends HttpServlet {
    private static final Gson GSON = new Gson();
    private final MessageDAO messageDAO = new MessageDAO();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json; charset=UTF-8");
        JsonObject out = new JsonObject();

        String roomCode = MeetingCodeUtil.normalize(req.getParameter("roomCode"));
        if (!MeetingCodeUtil.isValid(roomCode)) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid meeting room code.");
            return;
        }

        Part filePart;
        try {
            filePart = req.getPart("file");
        } catch (IllegalStateException e) {
            sendError(resp, HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE, "File exceeds the 10 MB upload limit.");
            return;
        }

        if (filePart == null || filePart.getSize() <= 0) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Please select a non-empty file to upload.");
            return;
        }

        String submitted = filePart.getSubmittedFileName();
        String originalName = FileSecurityUtil.sanitizeOriginalName(submitted);
        if (!FileSecurityUtil.isAllowedFile(originalName, filePart.getSize())) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                    "Unsupported file type or size (>10 MB). Allowed: png, jpg, gif, webp, pdf, txt, csv, doc/x, xls/x, ppt/x, zip.");
            return;
        }

        String ext = FileSecurityUtil.extractExtension(originalName);
        String safeMime = FileSecurityUtil.safeMimeForExtension(ext);
        String storedName = FileSecurityUtil.generateStoredFilename(originalName);

        Path uploadDir = FileSecurityUtil.getUploadDirectory();
        Files.createDirectories(uploadDir);
        Path target = FileSecurityUtil.resolveSafePath(uploadDir, storedName);
        if (target == null) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid target path.");
            return;
        }

        try (InputStream in = filePart.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }

        HttpSession session = req.getSession(false);
        Integer userId = session != null && session.getAttribute("userId") instanceof Integer uid ? uid : null;
        String senderName = ValidationUtil.trim(req.getParameter("senderName"));
        if (senderName.isEmpty() && session != null && session.getAttribute("userName") instanceof String uname) {
            senderName = uname;
        }
        if (senderName.isEmpty()) senderName = "Guest";

        String recipientName = ValidationUtil.trim(req.getParameter("recipientName"));
        if ("everyone".equalsIgnoreCase(recipientName)) recipientName = "";

        String caption = ValidationUtil.trim(req.getParameter("caption"));
        if (caption.isEmpty()) caption = "Shared a file: " + originalName;

        ChatMessage cm = new ChatMessage();
        cm.setMeetingCode(roomCode);
        cm.setSenderUserId(userId);
        cm.setSenderName(senderName);
        cm.setRecipientName(recipientName.isEmpty() ? null : recipientName);
        cm.setMessageType("FILE");
        cm.setContent(caption);
        cm.setAttachmentName(originalName);
        cm.setAttachmentStoredName(storedName);
        cm.setAttachmentMime(safeMime);
        cm.setAttachmentSize(filePart.getSize());

        try {
            messageDAO.save(cm);
        } catch (SQLException e) {
            Files.deleteIfExists(target);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error while saving attachment.");
            return;
        }

        out.addProperty("ok", true);
        out.addProperty("id", cm.getId());
        out.addProperty("attachmentName", originalName);
        out.addProperty("attachmentStoredName", storedName);
        out.addProperty("attachmentMime", safeMime);
        out.addProperty("attachmentSize", FileSecurityUtil.formatSize(filePart.getSize()));
        out.addProperty("isImage", FileSecurityUtil.isSafeImageExtension(ext));
        resp.getWriter().write(GSON.toJson(out));
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        String storedName = pathInfo != null ? pathInfo.replaceFirst("^/", "") : "";
        Path uploadDir = FileSecurityUtil.getUploadDirectory();
        Path file = FileSecurityUtil.resolveSafePath(uploadDir, storedName);
        if (file == null || !Files.isRegularFile(file)) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Attachment not found.");
            return;
        }

        String ext = FileSecurityUtil.extractExtension(storedName);
        String mime = FileSecurityUtil.safeMimeForExtension(ext);
        String downloadName = storedName;
        try {
            ChatMessage meta = messageDAO.findByStoredAttachment(storedName);
            if (meta != null && meta.getAttachmentName() != null) {
                downloadName = FileSecurityUtil.sanitizeOriginalName(meta.getAttachmentName());
            }
        } catch (SQLException ignored) {}

        resp.setContentType(mime);
        resp.setHeader("X-Content-Type-Options", "nosniff");
        boolean inline = FileSecurityUtil.isSafeImageExtension(ext);
        String disposition = inline ? "inline" : "attachment";
        resp.setHeader("Content-Disposition", disposition + "; filename=\"" + downloadName + "\"");
        resp.setContentLengthLong(Files.size(file));

        try (InputStream in = Files.newInputStream(file); OutputStream out = resp.getOutputStream()) {
            in.transferTo(out);
        }
    }

    private void sendError(HttpServletResponse resp, int status, String message) throws IOException {
        resp.setStatus(status);
        JsonObject err = new JsonObject();
        err.addProperty("ok", false);
        err.addProperty("error", message);
        resp.getWriter().write(GSON.toJson(err));
    }
}
