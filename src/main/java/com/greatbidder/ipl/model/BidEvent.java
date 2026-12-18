package com.greatbidder.ipl.model;

public class BidEvent {
    private long seq;
    private String type; // BID, CALL, SOLD, UNSOLD, RTM, PHASE, CHAT, TRADE
    private String teamCode;
    private String playerId;
    private int amount;
    private String text;
    private long timestampMs;

    public BidEvent() {}

    public BidEvent(long seq, String type, String teamCode, String playerId, int amount, String text) {
        this.seq = seq;
        this.type = type;
        this.teamCode = teamCode;
        this.playerId = playerId;
        this.amount = amount;
        this.text = text;
        this.timestampMs = System.currentTimeMillis();
    }

    public long getSeq() { return seq; }
    public void setSeq(long seq) { this.seq = seq; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTeamCode() { return teamCode; }
    public void setTeamCode(String teamCode) { this.teamCode = teamCode; }
    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = amount; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public long getTimestampMs() { return timestampMs; }
    public void setTimestampMs(long timestampMs) { this.timestampMs = timestampMs; }
}

