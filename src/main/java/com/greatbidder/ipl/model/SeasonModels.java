package com.greatbidder.ipl.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SeasonModels {

    public static class Standing {
        private String teamCode;
        private int played;
        private int won;
        private int lost;
        private int tied;
        private int points;
        private int runsFor;
        private int ballsFor;
        private int runsAgainst;
        private int ballsAgainst;
        private double nrr;

        public Standing() {}
        public Standing(String teamCode) { this.teamCode = teamCode; }

        public void recalcNrr() {
            double forRate = ballsFor > 0 ? (runsFor * 6.0) / ballsFor : 0.0;
            double agRate = ballsAgainst > 0 ? (runsAgainst * 6.0) / ballsAgainst : 0.0;
            this.nrr = Math.round((forRate - agRate) * 1000.0) / 1000.0;
        }

        public String getTeamCode() { return teamCode; }
        public void setTeamCode(String teamCode) { this.teamCode = teamCode; }
        public int getPlayed() { return played; }
        public void setPlayed(int played) { this.played = played; }
        public int getWon() { return won; }
        public void setWon(int won) { this.won = won; }
        public int getLost() { return lost; }
        public void setLost(int lost) { this.lost = lost; }
        public int getTied() { return tied; }
        public void setTied(int tied) { this.tied = tied; }
        public int getPoints() { return points; }
        public void setPoints(int points) { this.points = points; }
        public int getRunsFor() { return runsFor; }
        public void setRunsFor(int runsFor) { this.runsFor = runsFor; }
        public int getBallsFor() { return ballsFor; }
        public void setBallsFor(int ballsFor) { this.ballsFor = ballsFor; }
        public int getRunsAgainst() { return runsAgainst; }
        public void setRunsAgainst(int runsAgainst) { this.runsAgainst = runsAgainst; }
        public int getBallsAgainst() { return ballsAgainst; }
        public void setBallsAgainst(int ballsAgainst) { this.ballsAgainst = ballsAgainst; }
        public double getNrr() { return nrr; }
        public void setNrr(double nrr) { this.nrr = nrr; }
    }

    public static class PlayerStat {
        private String playerId;
        private String teamCode;
        private int matches;
        private int runs;
        private int ballsFaced;
        private int fours;
        private int sixes;
        private int highScore;
        private int wickets;
        private int ballsBowled;
        private int runsConceded;

        public PlayerStat() {}
        public PlayerStat(String playerId, String teamCode) {
            this.playerId = playerId;
            this.teamCode = teamCode;
        }

        public String getPlayerId() { return playerId; }
        public void setPlayerId(String playerId) { this.playerId = playerId; }
        public String getTeamCode() { return teamCode; }
        public void setTeamCode(String teamCode) { this.teamCode = teamCode; }
        public int getMatches() { return matches; }
        public void setMatches(int matches) { this.matches = matches; }
        public int getRuns() { return runs; }
        public void setRuns(int runs) { this.runs = runs; }
        public int getBallsFaced() { return ballsFaced; }
        public void setBallsFaced(int ballsFaced) { this.ballsFaced = ballsFaced; }
        public int getFours() { return fours; }
        public void setFours(int fours) { this.fours = fours; }
        public int getSixes() { return sixes; }
        public void setSixes(int sixes) { this.sixes = sixes; }
        public int getHighScore() { return highScore; }
        public void setHighScore(int highScore) { this.highScore = highScore; }
        public int getWickets() { return wickets; }
        public void setWickets(int wickets) { this.wickets = wickets; }
        public int getBallsBowled() { return ballsBowled; }
        public void setBallsBowled(int ballsBowled) { this.ballsBowled = ballsBowled; }
        public int getRunsConceded() { return runsConceded; }
        public void setRunsConceded(int runsConceded) { this.runsConceded = runsConceded; }
    }

    public static class InningsSummary {
        private String battingTeam;
        private String bowlingTeam;
        private int runs;
        private int wickets;
        private int balls;
        private List<String> overLogs = new ArrayList<>();
        private String topScorer;
        private String topBowler;

        public String getBattingTeam() { return battingTeam; }
        public void setBattingTeam(String battingTeam) { this.battingTeam = battingTeam; }
        public String getBowlingTeam() { return bowlingTeam; }
        public void setBowlingTeam(String bowlingTeam) { this.bowlingTeam = bowlingTeam; }
        public int getRuns() { return runs; }
        public void setRuns(int runs) { this.runs = runs; }
        public int getWickets() { return wickets; }
        public void setWickets(int wickets) { this.wickets = wickets; }
        public int getBalls() { return balls; }
        public void setBalls(int balls) { this.balls = balls; }
        public List<String> getOverLogs() { return overLogs; }
        public void setOverLogs(List<String> overLogs) { this.overLogs = overLogs; }
        public String getTopScorer() { return topScorer; }
        public void setTopScorer(String topScorer) { this.topScorer = topScorer; }
        public String getTopBowler() { return topBowler; }
        public void setTopBowler(String topBowler) { this.topBowler = topBowler; }
    }

    public static class MatchFixture {
        private int matchNo;
        private int round;
        private String stage; // LEAGUE, Q1, ELIM, Q2, FINAL
        private String homeTeam;
        private String awayTeam;
        private String venue;
        private boolean played;
        private String winner;
        private String resultText;
        private String playerOfMatch;
        private InningsSummary firstInnings;
        private InningsSummary secondInnings;

        public int getMatchNo() { return matchNo; }
        public void setMatchNo(int matchNo) { this.matchNo = matchNo; }
        public int getRound() { return round; }
        public void setRound(int round) { this.round = round; }
        public String getStage() { return stage; }
        public void setStage(String stage) { this.stage = stage; }
        public String getHomeTeam() { return homeTeam; }
        public void setHomeTeam(String homeTeam) { this.homeTeam = homeTeam; }
        public String getAwayTeam() { return awayTeam; }
        public void setAwayTeam(String awayTeam) { this.awayTeam = awayTeam; }
        public String getVenue() { return venue; }
        public void setVenue(String venue) { this.venue = venue; }
        public boolean isPlayed() { return played; }
        public void setPlayed(boolean played) { this.played = played; }
        public String getWinner() { return winner; }
        public void setWinner(String winner) { this.winner = winner; }
        public String getResultText() { return resultText; }
        public void setResultText(String resultText) { this.resultText = resultText; }
        public String getPlayerOfMatch() { return playerOfMatch; }
        public void setPlayerOfMatch(String playerOfMatch) { this.playerOfMatch = playerOfMatch; }
        public InningsSummary getFirstInnings() { return firstInnings; }
        public void setFirstInnings(InningsSummary firstInnings) { this.firstInnings = firstInnings; }
        public InningsSummary getSecondInnings() { return secondInnings; }
        public void setSecondInnings(InningsSummary secondInnings) { this.secondInnings = secondInnings; }
    }

    public static class SeasonState {
        private int year = 2027;
        private int currentRound = 1;
        private String phase = "LEAGUE"; // LEAGUE, PLAYOFFS, COMPLETE
        private String champion;
        private String orangeCapPlayerId;
        private String purpleCapPlayerId;
        private Map<String, Standing> standings = new LinkedHashMap<>();
        private List<MatchFixture> fixtures = new ArrayList<>();
        private Map<String, PlayerStat> playerStats = new LinkedHashMap<>();

        public int getYear() { return year; }
        public void setYear(int year) { this.year = year; }
        public int getCurrentRound() { return currentRound; }
        public void setCurrentRound(int currentRound) { this.currentRound = currentRound; }
        public String getPhase() { return phase; }
        public void setPhase(String phase) { this.phase = phase; }
        public String getChampion() { return champion; }
        public void setChampion(String champion) { this.champion = champion; }
        public String getOrangeCapPlayerId() { return orangeCapPlayerId; }
        public void setOrangeCapPlayerId(String orangeCapPlayerId) { this.orangeCapPlayerId = orangeCapPlayerId; }
        public String getPurpleCapPlayerId() { return purpleCapPlayerId; }
        public void setPurpleCapPlayerId(String purpleCapPlayerId) { this.purpleCapPlayerId = purpleCapPlayerId; }
        public Map<String, Standing> getStandings() { return standings; }
        public void setStandings(Map<String, Standing> standings) { this.standings = standings; }
        public List<MatchFixture> getFixtures() { return fixtures; }
        public void setFixtures(List<MatchFixture> fixtures) { this.fixtures = fixtures; }
        public Map<String, PlayerStat> getPlayerStats() { return playerStats; }
        public void setPlayerStats(Map<String, PlayerStat> playerStats) { this.playerStats = playerStats; }
    }
}

