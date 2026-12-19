package com.greatbidder.ipl.service;

import com.greatbidder.ipl.model.*;
import com.greatbidder.ipl.model.IplSeedData.PlayerTemplate;
import jakarta.annotation.PostConstruct;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RoomManager {
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private final SecureRandom random = new SecureRandom();
    private final Map<String, RoomState> rooms = new ConcurrentHashMap<>();
    private final Map<String, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    // Server stats
    private final AtomicInteger gamesFinished = new AtomicInteger(0);
    private final Map<String, Integer> teamPickCounts = new ConcurrentHashMap<>();
    private final Map<String, List<Integer>> playerSalePrices = new ConcurrentHashMap<>();

    private final SeedDataService seed;
    private final AuctionEngine auctionEngine;
    private final SeasonEngine seasonEngine;

    public RoomManager(SeedDataService seed, AuctionEngine auctionEngine, SeasonEngine seasonEngine) {
        this.seed = seed;
        this.auctionEngine = auctionEngine;
        this.seasonEngine = seasonEngine;
    }

    @PostConstruct
    public void seedShowcaseRoom() {
        // Pre-seed WELCOME and PNBSE showcase rooms so /#join/WELCOME, #join welcome, and /#join/PNBSE work immediately
        seedOpenRoom("WELCOME");
        seedOpenRoom("PNBSE");
    }

    private void seedOpenRoom(String code) {
        RoomState room = new RoomState();
        room.setCode(code);
        room.setSolo(false);
        room.setMode(AuctionMode.MINI);
        room.setDifficulty(Difficulty.NORMAL);
        room.setTeams(auctionEngine.initTeams(AuctionMode.MINI, 15000));
        Participant host = new Participant("bot-host", "Auction Host", "CSK", true);
        host.setConnected(false);
        room.getParticipants().put(host.getId(), host);
        room.getTeams().get("CSK").setHumanParticipantId(host.getId());
        room.addEvent("PHASE", null, null, 0, "Room " + code + " is open! Pick any team to join.");
        rooms.put(room.getCode(), room);
    }

    public RoomState getRoom(String code) {
        if (code == null) return null;
        return rooms.get(code.trim().toUpperCase(Locale.ROOT));
    }

    public RoomState createSoloRoom(String teamCode, AuctionMode mode, Difficulty difficulty, boolean tradeFirst) {
        String code = generateCode();
        RoomState room = new RoomState();
        room.setCode(code);
        room.setSolo(true);
        room.setMode(mode);
        room.setDifficulty(difficulty != null ? difficulty : Difficulty.NORMAL);
        room.setTradeEnabled(tradeFirst || mode == AuctionMode.MEGA);
        room.setTeams(auctionEngine.initTeams(mode, 15000));

        String validTeam = room.getTeams().containsKey(teamCode) ? teamCode : "CSK";
        Participant p = new Participant(UUID.randomUUID().toString(), "You", validTeam, true);
        room.getParticipants().put(p.getId(), p);
        room.getTeams().get(validTeam).setHumanParticipantId(p.getId());
        teamPickCounts.merge(validTeam, 1, Integer::sum);

        if (mode == AuctionMode.MEGA) {
            room.setPhase(RoomPhase.RETAIN);
            auctionEngine.autoRetainForBots(room);
        } else if (tradeFirst) {
            room.setPhase(RoomPhase.TRADE);
            room.setPhaseEndsAtMs(System.currentTimeMillis() + room.getTradeMinutes() * 60_000L);
        } else {
            startAuctionPlay(room);
        }
        rooms.put(code, room);
        return room;
    }

    public RoomState createFriendsRoom(String playerName, String teamCode, AuctionMode mode,
                                       Difficulty difficulty, int bidTimerSec, boolean tradeEnabled, int megaPurseLakhs, boolean aiBotsEnabled) {
        return createFriendsRoom(playerName, teamCode, mode, difficulty, bidTimerSec, tradeEnabled, megaPurseLakhs, aiBotsEnabled, null);
    }

    public RoomState createFriendsRoom(String playerName, String teamCode, AuctionMode mode,
                                       Difficulty difficulty, int bidTimerSec, boolean tradeEnabled, int megaPurseLakhs, boolean aiBotsEnabled, String customCode) {
        String code = sanitizeCustomCode(customCode);
        if (code == null || rooms.containsKey(code)) {
            code = generateCode();
        }
        RoomState room = new RoomState();
        room.setCode(code);
        room.setSolo(false);
        room.setMode(mode);
        room.setDifficulty(difficulty != null ? difficulty : Difficulty.NORMAL);
        room.setBidTimerSec(Math.max(3, Math.min(12, bidTimerSec)));
        room.setTradeEnabled(tradeEnabled);
        room.setAiBotsEnabled(aiBotsEnabled);
        room.setMegaPurseLakhs(megaPurseLakhs > 0 ? megaPurseLakhs : 15000);
        room.setTeams(auctionEngine.initTeams(mode, room.getMegaPurseLakhs()));
        room.setPhase(RoomPhase.LOBBY);

        String validTeam = room.getTeams().containsKey(teamCode) ? teamCode : "CSK";
        Participant host = new Participant(UUID.randomUUID().toString(), sanitizeName(playerName), validTeam, true);
        room.getParticipants().put(host.getId(), host);
        room.getTeams().get(validTeam).setHumanParticipantId(host.getId());
        teamPickCounts.merge(validTeam, 1, Integer::sum);
        room.addEvent("PHASE", validTeam, null, 0, host.getName() + " opened room " + code + " as " + validTeam);

        rooms.put(code, room);
        return room;
    }

    public RoomState joinOrMatchOnline(String playerName, String preferredTeam, AuctionMode mode) {
        for (RoomState r : rooms.values()) {
            if (r.isOnlineMatchmaking() && r.getPhase() == RoomPhase.LOBBY && r.getMode() == mode) {
                long openTeams = r.getTeams().values().stream().filter(t -> !t.isHuman()).count();
                if (openTeams > 0) {
                    return r;
                }
            }
        }
        String code = generateCode();
        RoomState room = new RoomState();
        room.setCode(code);
        room.setSolo(false);
        room.setOnlineMatchmaking(true);
        room.setMode(mode);
        room.setTeams(auctionEngine.initTeams(mode, 15000));
        room.setPhase(RoomPhase.LOBBY);
        long waitSec = mode == AuctionMode.MEGA ? 90_000L : 30_000L;
        room.setPhaseEndsAtMs(System.currentTimeMillis() + waitSec);

        String validTeam = room.getTeams().containsKey(preferredTeam) ? preferredTeam : "RCB";
        Participant p = new Participant(UUID.randomUUID().toString(), sanitizeName(playerName), validTeam, true);
        room.getParticipants().put(p.getId(), p);
        room.getTeams().get(validTeam).setHumanParticipantId(p.getId());
        room.addEvent("PHASE", validTeam, null, 0, p.getName() + " entered online matchmaking (" + validTeam + ")");
        rooms.put(code, room);
        return room;
    }

    public synchronized Participant joinRoom(RoomState room, String participantId, String name, String requestedTeam) {
        synchronized (room) {
            if (participantId != null && room.getParticipants().containsKey(participantId)) {
                Participant existing = room.getParticipants().get(participantId);
                existing.setConnected(true);
                existing.setLastSeenMs(System.currentTimeMillis());
                if (requestedTeam != null && room.getTeams().containsKey(requestedTeam)) {
                    switchParticipantTeam(room, existing, requestedTeam);
                }
                broadcast(room);
                return existing;
            }

            // Rejoin by exact name if disconnected
            String cleanName = sanitizeName(name);
            for (Participant p : room.getParticipants().values()) {
                if (!p.isConnected() && p.getName().equalsIgnoreCase(cleanName) && !"bot-host".equals(p.getId())) {
                    p.setConnected(true);
                    p.setLastSeenMs(System.currentTimeMillis());
                    broadcast(room);
                    return p;
                }
            }

            // Pick requested team if free, else first free team
            String assignedTeam = null;
            if (requestedTeam != null && room.getTeams().containsKey(requestedTeam)) {
                TeamState ts = room.getTeams().get(requestedTeam);
                if (!ts.isHuman() || "bot-host".equals(ts.getHumanParticipantId())) {
                    assignedTeam = requestedTeam;
                }
            }
            if (assignedTeam == null) {
                for (TeamState ts : room.getTeams().values()) {
                    if (!ts.isHuman() || "bot-host".equals(ts.getHumanParticipantId())) {
                        assignedTeam = ts.getCode();
                        break;
                    }
                }
            }
            if (assignedTeam == null) return null;

            // Replace placeholder host if present
            boolean becomeHost = room.getParticipants().isEmpty()
                    || room.getParticipants().values().stream().allMatch(p -> "bot-host".equals(p.getId()));
            if (becomeHost) {
                room.getParticipants().remove("bot-host");
                for (TeamState ts : room.getTeams().values()) {
                    if ("bot-host".equals(ts.getHumanParticipantId())) ts.setHumanParticipantId(null);
                }
            }

            Participant p = new Participant(UUID.randomUUID().toString(), cleanName, assignedTeam, becomeHost);
            room.getParticipants().put(p.getId(), p);
            room.getTeams().get(assignedTeam).setHumanParticipantId(p.getId());
            teamPickCounts.merge(assignedTeam, 1, Integer::sum);
            room.addEvent("PHASE", assignedTeam, null, 0, p.getName() + " took over " + assignedTeam);
            broadcast(room);
            return p;
        }
    }

    private void switchParticipantTeam(RoomState room, Participant p, String newTeamCode) {
        TeamState target = room.getTeams().get(newTeamCode);
        if (target == null) return;
        if (target.isHuman() && !target.getHumanParticipantId().equals(p.getId()) && !"bot-host".equals(target.getHumanParticipantId())) {
            return;
        }
        TeamState old = room.getTeams().get(p.getTeamCode());
        if (old != null && p.getId().equals(old.getHumanParticipantId())) {
            old.setHumanParticipantId(null);
        }
        target.setHumanParticipantId(p.getId());
        p.setTeamCode(newTeamCode);
    }

    public void startFromLobby(RoomState room) {
        synchronized (room) {
            if (room.getPhase() != RoomPhase.LOBBY) return;
            room.getParticipants().remove("bot-host");
            for (TeamState ts : room.getTeams().values()) {
                if ("bot-host".equals(ts.getHumanParticipantId())) ts.setHumanParticipantId(null);
            }
            if (room.getMode() == AuctionMode.MEGA) {
                room.setPhase(RoomPhase.RETAIN);
                auctionEngine.autoRetainForBots(room);
                room.addEvent("PHASE", null, null, 0, "Retention phase started!");
            } else if (room.isTradeEnabled()) {
                room.setPhase(RoomPhase.TRADE);
                room.setPhaseEndsAtMs(System.currentTimeMillis() + room.getTradeMinutes() * 60_000L);
                room.addEvent("PHASE", null, null, 0, "Trade window opened!");
            } else {
                startAuctionPlay(room);
            }
            broadcast(room);
        }
    }

    public void startAuctionPlay(RoomState room) {
        synchronized (room) {
            auctionEngine.buildAuctionLots(room);
            room.setPhase(RoomPhase.PLAY);
            advanceToNextLot(room);
            room.addEvent("PHASE", null, null, 0, "The Auction Hall is open! Lot 1 coming up.");
            broadcast(room);
        }
    }

    private void advanceToNextLot(RoomState room) {
        int nextIdx = room.getCurrentLotIndex() + 1;
        if (nextIdx >= room.getLots().size()) {
            finishOrPromptUnsold(room);
            return;
        }

        // Check accelerated prompt after Set 12 (set index 12)
        if (!room.isAcceleratedPrompted() && nextIdx > 0) {
            AuctionLot prevLot = room.getLots().get(nextIdx - 1);
            AuctionLot nextLot = room.getLots().get(nextIdx);
            int prevSetIdx = seed.getSets().indexOf(prevLot.getSetCode());
            int nextSetIdx = seed.getSets().indexOf(nextLot.getSetCode());
            if (prevSetIdx >= 11 && nextSetIdx >= 12) {
                room.setAcceleratedPrompted(true);
                room.setPhase(RoomPhase.ACCELERATED_PICK);
                room.setPhaseEndsAtMs(System.currentTimeMillis() + 75_000L);
                room.addEvent("PHASE", null, null, 0, "Set 12 complete! Choose Accelerated or Full auction.");
                return;
            }
        }

        room.setCurrentLotIndex(nextIdx);
        AuctionLot lot = room.getLots().get(nextIdx);
        auctionEngine.prepareLotForAuction(room, lot);
        PlayerTemplate p = seed.getPlayer(lot.getPlayerId());
        room.addEvent("LOT", null, p.getId(), p.getBasePrice(),
                "On the block: " + p.getName() + " (" + p.getRole() + ", Base " + SeedDataService.formatMoney(p.getBasePrice()) + ")");
    }

    private void finishOrPromptUnsold(RoomState room) {
        auctionEngine.autoFillShortSquads(room);
        room.setPhase(RoomPhase.DONE);
        room.setStage(AuctionStage.REST);
        room.addEvent("DONE", null, null, 0, "Auction complete! All squads finalized.");
        recordCompletedGameStats(room);
    }

    public void runUnsoldRound(RoomState room) {
        synchronized (room) {
            if (room.getUnsoldLots().isEmpty()) return;
            List<AuctionLot> reAuction = new ArrayList<>();
            int idx = room.getLots().size();
            for (AuctionLot u : room.getUnsoldLots()) {
                AuctionLot fresh = new AuctionLot(idx++, u.getPlayerId(), "UNSOLD");
                fresh.setRtmTeamCode(u.getRtmTeamCode());
                reAuction.add(fresh);
            }
            room.getLots().addAll(reAuction);
            room.getUnsoldLots().clear();
            room.setFinalUnsoldRound(true);
            room.setPhase(RoomPhase.PLAY);
            advanceToNextLot(room);
            room.addEvent("PHASE", null, null, 0, "Final Unsold Round begins!");
            broadcast(room);
        }
    }

    public void skipCurrentPlayer(RoomState room, String participantId) {
        synchronized (room) {
            if (room.getPhase() != RoomPhase.PLAY) return;
            AuctionLot lot = room.getCurrentLot();
            if (lot == null) return;
            Participant actor = room.getParticipants().get(participantId);
            if (actor != null && !actor.isHost() && !room.isSolo()) return;

            if (room.getHighestBidderTeam() != null) {
                auctionEngine.finalizeSale(room, room.getHighestBidderTeam(), room.getCurrentBid(), false);
            } else {
                // Random eligible bot signs or goes unsold
                PlayerTemplate p = seed.getPlayer(lot.getPlayerId());
                List<TeamState> eligibleBots = new ArrayList<>();
                for (TeamState t : room.getTeams().values()) {
                    if (!t.isHuman() && auctionEngine.validateBid(room, t, p, p.getBasePrice()) == null
                            && auctionEngine.computeBotValuation(room, t, p) >= p.getBasePrice()) {
                        eligibleBots.add(t);
                    }
                }
                if (!eligibleBots.isEmpty()) {
                    TeamState chosen = eligibleBots.get(random.nextInt(eligibleBots.size()));
                    auctionEngine.finalizeSale(room, chosen.getCode(), p.getBasePrice(), false);
                } else {
                    auctionEngine.markUnsold(room);
                }
            }
            broadcast(room);
        }
    }

    public void skipCurrentSet(RoomState room, String participantId) {
        synchronized (room) {
            if (room.getPhase() != RoomPhase.PLAY) return;
            AuctionLot cur = room.getCurrentLot();
            if (cur == null) return;
            String targetSet = cur.getSetCode();
            while (room.getPhase() == RoomPhase.PLAY && room.getCurrentLot() != null
                    && targetSet.equals(room.getCurrentLot().getSetCode())) {
                AuctionLot lot = room.getCurrentLot();
                PlayerTemplate p = seed.getPlayer(lot.getPlayerId());
                // Find highest bot bidder
                TeamState bestBot = null;
                int bestMax = 0;
                int secondMax = p.getBasePrice();
                for (TeamState t : room.getTeams().values()) {
                    if (t.isHuman()) continue;
                    if (auctionEngine.validateBid(room, t, p, p.getBasePrice()) != null) continue;
                    int val = auctionEngine.computeBotValuation(room, t, p);
                    if (val > bestMax) {
                        secondMax = Math.max(p.getBasePrice(), bestMax);
                        bestMax = val;
                        bestBot = t;
                    } else if (val > secondMax) {
                        secondMax = val;
                    }
                }
                if (bestBot != null && bestMax >= p.getBasePrice()) {
                    int price = Math.min(bestMax, Math.max(p.getBasePrice(), secondMax));
                    auctionEngine.finalizeSale(room, bestBot.getCode(), price, false);
                } else {
                    auctionEngine.markUnsold(room);
                }
                advanceToNextLot(room);
            }
            broadcast(room);
        }
    }

    public void resolveRtm(RoomState room, String teamCode, boolean useRtm) {
        synchronized (room) {
            if (room.getStage() != AuctionStage.RTM_WAIT) return;
            AuctionLot lot = room.getCurrentLot();
            if (lot == null || !teamCode.equals(lot.getRtmTeamCode())) return;
            if (useRtm) {
                auctionEngine.finalizeSale(room, teamCode, room.getCurrentBid(), true);
            } else {
                auctionEngine.finalizeSale(room, room.getHighestBidderTeam(), room.getCurrentBid(), false);
            }
            broadcast(room);
        }
    }

    @Scheduled(fixedDelay = 200)
    public void tickRooms() {
        long now = System.currentTimeMillis();
        for (RoomState room : rooms.values()) {
            synchronized (room) {
                if (room.isPaused()) continue;
                boolean changed = false;

                if (room.getPhase() == RoomPhase.LOBBY && room.isOnlineMatchmaking() && now >= room.getPhaseEndsAtMs()) {
                    startFromLobby(room);
                    continue;
                }

                if (room.getPhase() == RoomPhase.TRADE) {
                    boolean allReady = room.getTeams().values().stream().filter(TeamState::isHuman).allMatch(TeamState::isTradeReady);
                    if (allReady || (room.getPhaseEndsAtMs() > 0 && now >= room.getPhaseEndsAtMs())) {
                        startAuctionPlay(room);
                        continue;
                    }
                }

                if (room.getPhase() == RoomPhase.ACCELERATED_PICK && !room.isSolo()
                        && room.getPhaseEndsAtMs() > 0 && now >= room.getPhaseEndsAtMs()) {
                    auctionEngine.buildAcceleratedLots(room, false);
                    advanceToNextLot(room);
                    broadcast(room);
                    continue;
                }

                if (room.getPhase() == RoomPhase.PLAY) {
                    if (auctionEngine.processBotBids(room, now)) {
                        changed = true;
                    }
                    if (now >= room.getStageDeadlineMs()) {
                        changed = advanceAuctionStage(room, now);
                    }
                }

                if (changed) {
                    broadcast(room);
                }
            }
        }
    }

    private boolean advanceAuctionStage(RoomState room, long now) {
        long callStep = auctionEngine.scaledMs(2000L, room.getSpeed());
        switch (room.getStage()) {
            case BIDDING -> {
                room.setStage(AuctionStage.CALL_1);
                room.setStageDeadlineMs(now + callStep);
                room.addEvent("CALL", room.getHighestBidderTeam(), null, room.getCurrentBid(), "Going once!");
                return true;
            }
            case CALL_1 -> {
                room.setStage(AuctionStage.CALL_2);
                room.setStageDeadlineMs(now + callStep);
                room.addEvent("CALL", room.getHighestBidderTeam(), null, room.getCurrentBid(), "Going twice!");
                return true;
            }
            case CALL_2 -> {
                room.setStage(AuctionStage.FINAL_CALL);
                room.setStageDeadlineMs(now + callStep);
                room.addEvent("CALL", room.getHighestBidderTeam(), null, room.getCurrentBid(), "Final call!");
                return true;
            }
            case FINAL_CALL -> {
                if (room.getHighestBidderTeam() == null) {
                    auctionEngine.markUnsold(room);
                    return true;
                }
                AuctionLot lot = room.getCurrentLot();
                String rtmTeamCode = lot != null ? lot.getRtmTeamCode() : null;
                if (rtmTeamCode != null && !rtmTeamCode.equals(room.getHighestBidderTeam())) {
                    TeamState rtmTeam = room.getTeams().get(rtmTeamCode);
                    PlayerTemplate p = seed.getPlayer(lot.getPlayerId());
                    if (rtmTeam != null && rtmTeam.getRtmCards() > 0
                            && auctionEngine.validateBid(room, rtmTeam, p, room.getCurrentBid()) == null) {
                        if (rtmTeam.isHuman()) {
                            room.setStage(AuctionStage.RTM_WAIT);
                            room.setStageDeadlineMs(now + 10_000L);
                            room.addEvent("CALL", rtmTeamCode, p.getId(), room.getCurrentBid(),
                                    rtmTeamCode + " can use Right-to-Match at " + SeedDataService.formatMoney(room.getCurrentBid()) + "!");
                            return true;
                        } else {
                            int val = auctionEngine.computeBotValuation(room, rtmTeam, p);
                            boolean use = val >= room.getCurrentBid();
                            auctionEngine.finalizeSale(room, use ? rtmTeamCode : room.getHighestBidderTeam(), room.getCurrentBid(), use);
                            return true;
                        }
                    }
                }
                auctionEngine.finalizeSale(room, room.getHighestBidderTeam(), room.getCurrentBid(), false);
                return true;
            }
            case RTM_WAIT -> {
                auctionEngine.finalizeSale(room, room.getHighestBidderTeam(), room.getCurrentBid(), false);
                return true;
            }
            case SOLD, UNSOLD, REST -> {
                advanceToNextLot(room);
                return true;
            }
        }
        return false;
    }

    public SseEmitter subscribe(String code) {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.computeIfAbsent(code, k -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> removeEmitter(code, emitter));
        emitter.onTimeout(() -> removeEmitter(code, emitter));
        emitter.onError(e -> removeEmitter(code, emitter));

        RoomState room = getRoom(code);
        if (room != null) {
            try {
                emitter.send(SseEmitter.event().name("state").data(buildRoomSnapshot(room)));
            } catch (IOException e) {
                removeEmitter(code, emitter);
            }
        }
        return emitter;
    }

    private void removeEmitter(String code, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(code);
        if (list != null) list.remove(emitter);
    }

    public void broadcast(RoomState room) {
        List<SseEmitter> list = emitters.get(room.getCode());
        if (list == null || list.isEmpty()) return;
        Map<String, Object> snapshot = buildRoomSnapshot(room);
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name("state").data(snapshot));
            } catch (IOException e) {
                removeEmitter(room.getCode(), emitter);
            }
        }
    }

    public Map<String, Object> buildRoomSnapshot(RoomState room) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", room.getCode());
        map.put("solo", room.isSolo());
        map.put("onlineMatchmaking", room.isOnlineMatchmaking());
        map.put("mode", room.getMode().name());
        map.put("phase", room.getPhase().name());
        map.put("difficulty", room.getDifficulty().name());
        map.put("aiBotsEnabled", room.isAiBotsEnabled());
        map.put("bidTimerSec", room.getBidTimerSec());
        map.put("restTimerSec", room.getRestTimerSec());
        map.put("speed", room.getSpeed());
        map.put("year", room.getYear());
        map.put("paused", room.isPaused());
        map.put("pauseReason", room.getPauseReason());
        map.put("phaseEndsAtMs", room.getPhaseEndsAtMs());
        map.put("serverNowMs", System.currentTimeMillis());

        map.put("currentLotIndex", room.getCurrentLotIndex());
        map.put("totalLots", room.getLots().size());
        map.put("unsoldCount", room.getUnsoldLots().size());
        map.put("acceleratedMode", room.isAcceleratedMode());
        map.put("finalUnsoldRound", room.isFinalUnsoldRound());

        map.put("stage", room.getStage().name());
        map.put("currentBid", room.getCurrentBid());
        map.put("highestBidderTeam", room.getHighestBidderTeam());
        map.put("lastOutbidTeam", room.getLastOutbidTeam());
        map.put("stageDeadlineMs", room.getStageDeadlineMs());

        AuctionLot curLot = room.getCurrentLot();
        if (curLot != null) {
            PlayerTemplate p = seed.getPlayer(curLot.getPlayerId());
            Map<String, Object> lotMap = new LinkedHashMap<>();
            lotMap.put("index", curLot.getIndex());
            lotMap.put("setCode", curLot.getSetCode());
            lotMap.put("rtmTeamCode", curLot.getRtmTeamCode());
            lotMap.put("nominatedBy", curLot.getNominatedBy());
            lotMap.put("status", curLot.getStatus());
            lotMap.put("soldToTeam", curLot.getSoldToTeam());
            lotMap.put("soldPrice", curLot.getSoldPrice());
            lotMap.put("player", p);
            lotMap.put("nextBidAmount", auctionEngine.nextBidAmount(room.getCurrentBid(), p.getBasePrice(), room.getHighestBidderTeam()));
            map.put("currentLot", lotMap);
        }

        // Top sale record
        if (room.getHighestSalePlayerId() != null) {
            PlayerTemplate topP = seed.getPlayer(room.getHighestSalePlayerId());
            map.put("topSale", Map.of(
                    "playerName", topP != null ? topP.getName() : room.getHighestSalePlayerId(),
                    "teamCode", room.getHighestSaleTeam(),
                    "price", room.getHighestSalePrice()
            ));
        }

        // Teams summary
        List<Map<String, Object>> teamList = new ArrayList<>();
        for (TeamState t : room.getTeams().values()) {
            Map<String, Object> tm = new LinkedHashMap<>();
            tm.put("code", t.getCode());
            tm.put("name", t.getName());
            tm.put("city", t.getCity());
            tm.put("c1", t.getC1());
            tm.put("c2", t.getC2());
            tm.put("captainId", t.getCaptainId());
            tm.put("purse", t.getPurse());
            tm.put("rtmCards", t.getRtmCards());
            tm.put("human", t.isHuman());
            tm.put("humanParticipantId", t.getHumanParticipantId());
            tm.put("passed", t.isPassed());
            tm.put("squadCount", t.getSquad().size());
            tm.put("overseasCount", seed.countOverseas(t));
            tm.put("tradesUsed", t.getTradesUsed());
            tm.put("retentionDone", t.isRetentionDone());
            tm.put("tradeReady", t.isTradeReady());
            tm.put("squad", t.getSquad());
            tm.put("playingXi", t.getPlayingXi());
            tm.put("impactPlayerId", t.getImpactPlayerId());
            teamList.add(tm);
        }
        map.put("teams", teamList);
        map.put("participants", new ArrayList<>(room.getParticipants().values()));
        map.put("trades", room.getTrades());
        map.put("events", room.getEvents());
        if (room.getSeason() != null) {
            map.put("seasonSummary", Map.of(
                    "year", room.getSeason().getYear(),
                    "phase", room.getSeason().getPhase(),
                    "currentRound", room.getSeason().getCurrentRound(),
                    "champion", room.getSeason().getChampion() != null ? room.getSeason().getChampion() : ""
            ));
        }
        return map;
    }

    private void recordCompletedGameStats(RoomState room) {
        gamesFinished.incrementAndGet();
        for (AuctionLot lot : room.getLots()) {
            if ("SOLD".equals(lot.getStatus())) {
                playerSalePrices.computeIfAbsent(lot.getPlayerId(), k -> new CopyOnWriteArrayList<>()).add(lot.getSoldPrice());
            }
        }
    }

    @Scheduled(fixedDelay = 15000)
    public void sendSseKeepAlivesAndCleanup() {
        for (Map.Entry<String, List<SseEmitter>> entry : emitters.entrySet()) {
            String code = entry.getKey();
            for (SseEmitter emitter : entry.getValue()) {
                try {
                    emitter.send(SseEmitter.event().name("ping").data("ok"));
                } catch (IOException e) {
                    removeEmitter(code, emitter);
                }
            }
        }
        long cutoff = System.currentTimeMillis() - 6 * 3600_000L;
        rooms.entrySet().removeIf(e -> !"PNBSE".equals(e.getKey()) && !"WELCOME".equals(e.getKey())
                && e.getValue().getCreatedAtMs() < cutoff
                && (emitters.get(e.getKey()) == null || emitters.get(e.getKey()).isEmpty()));
    }

    public int getActiveRoomCount() {
        return rooms.size();
    }

    public Map<String, Object> getGlobalStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("games", gamesFinished.get());
        String topTeam = teamPickCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse("CSK");
        stats.put("mostPickedTeam", topTeam);

        List<Map<String, Object>> topPlayers = new ArrayList<>();
        playerSalePrices.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .limit(5)
                .forEach(e -> {
                    int avg = (int) Math.round(e.getValue().stream().mapToInt(Integer::intValue).average().orElse(0));
                    PlayerTemplate p = seed.getPlayer(e.getKey());
                    topPlayers.add(Map.of(
                            "id", e.getKey(),
                            "name", p != null ? p.getName() : e.getKey(),
                            "count", e.getValue().size(),
                            "avgPrice", avg
                    ));
                });
        stats.put("top", topPlayers);
        return stats;
    }

    private String generateCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(5);
            for (int i = 0; i < 5; i++) {
                sb.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
            }
            String code = sb.toString();
            if (!rooms.containsKey(code)) return code;
        }
        return "IPL" + (10 + random.nextInt(89));
    }

    private String sanitizeCustomCode(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String clean = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "");
        if (clean.length() < 3) return null;
        return clean.length() > 16 ? clean.substring(0, 16) : clean;
    }

    private String sanitizeName(String name) {
        if (name == null || name.isBlank()) return "Player";
        String trimmed = name.trim();
        return trimmed.length() > 24 ? trimmed.substring(0, 24) : trimmed;
    }
}

