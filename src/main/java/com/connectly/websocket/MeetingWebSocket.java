package com.connectly.websocket;

import com.connectly.dao.MeetingDAO;
import com.connectly.dao.MessageDAO;
import com.connectly.model.ChatMessage;
import com.connectly.model.Meeting;
import com.connectly.util.MeetingCodeUtil;
import com.connectly.util.ValidationUtil;
import com.connectly.websocket.RoomRegistry.Peer;
import com.connectly.websocket.RoomRegistry.RoomState;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import jakarta.servlet.http.HttpSession;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import jakarta.websocket.server.ServerEndpointConfig;
import java.io.IOException;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Jakarta WebSocket 2.1 endpoint for WebRTC signaling, live chat, attachment broadcasts,
 * waiting-room admit/reject workflows, collaborative whiteboard sync, reactions, and host controls.
 * Runs natively on Apache Tomcat 10.1 — zero Spring Boot required.
 */
@ServerEndpoint(value = "/ws/meet/{roomCode}", configurator = MeetingWebSocket.HttpSessionConfigurator.class)
public class MeetingWebSocket {

    private static final Gson GSON = new Gson();
    private static final String HTTP_SESSION_KEY = "httpSession";
    private final MeetingDAO meetingDAO = new MeetingDAO();
    private final MessageDAO messageDAO = new MessageDAO();

