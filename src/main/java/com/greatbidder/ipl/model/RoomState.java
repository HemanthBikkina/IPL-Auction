package com.greatbidder.ipl.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public class RoomState {
    private String code;
    private boolean solo;
    private boolean onlineMatchmaking;
    private AuctionMode mode = AuctionMode.MINI;
    private RoomPhase phase = RoomPhase.LOBBY;
    private Difficulty difficulty = Difficulty.NORMAL;
    private int megaPurseLakhs = 15000;
    private int bidTimerSec = 5;
    private int restTimerSec = 6;
    private int tradeMinutes = 3;
    private boolean tradeEnabled = true;
    private boolean aiBotsEnabled = true;
    private double speed = 1.0;
    private int year = 2027;
    private boolean paused;
    private String pauseReason;
    private long createdAtMs = System.currentTimeMillis();
    private long phaseEndsAtMs;

    private Map<String, TeamState> teams = new LinkedHashMap<>();
    private Map<String, Participant> participants = new LinkedHashMap<>();
    private List<AuctionLot> lots = new ArrayList<>();
    private List<AuctionLot> unsoldLots = new ArrayList<>();
    private int currentLotIndex = -1;
    private boolean acceleratedPrompted;
    private boolean acceleratedMode;
    private boolean finalUnsoldRound;

    // Live lot state
    private AuctionStage stage = AuctionStage.REST;
    private int currentBid;
    private String highestBidderTeam;
    private String lastOutbidTeam;
    private long stageDeadlineMs;
    private int highestSalePrice;
    private String highestSalePlayerId;
    private String highestSaleTeam;

    private List<TradeOffer> trades = new ArrayList<>();
    private List<BidEvent> events = new ArrayList<>();
    private transient AtomicLong eventSeq = new AtomicLong(0);

    private SeasonModels.SeasonState season;

    public synchronized long nextEventSeq() {
        return eventSeq.incrementAndGet();
    }

    public void addEvent(String type, String teamCode, String playerId, int amount, String text) {
        events.add(new BidEvent(nextEventSeq(), type, teamCode, playerId, amount, text));
        if (events.size() > 80) {
            events.remove(0);
        }
    }

    public AuctionLot getCurrentLot() {
        if (currentLotIndex >= 0 && currentLotIndex < lots.size()) {
            return lots.get(currentLotIndex);
        }
        return null;
    }

    // Getters & Setters
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public boolean isSolo() { return solo; }
    public void setSolo(boolean solo) { this.solo = solo; }
    public boolean isOnlineMatchmaking() { return onlineMatchmaking; }
    public void setOnlineMatchmaking(boolean onlineMatchmaking) { this.onlineMatchmaking = onlineMatchmaking; }
    public AuctionMode getMode() { return mode; }
    public void setMode(AuctionMode mode) { this.mode = mode; }
    public RoomPhase getPhase() { return phase; }
    public void setPhase(RoomPhase phase) { this.phase = phase; }
    public Difficulty getDifficulty() { return difficulty; }
    public void setDifficulty(Difficulty difficulty) { this.difficulty = difficulty; }
    public int getMegaPurseLakhs() { return megaPurseLakhs; }
    public void setMegaPurseLakhs(int megaPurseLakhs) { this.megaPurseLakhs = megaPurseLakhs; }
    public int getBidTimerSec() { return bidTimerSec; }
    public void setBidTimerSec(int bidTimerSec) { this.bidTimerSec = bidTimerSec; }
    public int getRestTimerSec() { return restTimerSec; }
    public void setRestTimerSec(int restTimerSec) { this.restTimerSec = restTimerSec; }
    public int getTradeMinutes() { return tradeMinutes; }
    public void setTradeMinutes(int tradeMinutes) { this.tradeMinutes = tradeMinutes; }
    public boolean isTradeEnabled() { return tradeEnabled; }
    public void setTradeEnabled(boolean tradeEnabled) { this.tradeEnabled = tradeEnabled; }
    public boolean isAiBotsEnabled() { return aiBotsEnabled; }
    public void setAiBotsEnabled(boolean aiBotsEnabled) { this.aiBotsEnabled = aiBotsEnabled; }
    public double getSpeed() { return speed; }
    public void setSpeed(double speed) { this.speed = speed; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public boolean isPaused() { return paused; }
    public void setPaused(boolean paused) { this.paused = paused; }
    public String getPauseReason() { return pauseReason; }
    public void setPauseReason(String pauseReason) { this.pauseReason = pauseReason; }
    public long getCreatedAtMs() { return createdAtMs; }
    public void setCreatedAtMs(long createdAtMs) { this.createdAtMs = createdAtMs; }
    public long getPhaseEndsAtMs() { return phaseEndsAtMs; }
    public void setPhaseEndsAtMs(long phaseEndsAtMs) { this.phaseEndsAtMs = phaseEndsAtMs; }
    public Map<String, TeamState> getTeams() { return teams; }
    public void setTeams(Map<String, TeamState> teams) { this.teams = teams; }
    public Map<String, Participant> getParticipants() { return participants; }
    public void setParticipants(Map<String, Participant> participants) { this.participants = participants; }
    public List<AuctionLot> getLots() { return lots; }
    public void setLots(List<AuctionLot> lots) { this.lots = lots; }
    public List<AuctionLot> getUnsoldLots() { return unsoldLots; }
    public void setUnsoldLots(List<AuctionLot> unsoldLots) { this.unsoldLots = unsoldLots; }
    public int getCurrentLotIndex() { return currentLotIndex; }
    public void setCurrentLotIndex(int currentLotIndex) { this.currentLotIndex = currentLotIndex; }
    public boolean isAcceleratedPrompted() { return acceleratedPrompted; }
    public void setAcceleratedPrompted(boolean acceleratedPrompted) { this.acceleratedPrompted = acceleratedPrompted; }
    public boolean isAcceleratedMode() { return acceleratedMode; }
    public void setAcceleratedMode(boolean acceleratedMode) { this.acceleratedMode = acceleratedMode; }
    public boolean isFinalUnsoldRound() { return finalUnsoldRound; }
    public void setFinalUnsoldRound(boolean finalUnsoldRound) { this.finalUnsoldRound = finalUnsoldRound; }
    public AuctionStage getStage() { return stage; }
    public void setStage(AuctionStage stage) { this.stage = stage; }
    public int getCurrentBid() { return currentBid; }
    public void setCurrentBid(int currentBid) { this.currentBid = currentBid; }
    public String getHighestBidderTeam() { return highestBidderTeam; }
    public void setHighestBidderTeam(String highestBidderTeam) { this.highestBidderTeam = highestBidderTeam; }
    public String getLastOutbidTeam() { return lastOutbidTeam; }
    public void setLastOutbidTeam(String lastOutbidTeam) { this.lastOutbidTeam = lastOutbidTeam; }
    public long getStageDeadlineMs() { return stageDeadlineMs; }
    public void setStageDeadlineMs(long stageDeadlineMs) { this.stageDeadlineMs = stageDeadlineMs; }
    public int getHighestSalePrice() { return highestSalePrice; }
    public void setHighestSalePrice(int highestSalePrice) { this.highestSalePrice = highestSalePrice; }
    public String getHighestSalePlayerId() { return highestSalePlayerId; }
    public void setHighestSalePlayerId(String highestSalePlayerId) { this.highestSalePlayerId = highestSalePlayerId; }
    public String getHighestSaleTeam() { return highestSaleTeam; }
    public void setHighestSaleTeam(String highestSaleTeam) { this.highestSaleTeam = highestSaleTeam; }
    public List<TradeOffer> getTrades() { return trades; }
    public void setTrades(List<TradeOffer> trades) { this.trades = trades; }
    public List<BidEvent> getEvents() { return events; }
    public void setEvents(List<BidEvent> events) { this.events = events; }
    public SeasonModels.SeasonState getSeason() { return season; }
    public void setSeason(SeasonModels.SeasonState season) { this.season = season; }
}

