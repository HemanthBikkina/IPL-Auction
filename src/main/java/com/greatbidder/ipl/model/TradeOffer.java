package com.greatbidder.ipl.model;

import java.util.ArrayList;
import java.util.List;

public class TradeOffer {
    private String id;
    private String fromTeam;
    private String toTeam;
    private List<String> offerPlayerIds = new ArrayList<>();
    private List<String> askPlayerIds = new ArrayList<>();
    private int cashLakhs; // positive: fromTeam -> toTeam
    private String status; // PENDING, ACCEPTED, REJECTED
    private String message;
    private long createdAtMs;

    public TradeOffer() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFromTeam() { return fromTeam; }
    public void setFromTeam(String fromTeam) { this.fromTeam = fromTeam; }
    public String getToTeam() { return toTeam; }
    public void setToTeam(String toTeam) { this.toTeam = toTeam; }
    public List<String> getOfferPlayerIds() { return offerPlayerIds; }
    public void setOfferPlayerIds(List<String> offerPlayerIds) { this.offerPlayerIds = offerPlayerIds; }
    public List<String> getAskPlayerIds() { return askPlayerIds; }
    public void setAskPlayerIds(List<String> askPlayerIds) { this.askPlayerIds = askPlayerIds; }
    public int getCashLakhs() { return cashLakhs; }
    public void setCashLakhs(int cashLakhs) { this.cashLakhs = cashLakhs; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public long getCreatedAtMs() { return createdAtMs; }
    public void setCreatedAtMs(long createdAtMs) { this.createdAtMs = createdAtMs; }
}