    public static class HttpSessionConfigurator extends ServerEndpointConfig.Configurator {
        @Override
        public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request, HandshakeResponse response) {
            Object httpSession = request.getHttpSession();
            if (httpSession instanceof HttpSession) {
                sec.getUserProperties().put(HTTP_SESSION_KEY, httpSession);
            }
        }
    }

    @OnOpen
    public void onOpen(Session session, @PathParam("roomCode") String rawRoomCode, EndpointConfig config) {
        String roomCode = MeetingCodeUtil.normalize(rawRoomCode);
        if (!MeetingCodeUtil.isValid(roomCode)) {
            closeWithError(session, "Invalid meeting room code.");
            return;
        }
        session.setMaxTextMessageBufferSize(512 * 1024);
        session.getUserProperties().put("roomCode", roomCode);
        Object hs = config.getUserProperties().get(HTTP_SESSION_KEY);
        if (hs != null) {
            session.getUserProperties().put(HTTP_SESSION_KEY, hs);
        }
    }

    @OnMessage
    public void onMessage(Session session, String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) return;
        JsonObject msg;
        try {
            JsonElement parsed = JsonParser.parseString(rawMessage);
            if (!parsed.isJsonObject()) return;
            msg = parsed.getAsJsonObject();
        } catch (Exception e) {
            return;
        }

        String type = getStr(msg, "type", "");
        switch (type) {
            case "join":
                handleJoin(session, msg);
                break;
            case "signal":
                handleSignal(session, msg);
                break;
            case "chat":
                handleChat(session, msg);
                break;
            case "file-message":
                handleFileMessageBroadcast(session, msg);
                break;
            case "typing":
                handleTyping(session, msg);
                break;
            case "media-state":
                handleMediaState(session, msg);
                break;
            case "reaction":
                handleReaction(session, msg);
                break;
            case "wb-stroke":
                handleWhiteboardStroke(session, msg);
                break;
            case "wb-undo":
                handleWhiteboardUndo(session);
                break;
            case "wb-clear":
                handleWhiteboardClear(session);
                break;
            case "host-action":
                handleHostAction(session, msg);
                break;
            case "ping":
                sendRaw(session, "{\"type\":\"pong\"}");
                break;
            default:
                break;
        }
    }

    private void handleJoin(Session session, JsonObject msg) {
        if (RoomRegistry.getPeerBySessionId(session.getId()) != null) return;

        String roomCode = (String) session.getUserProperties().get("roomCode");
        if (roomCode == null) return;

        String mode = getStr(msg, "mode", "meet");
        HttpSession httpSession = (HttpSession) session.getUserProperties().get(HTTP_SESSION_KEY);

        Integer userId = null;
        String sessionName = null;
        String avatarColor = null;
        if (httpSession != null) {
            try {
                Object uid = httpSession.getAttribute("userId");
                Object uname = httpSession.getAttribute("userName");
                Object ucolor = httpSession.getAttribute("userAvatarColor");
                if (uid instanceof Integer) userId = (Integer) uid;
                if (uname instanceof String) sessionName = (String) uname;
                if (ucolor instanceof String) avatarColor = (String) ucolor;
            } catch (IllegalStateException ignored) {}
        }

        String requestedName = ValidationUtil.trim(getStr(msg, "displayName", ""));
        String displayName = !requestedName.isEmpty() ? requestedName : (sessionName != null ? sessionName : "Guest");
        if (displayName.length() > 60) displayName = displayName.substring(0, 60);
        if (avatarColor == null || avatarColor.isBlank()) {
            avatarColor = ValidationUtil.pickAvatarColor(displayName);
        }

        Meeting meeting = null;
        boolean isHost = false;
        try {
            meeting = meetingDAO.findOrCreate(roomCode, userId, "Meeting " + roomCode);
            if (userId != null && meeting.getHostUserId() != null && meeting.getHostUserId().equals(userId)) {
                isHost = true;
            }
        } catch (SQLException e) {
            System.err.println("[MeetingWebSocket] DB lookup on join failed: " + e.getMessage());
        }

        RoomState room = RoomRegistry.getOrCreateRoom(roomCode);
        if (meeting != null) {
            if (meeting.isLocked()) room.setLocked(true);
            if (meeting.isWaitingRoom()) room.setWaitingRoom(true);
        }

        if (!isHost && "meet".equals(mode) && room.getPeers().isEmpty() && (meeting == null || meeting.getHostUserId() == null)) {
            isHost = true;
        }

        // Enforce room lock for non-hosts
        if ("meet".equals(mode) && room.isLocked() && !isHost) {
            JsonObject err = new JsonObject();
            err.addProperty("type", "error");
            err.addProperty("code", "ROOM_LOCKED");
            err.addProperty("message", "This meeting has been locked by the host.");
            sendRaw(session, GSON.toJson(err));
            return;
        }

        // Enforce passcode if set and not host
        if ("meet".equals(mode) && meeting != null && meeting.isPasscodeProtected() && !isHost) {
            String supplied = getStr(msg, "passcode", "");
            if (!meeting.getPasscode().equals(supplied)) {
                JsonObject err = new JsonObject();
                err.addProperty("type", "error");
                err.addProperty("code", "BAD_PASSCODE");
                err.addProperty("message", "Incorrect meeting passcode.");
                sendRaw(session, GSON.toJson(err));
                return;
            }
        }

        String peerId = UUID.randomUUID().toString().substring(0, 12);
        Peer peer = new Peer(peerId, session, roomCode, displayName, userId, avatarColor, isHost);
        peer.setAudioEnabled(getBool(msg, "audioEnabled", true));
        peer.setVideoEnabled(getBool(msg, "videoEnabled", true));
        session.getUserProperties().put("mode", mode);

        // Waiting Room isolation: non-hosts wait in pendingPeers until admitted by host
        if ("meet".equals(mode) && room.isWaitingRoom() && !isHost) {
            RoomRegistry.addPendingPeer(peer);
            JsonObject waitingAck = new JsonObject();
            waitingAck.addProperty("type", "waiting-pending");
            waitingAck.addProperty("peerId", peerId);
            waitingAck.addProperty("meetingTitle", meeting != null ? meeting.getTitle() : "Meeting " + roomCode);
            peer.send(GSON.toJson(waitingAck));

            JsonObject notifyHost = new JsonObject();
            notifyHost.addProperty("type", "waiting-request");
            notifyHost.add("peer", peer.toJson());
            RoomRegistry.broadcastToHosts(roomCode, GSON.toJson(notifyHost));
            return;
        }

        completeJoin(peer, meeting, room, mode);
    }

    private void completeJoin(Peer peer, Meeting meeting, RoomState room, String mode) {
        String roomCode = peer.getRoomCode();

        if (peer.isHost() && meeting != null && !meeting.isActive()) {
            try { meetingDAO.reactivateMeeting(roomCode); } catch (SQLException ignored) {}
        }

        if ("meet".equals(mode) && peer.getUserId() != null && meeting != null) {
            try {
                int historyId = meetingDAO.recordHistoryJoin(peer.getUserId(), meeting, peer.isHost() ? "HOST" : "PARTICIPANT");
                peer.setHistoryId(historyId);
            } catch (SQLException e) {
                System.err.println("[MeetingWebSocket] history insert failed: " + e.getMessage());
            }
        }

        List<Peer> existingPeers = RoomRegistry.getPeersSnapshot(roomCode);
        // Remove self if coming via admitPendingPeer
        existingPeers.removeIf(p -> p.getPeerId().equals(peer.getPeerId()));
        if (!room.getPeers().containsKey(peer.getPeerId())) {
            RoomRegistry.addPeer(peer);
        }

        JsonObject welcome = new JsonObject();
        welcome.addProperty("type", "welcome");
        welcome.addProperty("peerId", peer.getPeerId());
        welcome.addProperty("roomCode", roomCode);
        welcome.addProperty("meetingTitle", meeting != null ? meeting.getTitle() : "Meeting " + roomCode);
        welcome.addProperty("isHost", peer.isHost());
        welcome.addProperty("isLocked", room.isLocked());
        welcome.addProperty("waitingRoom", room.isWaitingRoom());
        welcome.addProperty("displayName", peer.getDisplayName());
        welcome.addProperty("avatarColor", peer.getAvatarColor());

        JsonArray peersArr = new JsonArray();
        for (Peer p : existingPeers) {
            peersArr.add(p.toJson());
        }
        welcome.add("peers", peersArr);

        // Send pending waiting room queue to hosts
        if (peer.isHost()) {
            JsonArray pendingArr = new JsonArray();
            for (Peer wp : RoomRegistry.getPendingSnapshot(roomCode)) {
                pendingArr.add(wp.toJson());
            }
            welcome.add("pendingPeers", pendingArr);
        }

        // Send persisted JDBC chat history (including file attachments)
        JsonArray historyArr = new JsonArray();
        try {
            List<ChatMessage> dbMessages = messageDAO.getByRoom(roomCode, peer.getDisplayName(), 120);
            for (ChatMessage cm : dbMessages) {
                historyArr.add(chatToJson(cm, null));
            }
        } catch (SQLException e) {
            System.err.println("[MeetingWebSocket] Failed to load chat history: " + e.getMessage());
        }
        welcome.add("chatHistory", historyArr);

        // Send current collaborative whiteboard snapshot for late joiners
        if ("meet".equals(mode)) {
            welcome.add("whiteboard", room.getWhiteboardSnapshot());
        }

        peer.send(GSON.toJson(welcome));

        JsonObject joined = new JsonObject();
        joined.addProperty("type", "peer-joined");
        joined.add("peer", peer.toJson());
        RoomRegistry.broadcast(roomCode, GSON.toJson(joined), peer.getPeerId());

        if ("meet".equals(mode)) {
            JsonObject sysMsg = new JsonObject();
            sysMsg.addProperty("type", "system");
            sysMsg.addProperty("content", peer.getDisplayName() + " joined the meeting");
            sysMsg.addProperty("time", nowTime());
            RoomRegistry.broadcast(roomCode, GSON.toJson(sysMsg), peer.getPeerId());
        }
    }

    private void handleSignal(Session session, JsonObject msg) {
        Peer sender = activePeer(session);
        if (sender == null) return;
        String targetPeerId = getStr(msg, "to", "");
        if (targetPeerId.isEmpty()) return;
        Peer target = RoomRegistry.getPeer(sender.getRoomCode(), targetPeerId);
        if (target == null) return;

        JsonObject relay = new JsonObject();
        relay.addProperty("type", "signal");
        relay.addProperty("from", sender.getPeerId());
        if (msg.has("data")) relay.add("data", msg.get("data"));
        target.send(GSON.toJson(relay));
    }

    private void handleChat(Session session, JsonObject msg) {
        Peer sender = activePeer(session);
        if (sender == null) return;

        String content = ValidationUtil.trim(getStr(msg, "content", ""));
        if (content.isEmpty()) return;
        if (content.length() > 2000) content = content.substring(0, 2000);

        String recipientPeerId = ValidationUtil.trim(getStr(msg, "recipientPeerId", ""));
        String recipientName = null;
        Peer recipientPeer = null;
        if (!recipientPeerId.isEmpty() && !"everyone".equalsIgnoreCase(recipientPeerId)) {
            recipientPeer = RoomRegistry.getPeer(sender.getRoomCode(), recipientPeerId);
            if (recipientPeer != null) recipientName = recipientPeer.getDisplayName();
        }

        ChatMessage cm = new ChatMessage();
        cm.setMeetingCode(sender.getRoomCode());
        cm.setSenderUserId(sender.getUserId());
        cm.setSenderName(sender.getDisplayName());
        cm.setRecipientName(recipientName);
        cm.setMessageType("CHAT");
        cm.setContent(content);

        try {
            messageDAO.save(cm);
        } catch (SQLException e) {
            System.err.println("[MeetingWebSocket] Failed to persist chat message: " + e.getMessage());
        }

        broadcastChatMessage(sender, cm, recipientPeer);
    }

    /** Re-broadcasts a securely uploaded file message that FileUploadServlet already validated & saved in DB. */
    private void handleFileMessageBroadcast(Session session, JsonObject msg) {
        Peer sender = activePeer(session);
        if (sender == null) return;
        String storedName = ValidationUtil.trim(getStr(msg, "storedName", ""));
        if (storedName.isEmpty()) return;

        try {
            ChatMessage cm = messageDAO.findByStoredAttachment(storedName);
            if (cm == null || !cm.getMeetingCode().equalsIgnoreCase(sender.getRoomCode())) return;
            String recipientPeerId = ValidationUtil.trim(getStr(msg, "recipientPeerId", ""));
            Peer recipientPeer = (!recipientPeerId.isEmpty() && !"everyone".equalsIgnoreCase(recipientPeerId))
                    ? RoomRegistry.getPeer(sender.getRoomCode(), recipientPeerId)
                    : null;
            broadcastChatMessage(sender, cm, recipientPeer);
        } catch (SQLException e) {
            System.err.println("[MeetingWebSocket] file-message lookup failed: " + e.getMessage());
        }
    }

    private void broadcastChatMessage(Peer sender, ChatMessage cm, Peer recipientPeer) {
        JsonObject out = chatToJson(cm, sender.getPeerId());
        out.addProperty("avatarColor", sender.getAvatarColor());
        out.addProperty("recipientPeerId", recipientPeer != null ? recipientPeer.getPeerId() : "");
        String json = GSON.toJson(out);

        if (recipientPeer != null) {
            sender.send(json);
            if (!recipientPeer.getPeerId().equals(sender.getPeerId())) {
                recipientPeer.send(json);
            }
        } else {
            RoomRegistry.broadcast(sender.getRoomCode(), json, null);
        }
    }

    private void handleTyping(Session session, JsonObject msg) {
        Peer sender = activePeer(session);
        if (sender == null) return;
        JsonObject out = new JsonObject();
        out.addProperty("type", "typing");
        out.addProperty("peerId", sender.getPeerId());
        out.addProperty("displayName", sender.getDisplayName());
        out.addProperty("isTyping", getBool(msg, "isTyping", false));
        RoomRegistry.broadcast(sender.getRoomCode(), GSON.toJson(out), sender.getPeerId());
    }

    private void handleMediaState(Session session, JsonObject msg) {
        Peer sender = activePeer(session);
        if (sender == null) return;
        if (msg.has("audioEnabled")) sender.setAudioEnabled(getBool(msg, "audioEnabled", sender.isAudioEnabled()));
        if (msg.has("videoEnabled")) sender.setVideoEnabled(getBool(msg, "videoEnabled", sender.isVideoEnabled()));
        if (msg.has("screenSharing")) sender.setScreenSharing(getBool(msg, "screenSharing", sender.isScreenSharing()));
        if (msg.has("handRaised")) sender.setHandRaised(getBool(msg, "handRaised", sender.isHandRaised()));
        broadcastPeerState(sender.getRoomCode(), sender);
    }

    private void handleReaction(Session session, JsonObject msg) {
        Peer sender = activePeer(session);
        if (sender == null) return;
        String emoji = getStr(msg, "emoji", "");
        if (emoji.isEmpty() || emoji.length() > 16) return;

        JsonObject out = new JsonObject();
        out.addProperty("type", "reaction");
        out.addProperty("peerId", sender.getPeerId());
        out.addProperty("displayName", sender.getDisplayName());
        out.addProperty("emoji", emoji);
        RoomRegistry.broadcast(sender.getRoomCode(), GSON.toJson(out), null);
    }

    private void handleWhiteboardStroke(Session session, JsonObject msg) {
        Peer sender = activePeer(session);
        if (sender == null || !msg.has("stroke") || !msg.get("stroke").isJsonObject()) return;
        RoomState room = RoomRegistry.getRoom(sender.getRoomCode());
        if (room == null) return;
        JsonObject stroke = msg.getAsJsonObject("stroke");
        stroke.addProperty("by", sender.getPeerId());
        room.addStroke(stroke);

        JsonObject out = new JsonObject();
        out.addProperty("type", "wb-stroke");
        out.add("stroke", stroke);
        RoomRegistry.broadcast(sender.getRoomCode(), GSON.toJson(out), sender.getPeerId());
    }

    private void handleWhiteboardUndo(Session session) {
        Peer sender = activePeer(session);
        if (sender == null) return;
        RoomState room = RoomRegistry.getRoom(sender.getRoomCode());
        if (room == null || !room.undoLastStroke()) return;

        JsonObject out = new JsonObject();
        out.addProperty("type", "wb-sync");
        out.add("whiteboard", room.getWhiteboardSnapshot());
        RoomRegistry.broadcast(sender.getRoomCode(), GSON.toJson(out), null);
    }

    private void handleWhiteboardClear(Session session) {
        Peer sender = activePeer(session);
        if (sender == null) return;
        RoomState room = RoomRegistry.getRoom(sender.getRoomCode());
        if (room == null) return;
        room.clearWhiteboard();

        JsonObject out = new JsonObject();
        out.addProperty("type", "wb-clear");
        out.addProperty("by", sender.getDisplayName());
        RoomRegistry.broadcast(sender.getRoomCode(), GSON.toJson(out), null);
    }

    private void handleHostAction(Session session, JsonObject msg) {
        Peer host = activePeer(session);
        if (host == null || !host.isHost()) return;

        String action = getStr(msg, "action", "");
        String targetPeerId = getStr(msg, "targetPeerId", "");
        String roomCode = host.getRoomCode();
        RoomState room = RoomRegistry.getRoom(roomCode);

        switch (action) {
            case "admit-peer": {
                admitSinglePeer(roomCode, targetPeerId, room);
                break;
            }
            case "admit-all": {
                for (Peer wp : RoomRegistry.getPendingSnapshot(roomCode)) {
                    admitSinglePeer(roomCode, wp.getPeerId(), room);
                }
                break;
            }
            case "reject-peer": {
                Peer rejected = RoomRegistry.rejectPendingPeer(roomCode, targetPeerId);
                if (rejected != null) {
                    JsonObject cmd = new JsonObject();
                    cmd.addProperty("type", "waiting-rejected");
                    cmd.addProperty("by", host.getDisplayName());
                    rejected.send(GSON.toJson(cmd));
                    try { rejected.getSession().close(); } catch (IOException ignored) {}
                    broadcastWaitingRemoved(roomCode, targetPeerId);
                }
                break;
            }
            case "toggle-waiting-room": {
                if (room != null) {
                    boolean next = !room.isWaitingRoom();
                    room.setWaitingRoom(next);
                    try { meetingDAO.setWaitingRoom(roomCode, next); } catch (SQLException ignored) {}
                    JsonObject out = new JsonObject();
                    out.addProperty("type", "waiting-room-state");
                    out.addProperty("waitingRoom", next);
                    RoomRegistry.broadcast(roomCode, GSON.toJson(out), null);
                }
                break;
            }
            case "mute-peer": {
                Peer target = RoomRegistry.getPeer(roomCode, targetPeerId);
                if (target != null) {
                    target.setAudioEnabled(false);
                    JsonObject cmd = new JsonObject();
                    cmd.addProperty("type", "force-mute");
                    cmd.addProperty("by", host.getDisplayName());
                    target.send(GSON.toJson(cmd));
                    broadcastPeerState(roomCode, target);
                }
                break;
            }
            case "mute-all": {
                for (Peer p : RoomRegistry.getPeersSnapshot(roomCode)) {
                    if (p.getPeerId().equals(host.getPeerId())) continue;
                    p.setAudioEnabled(false);
                    JsonObject cmd = new JsonObject();
                    cmd.addProperty("type", "force-mute");
                    cmd.addProperty("by", host.getDisplayName());
                    p.send(GSON.toJson(cmd));
                    broadcastPeerState(roomCode, p);
                }
                break;
            }
            case "kick-peer": {
                Peer target = RoomRegistry.getPeer(roomCode, targetPeerId);
                if (target != null && !target.getPeerId().equals(host.getPeerId())) {
                    JsonObject cmd = new JsonObject();
                    cmd.addProperty("type", "kicked");
                    cmd.addProperty("by", host.getDisplayName());
                    target.send(GSON.toJson(cmd));
                    try { target.getSession().close(); } catch (IOException ignored) {}
                }
                break;
            }
            case "toggle-lock": {
                if (room != null) {
                    boolean newLock = !room.isLocked();
                    room.setLocked(newLock);
                    try { meetingDAO.setLocked(roomCode, newLock); } catch (SQLException ignored) {}
                    JsonObject out = new JsonObject();
                    out.addProperty("type", "room-lock");
                    out.addProperty("isLocked", newLock);
                    out.addProperty("by", host.getDisplayName());
                    RoomRegistry.broadcast(roomCode, GSON.toJson(out), null);
                }
                break;
            }
            case "end-meeting": {
                try { meetingDAO.endMeeting(roomCode); } catch (SQLException ignored) {}
                JsonObject out = new JsonObject();
                out.addProperty("type", "meeting-ended");
                out.addProperty("by", host.getDisplayName());
                RoomRegistry.broadcast(roomCode, GSON.toJson(out), null);
                for (Peer wp : RoomRegistry.getPendingSnapshot(roomCode)) {
                    wp.send(GSON.toJson(out));
                    try { wp.getSession().close(); } catch (IOException ignored) {}
                }
                for (Peer p : RoomRegistry.getPeersSnapshot(roomCode)) {
                    try { p.getSession().close(); } catch (IOException ignored) {}
                }
                break;
            }
            default:
                break;
        }
    }

    private void admitSinglePeer(String roomCode, String targetPeerId, RoomState room) {
        if (room == null) return;
        Peer admitted = RoomRegistry.admitPendingPeer(roomCode, targetPeerId);
        if (admitted == null) return;
        Meeting meeting = null;
        try { meeting = meetingDAO.findByCode(roomCode); } catch (SQLException ignored) {}
        String mode = (String) admitted.getSession().getUserProperties().getOrDefault("mode", "meet");
        broadcastWaitingRemoved(roomCode, targetPeerId);
        completeJoin(admitted, meeting, room, mode);
    }

    private void broadcastWaitingRemoved(String roomCode, String peerId) {
        JsonObject out = new JsonObject();
        out.addProperty("type", "waiting-removed");
        out.addProperty("peerId", peerId);
        RoomRegistry.broadcastToHosts(roomCode, GSON.toJson(out));
    }

    @OnClose
    public void onClose(Session session) {
        Peer removed = RoomRegistry.removePeerBySessionId(session.getId());
        if (removed == null) return;

        if (removed.isWaiting()) {
            broadcastWaitingRemoved(removed.getRoomCode(), removed.getPeerId());
            return;
        }

        if (removed.getHistoryId() > 0) {
            meetingDAO.recordHistoryLeave(removed.getHistoryId(), removed.getDurationSeconds());
        }

        JsonObject left = new JsonObject();
        left.addProperty("type", "peer-left");
        left.addProperty("peerId", removed.getPeerId());
        left.addProperty("displayName", removed.getDisplayName());
        RoomRegistry.broadcast(removed.getRoomCode(), GSON.toJson(left), null);

        JsonObject sysMsg = new JsonObject();
        sysMsg.addProperty("type", "system");
        sysMsg.addProperty("content", removed.getDisplayName() + " left the meeting");
        sysMsg.addProperty("time", nowTime());
        RoomRegistry.broadcast(removed.getRoomCode(), GSON.toJson(sysMsg), null);
    }

    @OnError
    public void onError(Session session, Throwable error) {
        if (error != null && error.getMessage() != null && !error.getMessage().contains("Broken pipe")) {
            System.err.println("[MeetingWebSocket] Error: " + error.getMessage());
        }
    }

    /** Returns the sender only if they have been admitted (never grants active room actions to waiting peers). */
    private Peer activePeer(Session session) {
        Peer p = RoomRegistry.getPeerBySessionId(session.getId());
        return (p != null && !p.isWaiting()) ? p : null;
    }

    private void broadcastPeerState(String roomCode, Peer peer) {
        JsonObject out = new JsonObject();
        out.addProperty("type", "media-state");
        out.add("peer", peer.toJson());
        RoomRegistry.broadcast(roomCode, GSON.toJson(out), null);
    }

    private JsonObject chatToJson(ChatMessage cm, String senderPeerId) {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "chat");
        obj.addProperty("id", cm.getId());
        obj.addProperty("senderPeerId", senderPeerId != null ? senderPeerId : "");
        obj.addProperty("senderName", cm.getSenderName());
        obj.addProperty("recipientName", cm.getRecipientName() != null ? cm.getRecipientName() : "");
        obj.addProperty("isPrivate", cm.isPrivate());
        obj.addProperty("messageType", cm.getMessageType());
        obj.addProperty("content", cm.getContent());
        obj.addProperty("time", cm.getCreatedAt() != null ? cm.getFormattedTime() : nowTime());
        obj.addProperty("avatarColor", ValidationUtil.pickAvatarColor(cm.getSenderName()));
        if (cm.hasAttachment()) {
            obj.addProperty("attachmentName", cm.getAttachmentName());
            obj.addProperty("attachmentStoredName", cm.getAttachmentStoredName());
            obj.addProperty("attachmentMime", cm.getAttachmentMime() != null ? cm.getAttachmentMime() : "application/octet-stream");
            obj.addProperty("attachmentSize", cm.getFormattedAttachmentSize());
            obj.addProperty("isImage", cm.isImageAttachment());
        }
        return obj;
    }

    private String nowTime() {
        return new SimpleDateFormat("hh:mm a").format(new Date());
    }

    private void sendRaw(Session session, String text) {
        if (session == null || !session.isOpen()) return;
        synchronized (session) {
            try {
                session.getBasicRemote().sendText(text);
            } catch (IOException ignored) {}
        }
    }

    private void closeWithError(Session session, String message) {
        try {
            JsonObject err = new JsonObject();
            err.addProperty("type", "error");
            err.addProperty("message", message);
            sendRaw(session, GSON.toJson(err));
            session.close();
        } catch (IOException ignored) {}
    }

    private String getStr(JsonObject obj, String key, String fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : fallback;
    }

    private boolean getBool(JsonObject obj, String key, boolean fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsBoolean() : fallback;
    }
}
