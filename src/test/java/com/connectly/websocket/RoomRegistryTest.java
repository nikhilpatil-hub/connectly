package com.connectly.websocket;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoomRegistryTest {

    @Test
    void isolatesWaitingRoomPeersAndAdmitsAtomically() {
        String room = "test-waiting-room";
        RoomRegistry.RoomState state = RoomRegistry.getOrCreateRoom(room);
        state.setWaitingRoom(true);

        // Using null session for pure state-machine verification
        RoomRegistry.Peer guest = new RoomRegistry.Peer("p-guest-1", null, room, "Guest Alice", null, "#3b82f6", false);
        guest.setWaiting(true);
        state.getPendingPeers().put(guest.getPeerId(), guest);

        assertEquals(1, RoomRegistry.getPendingCount(room));
        assertEquals(0, RoomRegistry.getActiveCount(room));

        RoomRegistry.Peer admitted = RoomRegistry.admitPendingPeer(room, "p-guest-1");
        assertNotNull(admitted);
        assertFalse(admitted.isWaiting());
        assertEquals(0, RoomRegistry.getPendingCount(room));
        assertEquals(1, RoomRegistry.getActiveCount(room));

        // Cleanup
        state.getPeers().clear();
    }

    @Test
    void managesWhiteboardStrokeHistoryUndoAndClear() {
        String room = "test-wb-room";
        RoomRegistry.RoomState state = RoomRegistry.getOrCreateRoom(room);
        state.clearWhiteboard();

        JsonObject s1 = new JsonObject();
        s1.addProperty("tool", "pen");
        JsonObject s2 = new JsonObject();
        s2.addProperty("tool", "rect");

        state.addStroke(s1);
        state.addStroke(s2);
        assertEquals(2, state.getWhiteboardSnapshot().size());

        assertTrue(state.undoLastStroke());
        assertEquals(1, state.getWhiteboardSnapshot().size());
        assertEquals("pen", state.getWhiteboardSnapshot().get(0).getAsJsonObject().get("tool").getAsString());

        state.clearWhiteboard();
        assertEquals(0, state.getWhiteboardSnapshot().size());
        assertFalse(state.undoLastStroke());
    }
}
