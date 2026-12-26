package com.connectly.websocket;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import jakarta.websocket.Session;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory registry of active WebSocket meeting rooms,
 * isolated waiting-room queues, and collaborative whiteboard stroke histories.
 * Uses per-session synchronization to avoid Tomcat concurrent write exceptions.
 */
public final class RoomRegistry {

    public static final int MAX_WHITEBOARD_STROKES = 2000;

    public static class Peer {
        private final String peerId;
        private final Session session;
        private final String roomCode;
        private String displayName;
        private Integer userId;
        private String avatarColor;
        private boolean host;
        private boolean waiting;
        private boolean audioEnabled = true;
        private boolean videoEnabled = true;
        private boolean screenSharing = false;
        private boolean handRaised = false;
        private int historyId = 0;
        private final long joinedAtMillis = System.currentTimeMillis();

        public Peer(String peerId, Session session, String roomCode, String displayName,
                    Integer userId, String avatarColor, boolean host) {
            this.peerId = peerId;
            this.session = session;
            this.roomCode = roomCode;
            this.displayName = displayName;
            this.userId = userId;
            this.avatarColor = avatarColor != null && !avatarColor.isBlank() ? avatarColor : "#f97316";
            this.host = host;
        }

        public String getPeerId() { return peerId; }
        public Session getSession() { return session; }
        public String getRoomCode() { return roomCode; }
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        public Integer getUserId() { return userId; }
        public void setUserId(Integer userId) { this.userId = userId; }
        public String getAvatarColor() { return avatarColor; }
        public void setAvatarColor(String avatarColor) { this.avatarColor = avatarColor; }
        public boolean isHost() { return host; }
        public void setHost(boolean host) { this.host = host; }
        public boolean isWaiting() { return waiting; }
        public void setWaiting(boolean waiting) { this.waiting = waiting; }
        public boolean isAudioEnabled() { return audioEnabled; }
        public void setAudioEnabled(boolean audioEnabled) { this.audioEnabled = audioEnabled; }
        public boolean isVideoEnabled() { return videoEnabled; }
        public void setVideoEnabled(boolean videoEnabled) { this.videoEnabled = videoEnabled; }
        public boolean isScreenSharing() { return screenSharing; }
        public void setScreenSharing(boolean screenSharing) { this.screenSharing = screenSharing; }
        public boolean isHandRaised() { return handRaised; }
        public void setHandRaised(boolean handRaised) { this.handRaised = handRaised; }
        public int getHistoryId() { return historyId; }
        public void setHistoryId(int historyId) { this.historyId = historyId; }

        public int getDurationSeconds() {
            return (int) Math.max(0, (System.currentTimeMillis() - joinedAtMillis) / 1000L);
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("peerId", peerId);
            obj.addProperty("displayName", displayName);
            obj.addProperty("avatarColor", avatarColor);
            obj.addProperty("isHost", host);
            obj.addProperty("audioEnabled", audioEnabled);
            obj.addProperty("videoEnabled", videoEnabled);
            obj.addProperty("screenSharing", screenSharing);
            obj.addProperty("handRaised", handRaised);
            return obj;
        }

        public void send(String jsonText) {
            if (session == null || !session.isOpen()) return;
            synchronized (session) {
                try {
                    session.getBasicRemote().sendText(jsonText);
                } catch (IOException | IllegalStateException e) {
                    System.err.println("[RoomRegistry] Failed to send to peer " + peerId + ": " + e.getMessage());
                }
            }
        }
    }

    public static class RoomState {
        private final String roomCode;
        private final Map<String, Peer> peers = new ConcurrentHashMap<>();
        private final Map<String, Peer> pendingPeers = new ConcurrentHashMap<>();
        private final List<JsonObject> whiteboardStrokes = new ArrayList<>();
        private volatile boolean locked = false;
        private volatile boolean waitingRoom = false;

        public RoomState(String roomCode) {
            this.roomCode = roomCode;
        }

        public String getRoomCode() { return roomCode; }
        public Map<String, Peer> getPeers() { return peers; }
        public Map<String, Peer> getPendingPeers() { return pendingPeers; }
        public boolean isLocked() { return locked; }
        public void setLocked(boolean locked) { this.locked = locked; }
        public boolean isWaitingRoom() { return waitingRoom; }
        public void setWaitingRoom(boolean waitingRoom) { this.waitingRoom = waitingRoom; }

        public synchronized void addStroke(JsonObject stroke) {
            if (whiteboardStrokes.size() >= MAX_WHITEBOARD_STROKES) {
                whiteboardStrokes.remove(0);
            }
            whiteboardStrokes.add(stroke);
        }

