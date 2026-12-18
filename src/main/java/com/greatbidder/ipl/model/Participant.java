package com.greatbidder.ipl.model;

public class Participant {
    private String id;
    private String name;
    private String teamCode;
    private boolean host;
    private boolean connected;
    private long lastSeenMs;
    private boolean waitingForReturn;
    private long awaySinceMs;

    public Participant() {}

    public Participant(String id, String name, String teamCode, boolean host) {
        this.id = id;
        this.name = name;
        this.teamCode = teamCode;
        this.host = host;
        this.connected = true;
        this.lastSeenMs = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTeamCode() { return teamCode; }
    public void setTeamCode(String teamCode) { this.teamCode = teamCode; }
    public boolean isHost() { return host; }
    public void setHost(boolean host) { this.host = host; }
    public boolean isConnected() { return connected; }
    public void setConnected(boolean connected) { this.connected = connected; }
    public long getLastSeenMs() { return lastSeenMs; }
    public void setLastSeenMs(long lastSeenMs) { this.lastSeenMs = lastSeenMs; }
    public boolean isWaitingForReturn() { return waitingForReturn; }
    public void setWaitingForReturn(boolean waitingForReturn) { this.waitingForReturn = waitingForReturn; }
    public long getAwaySinceMs() { return awaySinceMs; }
    public void setAwaySinceMs(long awaySinceMs) { this.awaySinceMs = awaySinceMs; }
}

