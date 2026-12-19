package com.greatbidder.ipl;

import com.greatbidder.ipl.model.*;
import com.greatbidder.ipl.model.IplSeedData.PlayerTemplate;
import com.greatbidder.ipl.model.SeasonModels.SeasonState;
import com.greatbidder.ipl.service.AuctionEngine;
import com.greatbidder.ipl.service.RoomManager;
import com.greatbidder.ipl.service.SeasonEngine;
import com.greatbidder.ipl.service.SeedDataService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuctionApplicationTests {

    @Autowired SeedDataService seed;
    @Autowired AuctionEngine auctionEngine;
    @Autowired RoomManager roomManager;
    @Autowired SeasonEngine seasonEngine;
    @Autowired MockMvc mockMvc;

    @Test
    void seedDataLoadsCorrectly() {
        assertEquals(10, seed.getAllTeamTemplates().size());
        assertEquals(40, seed.getSets().size());
        assertEquals(476, seed.getAllPlayers().size());
    }

    @Test
    void bidIncrementsFollowIplSlabs() {
        assertEquals(30, auctionEngine.nextBidAmount(0, 30, null));
        assertEquals(35, auctionEngine.nextBidAmount(30, 30, "CSK"));
        assertEquals(110, auctionEngine.nextBidAmount(100, 100, "CSK"));
        assertEquals(220, auctionEngine.nextBidAmount(200, 200, "CSK"));
        assertEquals(1025, auctionEngine.nextBidAmount(1000, 200, "CSK"));
    }

    @Test
    void megaRetentionCalculatesPurseAndRtmCards() {
        RoomState room = roomManager.createSoloRoom("CSK", AuctionMode.MEGA, Difficulty.NORMAL, false);
        assertEquals(RoomPhase.RETAIN, room.getPhase());
        TeamState csk = room.getTeams().get("CSK");
        String err = auctionEngine.applyRetention(room, csk, List.of("ruturaj-gaikwad", "shivam-dube"), Map.of());
        assertNull(err);
        assertEquals(2, csk.getSquad().size());
        assertEquals(15000 - 1800 - 1400, csk.getPurse());
        assertEquals(3, csk.getRtmCards());
    }

    @Test
    void soloAuctionAndSeasonSimulationCompleteSuccessfully() {
        RoomState room = roomManager.createSoloRoom("MI", AuctionMode.MINI, Difficulty.NORMAL, false);
        assertEquals(RoomPhase.PLAY, room.getPhase());
        assertFalse(room.getLots().isEmpty());

        String bidErr = auctionEngine.placeBid(room, "MI");
        assertNull(bidErr);
        assertEquals("MI", room.getHighestBidderTeam());

        // Fast-forward auction to DONE by auto-filling and starting season
        auctionEngine.autoFillShortSquads(room);
        for (TeamState t : room.getTeams().values()) {
            assertTrue(t.getSquad().size() >= 18, t.getCode() + " should have >= 18 players");
        }

        SeasonState season = seasonEngine.startSeason(room);
        assertEquals(70, season.getFixtures().size());
        seasonEngine.simWholeSeason(room);
        assertEquals("COMPLETE", season.getPhase());
        assertNotNull(season.getChampion());
    }

    @Test
    void showcaseRoomPnbseAndThymeleafPagesRender() throws Exception {
        assertNotNull(roomManager.getRoom("WELCOME"));
        assertNotNull(roomManager.getRoom("PNBSE"));
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/join/WELCOME")).andExpect(status().isOk());
        mockMvc.perform(get("/join/PNBSE")).andExpect(status().isOk());
        mockMvc.perform(get("/friends")).andExpect(status().isOk());
        mockMvc.perform(get("/teams")).andExpect(status().isOk());
        mockMvc.perform(get("/players")).andExpect(status().isOk());
        mockMvc.perform(get("/how-to-play")).andExpect(status().isOk());
        mockMvc.perform(get("/api/rooms/WELCOME/state")).andExpect(status().isOk());
        mockMvc.perform(get("/api/rooms/WELCOME/invite")).andExpect(status().isOk());
        mockMvc.perform(get("/api/rooms/PNBSE/state")).andExpect(status().isOk());
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    @Test
    void disablingAiBotsPreventsAutoBidding() {
        RoomState room = roomManager.createFriendsRoom("Host", "CSK", AuctionMode.MINI, Difficulty.NORMAL, 5, false, 15000, false);
        roomManager.startAuctionPlay(room);
        assertFalse(room.isAiBotsEnabled());
        boolean botBid = auctionEngine.processBotBids(room, System.currentTimeMillis() + 60_000L);
        assertFalse(botBid);
    }
}

