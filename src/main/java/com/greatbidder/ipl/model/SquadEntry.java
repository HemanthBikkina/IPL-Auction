package com.greatbidder.ipl.model;

public class SquadEntry {
    private String playerId;
    private int priceLakhs;
    private boolean retained;
    private boolean boughtInAuction;

    public SquadEntry() {}

    public SquadEntry(String playerId, int priceLakhs, boolean retained, boolean boughtInAuction) {
        this.playerId = playerId;
        this.priceLakhs = priceLakhs;
        this.retained = retained;
        this.boughtInAuction = boughtInAuction;
    }

    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public int getPriceLakhs() { return priceLakhs; }
    public void setPriceLakhs(int priceLakhs) { this.priceLakhs = priceLakhs; }
    public boolean isRetained() { return retained; }
    public void setRetained(boolean retained) { this.retained = retained; }
    public boolean isBoughtInAuction() { return boughtInAuction; }
    public void setBoughtInAuction(boolean boughtInAuction) { this.boughtInAuction = boughtInAuction; }
}

