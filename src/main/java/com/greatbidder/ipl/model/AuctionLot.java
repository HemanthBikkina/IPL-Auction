package com.greatbidder.ipl.model;

import java.util.ArrayList;
import java.util.List;

public class AuctionLot {
    private int index;
    private String playerId;
    private String setCode;
    private String rtmTeamCode;
    private List<String> nominatedBy = new ArrayList<>();
    private String status = "PENDING"; // PENDING, SOLD, UNSOLD
    private String soldToTeam;
    private int soldPrice;

    public AuctionLot() {}

    public AuctionLot(int index, String playerId, String setCode) {
        this.index = index;
        this.playerId = playerId;
        this.setCode = setCode;
    }

    public int getIndex() { return index; }
    public void setIndex(int index) { this.index = index; }
    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public String getSetCode() { return setCode; }
    public void setSetCode(String setCode) { this.setCode = setCode; }
    public String getRtmTeamCode() { return rtmTeamCode; }
    public void setRtmTeamCode(String rtmTeamCode) { this.rtmTeamCode = rtmTeamCode; }
    public List<String> getNominatedBy() { return nominatedBy; }
    public void setNominatedBy(List<String> nominatedBy) { this.nominatedBy = nominatedBy; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSoldToTeam() { return soldToTeam; }
    public void setSoldToTeam(String soldToTeam) { this.soldToTeam = soldToTeam; }
    public int getSoldPrice() { return soldPrice; }
    public void setSoldPrice(int soldPrice) { this.soldPrice = soldPrice; }
}