        public synchronized boolean undoLastStroke() {
            if (whiteboardStrokes.isEmpty()) return false;
            whiteboardStrokes.remove(whiteboardStrokes.size() - 1);
            return true;
        }

        public synchronized void clearWhiteboard() {
            whiteboardStrokes.clear();
        }

        public synchronized JsonArray getWhiteboardSnapshot() {
            JsonArray arr = new JsonArray();
            for (JsonObject s : whiteboardStrokes) {
                arr.add(s);
            }
            return arr;
        }
    }

    private static final Map<String, RoomState> ROOMS = new ConcurrentHashMap<>();
    private static final Map<String, Peer> PEERS_BY_SESSION = new ConcurrentHashMap<>();

    private RoomRegistry() {}

    public static RoomState getOrCreateRoom(String roomCode) {
        return ROOMS.computeIfAbsent(roomCode.toLowerCase(), RoomState::new);
    }

    public static RoomState getRoom(String roomCode) {
        return roomCode == null ? null : ROOMS.get(roomCode.toLowerCase());
    }

    public static int getActiveCount(String roomCode) {
        RoomState r = getRoom(roomCode);
        return r == null ? 0 : r.getPeers().size();
    }

    public static int getPendingCount(String roomCode) {
        RoomState r = getRoom(roomCode);
        return r == null ? 0 : r.getPendingPeers().size();
    }

    public static void addPeer(Peer peer) {
        peer.setWaiting(false);
        RoomState room = getOrCreateRoom(peer.getRoomCode());
        room.getPendingPeers().remove(peer.getPeerId());
        room.getPeers().put(peer.getPeerId(), peer);
        PEERS_BY_SESSION.put(peer.getSession().getId(), peer);
    }

    public static void addPendingPeer(Peer peer) {
        peer.setWaiting(true);
        RoomState room = getOrCreateRoom(peer.getRoomCode());
        room.getPendingPeers().put(peer.getPeerId(), peer);
        PEERS_BY_SESSION.put(peer.getSession().getId(), peer);
    }

    /** Atomically admits a waiting peer into the active meeting room. */
    public static Peer admitPendingPeer(String roomCode, String peerId) {
        RoomState room = getRoom(roomCode);
        if (room == null) return null;
        Peer peer = room.getPendingPeers().remove(peerId);
        if (peer == null) return null;
        peer.setWaiting(false);
        room.getPeers().put(peer.getPeerId(), peer);
        return peer;
    }

    public static Peer rejectPendingPeer(String roomCode, String peerId) {
        RoomState room = getRoom(roomCode);
        if (room == null) return null;
        Peer peer = room.getPendingPeers().remove(peerId);
        if (peer != null) {
            PEERS_BY_SESSION.remove(peer.getSession().getId());
        }
        return peer;
    }

    public static Peer getPeerBySessionId(String sessionId) {
        return PEERS_BY_SESSION.get(sessionId);
    }

    public static Peer getPeer(String roomCode, String peerId) {
        RoomState room = getRoom(roomCode);
        return room == null ? null : room.getPeers().get(peerId);
    }

    public static Peer removePeerBySessionId(String sessionId) {
        Peer peer = PEERS_BY_SESSION.remove(sessionId);
        if (peer == null) return null;
        RoomState room = ROOMS.get(peer.getRoomCode().toLowerCase());
        if (room != null) {
            room.getPeers().remove(peer.getPeerId());
            room.getPendingPeers().remove(peer.getPeerId());
            if (room.getPeers().isEmpty() && room.getPendingPeers().isEmpty()) {
                ROOMS.remove(peer.getRoomCode().toLowerCase());
            }
        }
        return peer;
    }

    public static List<Peer> getPeersSnapshot(String roomCode) {
        RoomState room = getRoom(roomCode);
        if (room == null) return List.of();
        return new ArrayList<>(room.getPeers().values());
    }

    public static List<Peer> getPendingSnapshot(String roomCode) {
        RoomState room = getRoom(roomCode);
        if (room == null) return List.of();
        return new ArrayList<>(room.getPendingPeers().values());
    }

    public static void broadcast(String roomCode, String jsonText, String excludePeerId) {
        RoomState room = getRoom(roomCode);
        if (room == null) return;
        Collection<Peer> snapshot = new ArrayList<>(room.getPeers().values());
        for (Peer p : snapshot) {
            if (excludePeerId != null && excludePeerId.equals(p.getPeerId())) continue;
            p.send(jsonText);
        }
    }

    public static void broadcastToHosts(String roomCode, String jsonText) {
        RoomState room = getRoom(roomCode);
        if (room == null) return;
        for (Peer p : new ArrayList<>(room.getPeers().values())) {
            if (p.isHost()) p.send(jsonText);
        }
    }
}
