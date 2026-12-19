package com.greatbidder.ipl.controller;

import com.greatbidder.ipl.model.*;
import com.greatbidder.ipl.model.SeasonModels.MatchFixture;
import com.greatbidder.ipl.model.SeasonModels.SeasonState;
import com.greatbidder.ipl.service.*;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final SeedDataService seed;
    private final RoomManager roomManager;
    private final AuctionEngine auctionEngine;
    private final SeasonEngine seasonEngine;

    public ApiController(SeedDataService seed, RoomManager roomManager,
                         AuctionEngine auctionEngine, SeasonEngine seasonEngine) {
        this.seed = seed;
        this.roomManager = roomManager;
        this.auctionEngine = auctionEngine;
        this.seasonEngine = seasonEngine;
    }

    @GetMapping("/seed")
    public Map<String, Object> getSeed() {
        return Map.of(
                "teams", seed.getAllTeamTemplates(),
                "sets", seed.getSets(),
                "players", seed.getAllPlayers()
        );
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "activeRooms", roomManager.getActiveRoomCount());
    }

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        return roomManager.getGlobalStats();
    }

    @PostMapping("/rooms/solo")
    public Map<String, Object> createSolo(@RequestBody Map<String, Object> body) {
        String team = String.valueOf(body.getOrDefault("team", "CSK")).toUpperCase();
        AuctionMode mode = "mega".equalsIgnoreCase(String.valueOf(body.getOrDefault("mode", "mini")))
                ? AuctionMode.MEGA : AuctionMode.MINI;
        Difficulty diff = parseDifficulty(body.get("difficulty"));
        boolean tradeFirst = Boolean.TRUE.equals(body.get("tradeFirst"));

        RoomState room = roomManager.createSoloRoom(team, mode, diff, tradeFirst);
        Participant p = room.getParticipants().values().iterator().next();
        return Map.of(
                "code", room.getCode(),
                "participantId", p.getId(),
                "teamCode", p.getTeamCode(),
                "phase", room.getPhase().name(),
                "state", roomManager.buildRoomSnapshot(room)
        );
    }

    @PostMapping("/rooms/friends")
    public Map<String, Object> createFriends(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "Host"));
        String team = String.valueOf(body.getOrDefault("team", "CSK")).toUpperCase();
        AuctionMode mode = "mega".equalsIgnoreCase(String.valueOf(body.getOrDefault("mode", "mini")))
                ? AuctionMode.MEGA : AuctionMode.MINI;
        Difficulty diff = parseDifficulty(body.get("difficulty"));
        int timer = toInt(body.get("bidTimerSec"), 5);
        boolean trade = body.get("tradeEnabled") == null || Boolean.TRUE.equals(body.get("tradeEnabled"));
        boolean aiBots = body.get("aiBotsEnabled") == null || Boolean.TRUE.equals(body.get("aiBotsEnabled"));
        int purse = toInt(body.get("megaPurseLakhs"), 15000);
        String customCode = body.get("customCode") != null ? String.valueOf(body.get("customCode")) : null;

        RoomState room = roomManager.createFriendsRoom(name, team, mode, diff, timer, trade, purse, aiBots, customCode);
        Participant host = room.getParticipants().values().iterator().next();
        return Map.of(
                "code", room.getCode(),
                "inviteLink", "/#join/" + room.getCode(),
                "participantId", host.getId(),
                "teamCode", host.getTeamCode(),
                "state", roomManager.buildRoomSnapshot(room)
        );
    }

    @PostMapping("/rooms/online")
    public Map<String, Object> joinOnline(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "Player"));
        String team = String.valueOf(body.getOrDefault("team", "RCB")).toUpperCase();
        AuctionMode mode = "mega".equalsIgnoreCase(String.valueOf(body.getOrDefault("mode", "mini")))
                ? AuctionMode.MEGA : AuctionMode.MINI;

        RoomState room = roomManager.joinOrMatchOnline(name, team, mode);
        Participant p = room.getParticipants().values().stream()
                .filter(x -> x.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (p == null) {
            p = roomManager.joinRoom(room, null, name, team);
        }
        return Map.of(
                "code", room.getCode(),
                "participantId", p != null ? p.getId() : "",
                "teamCode", p != null ? p.getTeamCode() : team,
                "state", roomManager.buildRoomSnapshot(room)
        );
    }

    @PostMapping("/rooms/{code}/join")
    public ResponseEntity<?> joinRoom(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.badRequest().body(Map.of("error", "Room " + code + " not found."));
        String participantId = body.get("participantId") != null ? String.valueOf(body.get("participantId")) : null;
        String name = String.valueOf(body.getOrDefault("name", "Player"));
        String team = body.get("team") != null ? String.valueOf(body.get("team")).toUpperCase() : null;

        Participant p = roomManager.joinRoom(room, participantId, name, team);
        if (p == null) return ResponseEntity.badRequest().body(Map.of("error", "All 10 teams are already taken."));
        return ResponseEntity.ok(Map.of(
                "code", room.getCode(),
                "participantId", p.getId(),
                "teamCode", p.getTeamCode(),
                "host", p.isHost(),
                "state", roomManager.buildRoomSnapshot(room)
        ));
    }

    @GetMapping("/rooms/{code}/state")
    public ResponseEntity<?> getRoomState(@PathVariable String code) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        synchronized (room) {
            return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
        }
    }

    @GetMapping("/rooms/{code}/invite")
    public ResponseEntity<?> getRoomInvite(@PathVariable String code) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        synchronized (room) {
            long openTeams = room.getTeams().values().stream()
                    .filter(t -> !t.isHuman() || "bot-host".equals(t.getHumanParticipantId()))
                    .count();
            return ResponseEntity.ok(Map.of(
                    "code", room.getCode(),
                    "hashInvite", "/#join/" + room.getCode(),
                    "pathInvite", "/join/" + room.getCode(),
                    "mode", room.getMode().name(),
                    "phase", room.getPhase().name(),
                    "openTeams", openTeams
            ));
        }
    }

    @GetMapping(value = "/rooms/{code}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamRoom(@PathVariable String code, jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        return roomManager.subscribe(code.toUpperCase());
    }

    @PostMapping("/rooms/{code}/start")
    public ResponseEntity<?> startRoom(@PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        roomManager.startFromLobby(room);
        return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
    }

    @PostMapping("/rooms/{code}/retain")
    public ResponseEntity<?> submitRetention(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.get("teamCode")).toUpperCase();
        @SuppressWarnings("unchecked")
        List<String> playerIds = (List<String>) body.getOrDefault("playerIds", List.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> rawCustom = (Map<String, Object>) body.getOrDefault("customOffers", Map.of());
        Map<String, Integer> customOffers = new HashMap<>();
        rawCustom.forEach((k, v) -> customOffers.put(k, toInt(v, 0)));

        synchronized (room) {
            TeamState team = room.getTeams().get(teamCode);
            if (team == null) return ResponseEntity.badRequest().body(Map.of("error", "Invalid team."));
            String err = auctionEngine.applyRetention(room, team, playerIds, customOffers);
            if (err != null) return ResponseEntity.badRequest().body(Map.of("error", err));

            boolean allDone = room.getTeams().values().stream().filter(TeamState::isHuman).allMatch(TeamState::isRetentionDone);
            if (allDone) {
                if (room.isTradeEnabled()) {
                    room.setPhase(RoomPhase.TRADE);
                    room.setPhaseEndsAtMs(System.currentTimeMillis() + room.getTradeMinutes() * 60_000L);
                    room.addEvent("PHASE", null, null, 0, "All retentions locked! Trade window is open.");
                    roomManager.broadcast(room);
                } else {
                    roomManager.startAuctionPlay(room);
                }
            } else {
                roomManager.broadcast(room);
            }
            return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
        }
    }

    @PostMapping("/rooms/{code}/trade")
    public ResponseEntity<?> sendTrade(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String fromTeam = String.valueOf(body.get("fromTeam")).toUpperCase();
        String toTeam = String.valueOf(body.get("toTeam")).toUpperCase();
        @SuppressWarnings("unchecked")
        List<String> offerIds = (List<String>) body.getOrDefault("offerPlayerIds", List.of());
        @SuppressWarnings("unchecked")
        List<String> askIds = (List<String>) body.getOrDefault("askPlayerIds", List.of());
        int cash = toInt(body.get("cashLakhs"), 0);

        synchronized (room) {
            TradeOffer result = auctionEngine.evaluateAndProcessTrade(room, fromTeam, toTeam, offerIds, askIds, cash);
            roomManager.broadcast(room);
            return ResponseEntity.ok(Map.of("trade", result, "state", roomManager.buildRoomSnapshot(room)));
        }
    }

    @PostMapping("/rooms/{code}/trade/{tradeId}/respond")
    public ResponseEntity<?> respondTrade(@PathVariable String code, @PathVariable String tradeId,
                                          @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.get("teamCode")).toUpperCase();
        boolean accept = Boolean.TRUE.equals(body.get("accept"));
        synchronized (room) {
            String err = auctionEngine.respondToTrade(room, tradeId, teamCode, accept);
            if (err != null) return ResponseEntity.badRequest().body(Map.of("error", err));
            roomManager.broadcast(room);
            return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
        }
    }

    @PostMapping("/rooms/{code}/trade/ready")
    public ResponseEntity<?> tradeReady(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.get("teamCode")).toUpperCase();
        boolean forceStart = Boolean.TRUE.equals(body.get("forceStart"));
        synchronized (room) {
            TeamState t = room.getTeams().get(teamCode);
            if (t != null) t.setTradeReady(true);
            boolean allReady = room.getTeams().values().stream().filter(TeamState::isHuman).allMatch(TeamState::isTradeReady);
            if (allReady || forceStart) {
                roomManager.startAuctionPlay(room);
            } else {
                roomManager.broadcast(room);
            }
            return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
        }
    }

    @PostMapping("/rooms/{code}/bid")
    public ResponseEntity<?> bid(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.get("teamCode")).toUpperCase();
        synchronized (room) {
            String err = auctionEngine.placeBid(room, teamCode);
            if (err != null) return ResponseEntity.badRequest().body(Map.of("error", err));
            roomManager.broadcast(room);
            return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
        }
    }

    @PostMapping("/rooms/{code}/pass")
    public ResponseEntity<?> pass(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.get("teamCode")).toUpperCase();
        synchronized (room) {
            TeamState t = room.getTeams().get(teamCode);
            if (t != null) {
                t.setPassed(true);
                room.addEvent("PASS", teamCode, null, 0, teamCode + " passed");
                roomManager.broadcast(room);
            }
            return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
        }
    }

    @PostMapping("/rooms/{code}/rtm")
    public ResponseEntity<?> rtm(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.get("teamCode")).toUpperCase();
        boolean useRtm = Boolean.TRUE.equals(body.get("use"));
        roomManager.resolveRtm(room, teamCode, useRtm);
        return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
    }

    @PostMapping("/rooms/{code}/accelerated")
    public ResponseEntity<?> accelerated(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.get("teamCode")).toUpperCase();
        boolean full = Boolean.TRUE.equals(body.get("full"));
        @SuppressWarnings("unchecked")
        List<String> picks = (List<String>) body.getOrDefault("picks", List.of());

        synchronized (room) {
            TeamState t = room.getTeams().get(teamCode);
            if (t != null) t.setAcceleratedPicks(picks.subList(0, Math.min(25, picks.size())));
            auctionEngine.buildAcceleratedLots(room, full);
            // Advance immediately to next lot
            room.setStage(AuctionStage.REST);
            room.setStageDeadlineMs(System.currentTimeMillis());
            roomManager.broadcast(room);
            return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
        }
    }

    @PostMapping("/rooms/{code}/unsold-round")
    public ResponseEntity<?> unsoldRound(@PathVariable String code) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        roomManager.runUnsoldRound(room);
        return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
    }

    @PostMapping("/rooms/{code}/skip-player")
    public ResponseEntity<?> skipPlayer(@PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String pid = body != null ? String.valueOf(body.getOrDefault("participantId", "")) : "";
        roomManager.skipCurrentPlayer(room, pid);
        return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
    }

    @PostMapping("/rooms/{code}/skip-set")
    public ResponseEntity<?> skipSet(@PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String pid = body != null ? String.valueOf(body.getOrDefault("participantId", "")) : "";
        roomManager.skipCurrentSet(room, pid);
        return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
    }

    @PostMapping("/rooms/{code}/settings")
    public ResponseEntity<?> updateSettings(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        synchronized (room) {
            if (body.containsKey("speed")) {
                double sp = Double.parseDouble(String.valueOf(body.get("speed")));
                room.setSpeed(Math.max(0.5, Math.min(3.0, sp)));
            }
            if (body.containsKey("bidTimerSec")) {
                room.setBidTimerSec(Math.max(3, Math.min(12, toInt(body.get("bidTimerSec"), 5))));
            }
            if (body.containsKey("restTimerSec")) {
                room.setRestTimerSec(Math.max(2, Math.min(10, toInt(body.get("restTimerSec"), 6))));
            }
            if (body.containsKey("difficulty")) {
                room.setDifficulty(parseDifficulty(body.get("difficulty")));
            }
            if (body.containsKey("aiBotsEnabled")) {
                room.setAiBotsEnabled(Boolean.TRUE.equals(body.get("aiBotsEnabled")));
            }
            if (body.containsKey("paused")) {
                room.setPaused(Boolean.TRUE.equals(body.get("paused")));
                room.setPauseReason(room.isPaused() ? "Paused by host" : null);
            }
            roomManager.broadcast(room);
            return ResponseEntity.ok(roomManager.buildRoomSnapshot(room));
        }
    }

    @PostMapping("/rooms/{code}/chat")
    public ResponseEntity<?> chat(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.getOrDefault("teamCode", "")).toUpperCase();
        String msg = String.valueOf(body.getOrDefault("message", "")).trim();
        if (!msg.isEmpty()) {
            synchronized (room) {
                room.addEvent("CHAT", teamCode, null, 0, msg.length() > 140 ? msg.substring(0, 140) : msg);
                roomManager.broadcast(room);
            }
        }
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // --- Season & League Endpoints ---

    @PostMapping("/rooms/{code}/season/start")
    public ResponseEntity<?> startSeason(@PathVariable String code) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        synchronized (room) {
            if (room.getSeason() == null) {
                seasonEngine.startSeason(room);
                roomManager.broadcast(room);
            }
            return ResponseEntity.ok(buildSeasonPayload(room));
        }
    }

    @GetMapping("/rooms/{code}/season")
    public ResponseEntity<?> getSeason(@PathVariable String code) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        synchronized (room) {
            if (room.getSeason() == null) {
                seasonEngine.startSeason(room);
            }
            return ResponseEntity.ok(buildSeasonPayload(room));
        }
    }

    @PostMapping("/rooms/{code}/season/xi")
    public ResponseEntity<?> saveXi(@PathVariable String code, @RequestBody Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String teamCode = String.valueOf(body.get("teamCode")).toUpperCase();
        @SuppressWarnings("unchecked")
        List<String> xi = (List<String>) body.getOrDefault("xi", List.of());
        String impact = body.get("impactPlayerId") != null ? String.valueOf(body.get("impactPlayerId")) : null;

        synchronized (room) {
            TeamState team = room.getTeams().get(teamCode);
            if (team == null) return ResponseEntity.badRequest().body(Map.of("error", "Invalid team."));
            String err = seasonEngine.savePlayingXi(team, xi, impact);
            if (err != null) return ResponseEntity.badRequest().body(Map.of("error", err));
            return ResponseEntity.ok(buildSeasonPayload(room));
        }
    }

    @PostMapping("/rooms/{code}/season/play-round")
    public ResponseEntity<?> playRound(@PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        String tactic = body != null ? String.valueOf(body.getOrDefault("tactic", "BALANCED")).toUpperCase() : "BALANCED";
        synchronized (room) {
            if (room.getSeason() == null) seasonEngine.startSeason(room);
            List<MatchFixture> played = seasonEngine.playNextRound(room, tactic);
            Map<String, Object> res = buildSeasonPayload(room);
            res.put("lastPlayed", played);
            roomManager.broadcast(room);
            return ResponseEntity.ok(res);
        }
    }

    @PostMapping("/rooms/{code}/season/sim-all")
    public ResponseEntity<?> simAll(@PathVariable String code) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        synchronized (room) {
            if (room.getSeason() == null) seasonEngine.startSeason(room);
            seasonEngine.simWholeSeason(room);
            roomManager.broadcast(room);
            return ResponseEntity.ok(buildSeasonPayload(room));
        }
    }

    @PostMapping("/rooms/{code}/season/next-year")
    public ResponseEntity<?> nextYear(@PathVariable String code) {
        RoomState room = roomManager.getRoom(code);
        if (room == null) return ResponseEntity.notFound().build();
        synchronized (room) {
            room.setYear(room.getYear() + 1);
            room.setSeason(null);
            SeasonState next = seasonEngine.startSeason(room);
            room.setSeason(next);
            return ResponseEntity.ok(buildSeasonPayload(room));
        }
    }

    private Map<String, Object> buildSeasonPayload(RoomState room) {
        SeasonState s = room.getSeason();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("year", s.getYear());
        map.put("phase", s.getPhase());
        map.put("currentRound", s.getCurrentRound());
        map.put("champion", s.getChampion());
        map.put("standings", seasonEngine.sortedStandings(s));
        map.put("fixtures", s.getFixtures());

        List<SeasonModels.PlayerStat> topRunners = new ArrayList<>(s.getPlayerStats().values());
        topRunners.sort((a, b) -> Integer.compare(b.getRuns(), a.getRuns()));
        List<SeasonModels.PlayerStat> topBowlers = new ArrayList<>(s.getPlayerStats().values());
        topBowlers.sort((a, b) -> Integer.compare(b.getWickets(), a.getWickets()));

        map.put("orangeCap", topRunners.stream().limit(8).toList());
        map.put("purpleCap", topBowlers.stream().limit(8).toList());
        map.put("teams", roomManager.buildRoomSnapshot(room).get("teams"));
        return map;
    }

    private Difficulty parseDifficulty(Object val) {
        if (val == null) return Difficulty.NORMAL;
        try {
            return Difficulty.valueOf(String.valueOf(val).toUpperCase());
        } catch (IllegalArgumentException e) {
            return Difficulty.NORMAL;
        }
    }

    private int toInt(Object val, int fallback) {
        if (val == null) return fallback;
        try {
            return Integer.parseInt(String.valueOf(val));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}

