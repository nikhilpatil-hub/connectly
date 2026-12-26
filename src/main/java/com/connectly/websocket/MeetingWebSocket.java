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
 * Pure Jakarta WebSocket 2.1 Java WebSocket endpoint for WebRTC signaling, live chat,
 * participant presence, reactions, and host controls.
 * Runs natively inside Apache Tomcat 10.1 — zero Spring Boot required.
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
        session.setMaxTextMessageBufferSize(512 * 1024); // Allow large SDP offers/answers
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
            case "typing":
                handleTyping(session, msg);
                break;
            case "media-state":
                handleMediaState(session, msg);
                break;
            case "reaction":
                handleReaction(session, msg);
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
        // Ignore duplicate join on same session
        if (RoomRegistry.getPeerBySessionId(session.getId()) != null) return;

        String roomCode = (String) session.getUserProperties().get("roomCode");
        if (roomCode == null) return;

        String mode = getStr(msg, "mode", "meet"); // "meet" or "chat"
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
            } catch (IllegalStateException ignored) {
                // HTTP session invalidated
            }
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
        if (meeting != null && meeting.isLocked()) {
            room.setLocked(true);
        }

        // If first peer in room and no registered host, grant temporary host badge in meeting mode
        if (!isHost && "meet".equals(mode) && room.getPeers().isEmpty() && (meeting == null || meeting.getHostUserId() == null)) {
            isHost = true;
        }

        // Enforce room lock for non-host users joining video call
        if ("meet".equals(mode) && room.isLocked() && !isHost) {
            JsonObject err = new JsonObject();
            err.addProperty("type", "error");
            err.addProperty("code", "ROOM_LOCKED");
            err.addProperty("message", "This meeting has been locked by the host.");
            sendRaw(session, GSON.toJson(err));
            return;
        }

        // Enforce passcode if set and user isn't host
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

        // Reactivate if host joins a previously ended meeting
        if (isHost && meeting != null && !meeting.isActive()) {
            try {
                meetingDAO.reactivateMeeting(roomCode);
            } catch (SQLException ignored) {}
        }

        String peerId = UUID.randomUUID().toString().substring(0, 12);
        Peer peer = new Peer(peerId, session, roomCode, displayName, userId, avatarColor, isHost);
        peer.setAudioEnabled(getBool(msg, "audioEnabled", true));
        peer.setVideoEnabled(getBool(msg, "videoEnabled", true));

        // Record history row for logged-in user joining a video meeting
        if ("meet".equals(mode) && userId != null && meeting != null) {
            try {
                int historyId = meetingDAO.recordHistoryJoin(userId, meeting, isHost ? "HOST" : "PARTICIPANT");
                peer.setHistoryId(historyId);
            } catch (SQLException e) {
                System.err.println("[MeetingWebSocket] history insert failed: " + e.getMessage());
            }
        }

        List<Peer> existingPeers = RoomRegistry.getPeersSnapshot(roomCode);
        RoomRegistry.addPeer(peer);

        // Send welcome packet with existing peers + persisted chat history from JDBC
        JsonObject welcome = new JsonObject();
        welcome.addProperty("type", "welcome");
        welcome.addProperty("peerId", peerId);
        welcome.addProperty("roomCode", roomCode);
        welcome.addProperty("meetingTitle", meeting != null ? meeting.getTitle() : "Meeting " + roomCode);
        welcome.addProperty("isHost", isHost);
        welcome.addProperty("isLocked", room.isLocked());
        welcome.addProperty("displayName", displayName);
        welcome.addProperty("avatarColor", avatarColor);

        JsonArray peersArr = new JsonArray();
        for (Peer p : existingPeers) {
            peersArr.add(p.toJson());
        }
        welcome.add("peers", peersArr);

        JsonArray historyArr = new JsonArray();
        try {
            List<ChatMessage> dbMessages = messageDAO.getByRoom(roomCode, displayName, 120);
            for (ChatMessage cm : dbMessages) {
                historyArr.add(chatToJson(cm, null));
            }
        } catch (SQLException e) {
            System.err.println("[MeetingWebSocket] Failed to load chat history: " + e.getMessage());
        }
        welcome.add("chatHistory", historyArr);
        peer.send(GSON.toJson(welcome));

        // Broadcast new peer joined to everyone else
        JsonObject joined = new JsonObject();
        joined.addProperty("type", "peer-joined");
        joined.add("peer", peer.toJson());
        RoomRegistry.broadcast(roomCode, GSON.toJson(joined), peerId);

        // Broadcast lightweight system notice for video call joins
        if ("meet".equals(mode)) {
            JsonObject sysMsg = new JsonObject();
            sysMsg.addProperty("type", "system");
            sysMsg.addProperty("content", displayName + " joined the meeting");
            sysMsg.addProperty("time", nowTime());
            RoomRegistry.broadcast(roomCode, GSON.toJson(sysMsg), peerId);
        }
    }

    private void handleSignal(Session session, JsonObject msg) {
        Peer sender = RoomRegistry.getPeerBySessionId(session.getId());
        if (sender == null) return;

        String targetPeerId = getStr(msg, "to", "");
        if (targetPeerId.isEmpty()) return;

        Peer target = RoomRegistry.getPeer(sender.getRoomCode(), targetPeerId);
        if (target == null) return;

        JsonObject relay = new JsonObject();
        relay.addProperty("type", "signal");
        relay.addProperty("from", sender.getPeerId());
        if (msg.has("data")) {
            relay.add("data", msg.get("data"));
        }
        target.send(GSON.toJson(relay));
    }

    private void handleChat(Session session, JsonObject msg) {
        Peer sender = RoomRegistry.getPeerBySessionId(session.getId());
        if (sender == null) return;

        String content = ValidationUtil.trim(getStr(msg, "content", ""));
        if (content.isEmpty()) return;
        if (content.length() > 2000) content = content.substring(0, 2000);

        String recipientPeerId = ValidationUtil.trim(getStr(msg, "recipientPeerId", ""));
        String recipientName = null;
        Peer recipientPeer = null;
        if (!recipientPeerId.isEmpty() && !"everyone".equalsIgnoreCase(recipientPeerId)) {
            recipientPeer = RoomRegistry.getPeer(sender.getRoomCode(), recipientPeerId);
            if (recipientPeer != null) {
                recipientName = recipientPeer.getDisplayName();
            }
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
        Peer sender = RoomRegistry.getPeerBySessionId(session.getId());
        if (sender == null) return;
        JsonObject out = new JsonObject();
        out.addProperty("type", "typing");
        out.addProperty("peerId", sender.getPeerId());
        out.addProperty("displayName", sender.getDisplayName());
        out.addProperty("isTyping", getBool(msg, "isTyping", false));
        RoomRegistry.broadcast(sender.getRoomCode(), GSON.toJson(out), sender.getPeerId());
    }

    private void handleMediaState(Session session, JsonObject msg) {
        Peer sender = RoomRegistry.getPeerBySessionId(session.getId());
        if (sender == null) return;
        if (msg.has("audioEnabled")) sender.setAudioEnabled(getBool(msg, "audioEnabled", sender.isAudioEnabled()));
        if (msg.has("videoEnabled")) sender.setVideoEnabled(getBool(msg, "videoEnabled", sender.isVideoEnabled()));
        if (msg.has("screenSharing")) sender.setScreenSharing(getBool(msg, "screenSharing", sender.isScreenSharing()));
        if (msg.has("handRaised")) sender.setHandRaised(getBool(msg, "handRaised", sender.isHandRaised()));

        JsonObject out = new JsonObject();
        out.addProperty("type", "media-state");
        out.add("peer", sender.toJson());
        RoomRegistry.broadcast(sender.getRoomCode(), GSON.toJson(out), null);
    }

    private void handleReaction(Session session, JsonObject msg) {
        Peer sender = RoomRegistry.getPeerBySessionId(session.getId());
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

    private void handleHostAction(Session session, JsonObject msg) {
        Peer host = RoomRegistry.getPeerBySessionId(session.getId());
        if (host == null || !host.isHost()) return;

        String action = getStr(msg, "action", "");
        String targetPeerId = getStr(msg, "targetPeerId", "");
        String roomCode = host.getRoomCode();

        switch (action) {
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
                    try {
                        target.getSession().close();
                    } catch (IOException ignored) {}
                }
                break;
            }
            case "toggle-lock": {
                RoomState room = RoomRegistry.getRoom(roomCode);
                if (room != null) {
                    boolean newLock = !room.isLocked();
                    room.setLocked(newLock);
                    try {
                        meetingDAO.setLocked(roomCode, newLock);
                    } catch (SQLException ignored) {}
                    JsonObject out = new JsonObject();
                    out.addProperty("type", "room-lock");
                    out.addProperty("isLocked", newLock);
                    out.addProperty("by", host.getDisplayName());
                    RoomRegistry.broadcast(roomCode, GSON.toJson(out), null);
                }
                break;
            }
            case "end-meeting": {
                try {
                    meetingDAO.endMeeting(roomCode);
                } catch (SQLException ignored) {}
                JsonObject out = new JsonObject();
                out.addProperty("type", "meeting-ended");
                out.addProperty("by", host.getDisplayName());
                RoomRegistry.broadcast(roomCode, GSON.toJson(out), null);
                for (Peer p : RoomRegistry.getPeersSnapshot(roomCode)) {
                    try {
                        p.getSession().close();
                    } catch (IOException ignored) {}
                }
                break;
            }
            default:
                break;
        }
    }

    @OnClose
    public void onClose(Session session) {
        Peer removed = RoomRegistry.removePeerBySessionId(session.getId());
        if (removed == null) return;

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
