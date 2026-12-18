package com.greatbidder.ipl.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TeamState {
    private String code;
    private String name;
    private String city;
    private String c1;
    private String c2;
    private String captainId;
    private int purse;
    private int rtmCards;
    private List<SquadEntry> squad = new ArrayList<>();
    private Set<String> releasedPlayerIds = new HashSet<>();
    private String humanParticipantId;
    private boolean passed;
    private int tradesUsed;
    private boolean retentionDone;
    private boolean tradeReady;
    private List<String> acceleratedPicks = new ArrayList<>();
    private List<String> playingXi = new ArrayList<>();
    private String impactPlayerId;
    private boolean xiReady;

    // Transient server-side AI evaluation state for the current lot
    private transient int botMaxBidForLot;
    private transient long botNextBidAtMs;
    private transient int botPoorTradeCount;

    public TeamState() {}

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getC1() { return c1; }
    public void setC1(String c1) { this.c1 = c1; }
    public String getC2() { return c2; }
    public void setC2(String c2) { this.c2 = c2; }
    public String getCaptainId() { return captainId; }
    public void setCaptainId(String captainId) { this.captainId = captainId; }
    public int getPurse() { return purse; }
    public void setPurse(int purse) { this.purse = purse; }
    public int getRtmCards() { return rtmCards; }
    public void setRtmCards(int rtmCards) { this.rtmCards = rtmCards; }
    public List<SquadEntry> getSquad() { return squad; }
    public void setSquad(List<SquadEntry> squad) { this.squad = squad; }
    public Set<String> getReleasedPlayerIds() { return releasedPlayerIds; }
    public void setReleasedPlayerIds(Set<String> releasedPlayerIds) { this.releasedPlayerIds = releasedPlayerIds; }
    public String getHumanParticipantId() { return humanParticipantId; }
    public void setHumanParticipantId(String humanParticipantId) { this.humanParticipantId = humanParticipantId; }
    public boolean isPassed() { return passed; }
    public void setPassed(boolean passed) { this.passed = passed; }
    public int getTradesUsed() { return tradesUsed; }
    public void setTradesUsed(int tradesUsed) { this.tradesUsed = tradesUsed; }
    public boolean isRetentionDone() { return retentionDone; }
    public void setRetentionDone(boolean retentionDone) { this.retentionDone = retentionDone; }
    public boolean isTradeReady() { return tradeReady; }
    public void setTradeReady(boolean tradeReady) { this.tradeReady = tradeReady; }
    public List<String> getAcceleratedPicks() { return acceleratedPicks; }
    public void setAcceleratedPicks(List<String> acceleratedPicks) { this.acceleratedPicks = acceleratedPicks; }
    public List<String> getPlayingXi() { return playingXi; }
    public void setPlayingXi(List<String> playingXi) { this.playingXi = playingXi; }
    public String getImpactPlayerId() { return impactPlayerId; }
    public void setImpactPlayerId(String impactPlayerId) { this.impactPlayerId = impactPlayerId; }
    public boolean isXiReady() { return xiReady; }
    public void setXiReady(boolean xiReady) { this.xiReady = xiReady; }
    public int getBotMaxBidForLot() { return botMaxBidForLot; }
    public void setBotMaxBidForLot(int botMaxBidForLot) { this.botMaxBidForLot = botMaxBidForLot; }
    public long getBotNextBidAtMs() { return botNextBidAtMs; }
    public void setBotNextBidAtMs(long botNextBidAtMs) { this.botNextBidAtMs = botNextBidAtMs; }
    public int getBotPoorTradeCount() { return botPoorTradeCount; }
    public void setBotPoorTradeCount(int botPoorTradeCount) { this.botPoorTradeCount = botPoorTradeCount; }

    public boolean isHuman() {
        return humanParticipantId != null && !humanParticipantId.isBlank();
    }
}

