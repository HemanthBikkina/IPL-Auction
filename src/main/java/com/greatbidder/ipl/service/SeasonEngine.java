package com.greatbidder.ipl.service;

import com.greatbidder.ipl.model.*;
import com.greatbidder.ipl.model.IplSeedData.PlayerTemplate;
import com.greatbidder.ipl.model.SeasonModels.*;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class SeasonEngine {
    private final SeedDataService seed;

    public SeasonEngine(SeedDataService seed) {
        this.seed = seed;
    }

    public SeasonState startSeason(RoomState room) {
        SeasonState season = new SeasonState();
        season.setYear(room.getYear());
        season.setCurrentRound(1);
        season.setPhase("LEAGUE");

        List<String> teamCodes = new ArrayList<>(room.getTeams().keySet());
        for (String code : teamCodes) {
            TeamState team = room.getTeams().get(code);
            season.getStandings().put(code, new Standing(code));
            autoPickBestXi(team);
            for (SquadEntry se : team.getSquad()) {
                season.getPlayerStats().putIfAbsent(se.getPlayerId(), new PlayerStat(se.getPlayerId(), code));
            }
        }

        // Generate 14-match-per-team schedule (70 matches = 14 rounds of 5 matches)
        // Standard circle method gives 9 rounds; add 5 more rounds with second pairings for 14 rounds total
        List<MatchFixture> fixtures = generate70Fixtures(room, teamCodes);
        season.setFixtures(fixtures);

        room.setSeason(season);
        room.setPhase(RoomPhase.LEAGUE);
        return season;
    }

    private List<MatchFixture> generate70Fixtures(RoomState room, List<String> teams) {
        List<String> list = new ArrayList<>(teams);
        Collections.shuffle(list);
        int n = list.size(); // 10
        List<List<String[]>> baseRounds = new ArrayList<>();

        List<String> rot = new ArrayList<>(list);
        for (int r = 0; r < n - 1; r++) {
            List<String[]> pairs = new ArrayList<>();
            for (int i = 0; i < n / 2; i++) {
                String a = rot.get(i);
                String b = rot.get(n - 1 - i);
                if (r % 2 == 0) pairs.add(new String[]{a, b});
                else pairs.add(new String[]{b, a});
            }
            baseRounds.add(pairs);
            String last = rot.remove(rot.size() - 1);
            rot.add(1, last);
        }

        List<MatchFixture> fixtures = new ArrayList<>();
        int matchNo = 1;
        // First 9 rounds (every team plays every other team once = 9 matches)
        for (int r = 0; r < 9; r++) {
            for (String[] pair : baseRounds.get(r)) {
                fixtures.add(makeFixture(matchNo++, r + 1, "LEAGUE", pair[0], pair[1], room));
            }
        }
        // Rounds 10..14 (reverse fixtures of first 5 rounds = +5 matches => 14 matches each)
        for (int r = 0; r < 5; r++) {
            for (String[] pair : baseRounds.get(r)) {
                fixtures.add(makeFixture(matchNo++, 10 + r, "LEAGUE", pair[1], pair[0], room));
            }
        }
        return fixtures;
    }

    private MatchFixture makeFixture(int no, int round, String stage, String home, String away, RoomState room) {
        MatchFixture f = new MatchFixture();
        f.setMatchNo(no);
        f.setRound(round);
        f.setStage(stage);
        f.setHomeTeam(home);
        f.setAwayTeam(away);
        TeamState h = room.getTeams().get(home);
        f.setVenue(h != null ? h.getCity() : "Mumbai");
        return f;
    }

    public void autoPickBestXi(TeamState team) {
        List<SquadEntry> sorted = new ArrayList<>(team.getSquad());
        sorted.sort((a, b) -> {
            PlayerTemplate pa = seed.getPlayer(a.getPlayerId());
            PlayerTemplate pb = seed.getPlayer(b.getPlayerId());
            return Integer.compare(pb != null ? pb.getRating() : 0, pa != null ? pa.getRating() : 0);
        });

        List<String> xi = new ArrayList<>();
        int osCount = 0;
        boolean hasWk = false;
        int bowlers = 0;

        // First guarantee at least 1 WK and 4 bowlers/all-rounders
        for (SquadEntry se : sorted) {
            PlayerTemplate p = seed.getPlayer(se.getPlayerId());
            if (p == null) continue;
            if (!hasWk && "WK".equals(p.getRole()) && (!p.isOverseas() || osCount < 4)) {
                xi.add(p.getId());
                if (p.isOverseas()) osCount++;
                hasWk = true;
                break;
            }
        }
        for (SquadEntry se : sorted) {
            if (bowlers >= 4 || xi.size() >= 11) break;
            PlayerTemplate p = seed.getPlayer(se.getPlayerId());
            if (p == null || xi.contains(p.getId())) continue;
            if ("BOWL".equals(p.getRole()) || "AR".equals(p.getRole())) {
                if (p.isOverseas() && osCount >= 4) continue;
                xi.add(p.getId());
                if (p.isOverseas()) osCount++;
                bowlers++;
            }
        }
        // Fill remaining up to 11 by highest rating
        for (SquadEntry se : sorted) {
            if (xi.size() >= 11) break;
            PlayerTemplate p = seed.getPlayer(se.getPlayerId());
            if (p == null || xi.contains(p.getId())) continue;
            if (p.isOverseas() && osCount >= 4) continue;
            xi.add(p.getId());
            if (p.isOverseas()) osCount++;
        }

        // Impact player = highest rated remaining player
        String impact = null;
        for (SquadEntry se : sorted) {
            if (!xi.contains(se.getPlayerId())) {
                impact = se.getPlayerId();
                break;
            }
        }
        team.setPlayingXi(xi);
        team.setImpactPlayerId(impact);
    }

    public String savePlayingXi(TeamState team, List<String> xi, String impactId) {
        if (xi == null || xi.size() != 11) return "Select exactly 11 players for your Playing XI.";
        Set<String> squadIds = new HashSet<>();
        for (SquadEntry se : team.getSquad()) squadIds.add(se.getPlayerId());
        int os = 0;
        for (String id : xi) {
            if (!squadIds.contains(id)) return "Selected player is not in your squad.";
            PlayerTemplate p = seed.getPlayer(id);
            if (p != null && p.isOverseas()) os++;
        }
        if (os > 4) return "Maximum 4 overseas players allowed in the Playing XI.";
        if (impactId != null && !impactId.isBlank() && xi.contains(impactId)) {
            return "Impact Player must be outside the starting XI.";
        }
        team.setPlayingXi(new ArrayList<>(xi));
        team.setImpactPlayerId(impactId);
        team.setXiReady(true);
        return null;
    }

    public List<MatchFixture> playNextRound(RoomState room, String userTactic) {
        SeasonState season = room.getSeason();
        if (season == null) return List.of();

        List<MatchFixture> playedNow = new ArrayList<>();
        if ("LEAGUE".equals(season.getPhase())) {
            int r = season.getCurrentRound();
            for (MatchFixture f : season.getFixtures()) {
                if (f.getRound() == r && !f.isPlayed()) {
                    simulateMatch(room, season, f, userTactic);
                    playedNow.add(f);
                }
            }
            if (r >= 14) {
                setupPlayoffs(room, season);
            } else {
                season.setCurrentRound(r + 1);
            }
        } else if ("PLAYOFFS".equals(season.getPhase())) {
            // Play next unplayed playoff round
            Optional<MatchFixture> next = season.getFixtures().stream().filter(f -> !f.isPlayed()).findFirst();
            if (next.isPresent()) {
                int targetRound = next.get().getRound();
                for (MatchFixture f : season.getFixtures()) {
                    if (f.getRound() == targetRound && !f.isPlayed()) {
                        simulateMatch(room, season, f, userTactic);
                        playedNow.add(f);
                    }
                }
                advancePlayoffs(room, season);
            }
        }
        updateCaps(season);
        return playedNow;
    }

    public void simWholeSeason(RoomState room) {
        SeasonState season = room.getSeason();
        if (season == null) return;
        int guard = 0;
        while (!"COMPLETE".equals(season.getPhase()) && guard++ < 25) {
            playNextRound(room, "BALANCED");
        }
    }

    private void setupPlayoffs(RoomState room, SeasonState season) {
        List<Standing> ranked = sortedStandings(season);
        if (ranked.size() < 4) return;
        String t1 = ranked.get(0).getTeamCode();
        String t2 = ranked.get(1).getTeamCode();
        String t3 = ranked.get(2).getTeamCode();
        String t4 = ranked.get(3).getTeamCode();

        int no = season.getFixtures().size() + 1;
        season.getFixtures().add(makeFixture(no++, 15, "Q1", t1, t2, room));
        season.getFixtures().add(makeFixture(no, 15, "ELIM", t3, t4, room));
        season.setCurrentRound(15);
        season.setPhase("PLAYOFFS");
    }

    private void advancePlayoffs(RoomState room, SeasonState season) {
        MatchFixture q1 = findByStage(season, "Q1");
        MatchFixture elim = findByStage(season, "ELIM");
        MatchFixture q2 = findByStage(season, "Q2");
        MatchFixture fin = findByStage(season, "FINAL");

        if (q1 != null && q1.isPlayed() && elim != null && elim.isPlayed() && q2 == null) {
            String q1Loser = q1.getWinner().equals(q1.getHomeTeam()) ? q1.getAwayTeam() : q1.getHomeTeam();
            String elimWinner = elim.getWinner();
            int no = season.getFixtures().size() + 1;
            season.getFixtures().add(makeFixture(no, 16, "Q2", q1Loser, elimWinner, room));
            season.setCurrentRound(16);
        } else if (q1 != null && q1.isPlayed() && q2 != null && q2.isPlayed() && fin == null) {
            int no = season.getFixtures().size() + 1;
            season.getFixtures().add(makeFixture(no, 17, "FINAL", q1.getWinner(), q2.getWinner(), room));
            season.setCurrentRound(17);
        } else if (fin != null && fin.isPlayed()) {
            season.setChampion(fin.getWinner());
            season.setPhase("COMPLETE");
        }
    }

    private MatchFixture findByStage(SeasonState season, String stage) {
        return season.getFixtures().stream().filter(f -> stage.equals(f.getStage())).findFirst().orElse(null);
    }

    public List<Standing> sortedStandings(SeasonState season) {
        List<Standing> list = new ArrayList<>(season.getStandings().values());
        list.sort((a, b) -> {
            int p = Integer.compare(b.getPoints(), a.getPoints());
            if (p != 0) return p;
            return Double.compare(b.getNrr(), a.getNrr());
        });
        return list;
    }

    private void simulateMatch(RoomState room, SeasonState season, MatchFixture fixture, String userTactic) {
        TeamState home = room.getTeams().get(fixture.getHomeTeam());
        TeamState away = room.getTeams().get(fixture.getAwayTeam());
        if (home.getPlayingXi().size() < 11) autoPickBestXi(home);
        if (away.getPlayingXi().size() < 11) autoPickBestXi(away);

        boolean homeBatFirst = ThreadLocalRandom.current().nextBoolean();
        TeamState bat1 = homeBatFirst ? home : away;
        TeamState bowl1 = homeBatFirst ? away : home;

        InningsSummary inn1 = simInnings(season, bat1, bowl1, -1, bat1.isHuman() ? userTactic : "BALANCED");
        InningsSummary inn2 = simInnings(season, bowl1, bat1, inn1.getRuns() + 1, bowl1.isHuman() ? userTactic : "BALANCED");

        fixture.setFirstInnings(inn1);
        fixture.setSecondInnings(inn2);
        fixture.setPlayed(true);

        if (inn2.getRuns() > inn1.getRuns()) {
            fixture.setWinner(bowl1.getCode());
            int wktsLeft = 10 - inn2.getWickets();
            fixture.setResultText(bowl1.getCode() + " won by " + wktsLeft + " wickets");
        } else if (inn1.getRuns() > inn2.getRuns()) {
            fixture.setWinner(bat1.getCode());
            int margin = inn1.getRuns() - inn2.getRuns();
            fixture.setResultText(bat1.getCode() + " won by " + margin + " runs");
        } else {
            // Super Over tiebreaker
            String superWinner = ThreadLocalRandom.current().nextBoolean() ? bat1.getCode() : bowl1.getCode();
            fixture.setWinner(superWinner);
            fixture.setResultText(superWinner + " won via Super Over");
        }

        fixture.setPlayerOfMatch(
                fixture.getWinner().equals(bat1.getCode()) ? inn1.getTopScorer() : inn2.getTopScorer());

        if ("LEAGUE".equals(fixture.getStage())) {
            updateStandings(season, fixture, inn1, inn2);
        }
    }

    private InningsSummary simInnings(SeasonState season, TeamState batTeam, TeamState bowlTeam, int target, String tactic) {
        InningsSummary sum = new InningsSummary();
        sum.setBattingTeam(batTeam.getCode());
        sum.setBowlingTeam(bowlTeam.getCode());

        List<PlayerTemplate> batters = orderBatters(batTeam);
        List<PlayerTemplate> bowlers = orderBowlers(bowlTeam);

        for (PlayerTemplate p : batters) {
            PlayerStat st = season.getPlayerStats().computeIfAbsent(p.getId(), k -> new PlayerStat(p.getId(), batTeam.getCode()));
            st.setMatches(st.getMatches() + 1);
        }

        double bowlStrength = bowlers.stream().mapToInt(PlayerTemplate::getRating).average().orElse(72.0);
        double aggMod = "AGGRESSIVE".equals(tactic) ? 1.10 : ("DEFENSIVE".equals(tactic) ? 0.92 : 1.0);

        int runs = 0;
        int wkts = 0;
        int balls = 0;
        int batterIdx = 0;
        int currBatterRuns = 0;
        String topBatName = batters.get(0).getName();
        int topBatRuns = 0;
        Map<String, Integer> bowlWkts = new HashMap<>();

        for (int over = 1; over <= 20; over++) {
            if (wkts >= 10 || (target > 0 && runs >= target)) break;
            PlayerTemplate bowler = bowlers.get((over - 1) % bowlers.size());
            PlayerStat bowlerStat = season.getPlayerStats().computeIfAbsent(bowler.getId(), k -> new PlayerStat(bowler.getId(), bowlTeam.getCode()));

            int overRuns = 0;
            int overWkts = 0;
            for (int b = 1; b <= 6; b++) {
                if (wkts >= 10 || (target > 0 && runs >= target)) break;
                balls++;
                PlayerTemplate batter = batters.get(Math.min(batterIdx, batters.size() - 1));
                PlayerStat batStat = season.getPlayerStats().get(batter.getId());

                double phaseAgg = over <= 6 ? 1.06 : (over >= 16 ? 1.25 : 0.96);
                double edge = (batter.getRating() - bowlStrength) * 0.004;
                double wktProb = Math.max(0.025, Math.min(0.11, (0.048 - edge * 0.5) * (aggMod > 1.05 ? 1.18 : 1.0)));

                double roll = ThreadLocalRandom.current().nextDouble();
                if (roll < wktProb) {
                    wkts++;
                    overWkts++;
                    bowlerStat.setWickets(bowlerStat.getWickets() + 1);
                    bowlWkts.merge(bowler.getName(), 1, Integer::sum);
                    if (currBatterRuns > batStat.getHighScore()) batStat.setHighScore(currBatterRuns);
                    currBatterRuns = 0;
                    batterIdx++;
                } else {
                    double runRoll = ThreadLocalRandom.current().nextDouble() * phaseAgg * aggMod + edge;
                    int scored;
                    if (runRoll > 0.92) {
                        scored = 6;
                        batStat.setSixes(batStat.getSixes() + 1);
                    } else if (runRoll > 0.77) {
                        scored = 4;
                        batStat.setFours(batStat.getFours() + 1);
                    } else if (runRoll > 0.65) {
                        scored = 2;
                    } else if (runRoll > 0.30) {
                        scored = 1;
                    } else {
                        scored = 0;
                    }
                    runs += scored;
                    overRuns += scored;
                    currBatterRuns += scored;
                    batStat.setRuns(batStat.getRuns() + scored);
                    batStat.setBallsFaced(batStat.getBallsFaced() + 1);
                    if (currBatterRuns > batStat.getHighScore()) batStat.setHighScore(currBatterRuns);
                    if (currBatterRuns > topBatRuns) {
                        topBatRuns = currBatterRuns;
                        topBatName = batter.getName();
                    }
                    bowlerStat.setRunsConceded(bowlerStat.getRunsConceded() + scored);
                }
                bowlerStat.setBallsBowled(bowlerStat.getBallsBowled() + 1);
            }
            sum.getOverLogs().add("Ov " + over + " (" + bowler.getName() + "): " + overRuns + " runs, " + overWkts + " wkt — " + runs + "/" + wkts);
        }

        String bestBowl = bowlers.get(0).getName();
        int bestW = -1;
        for (Map.Entry<String, Integer> e : bowlWkts.entrySet()) {
            if (e.getValue() > bestW) {
                bestW = e.getValue();
                bestBowl = e.getKey() + " (" + bestW + "w)";
            }
        }

        sum.setRuns(runs);
        sum.setWickets(wkts);
        sum.setBalls(balls);
        sum.setTopScorer(topBatName + " (" + topBatRuns + ")");
        sum.setTopBowler(bestBowl);
        return sum;
    }

    private List<PlayerTemplate> orderBatters(TeamState team) {
        List<PlayerTemplate> list = new ArrayList<>();
        for (String id : team.getPlayingXi()) {
            PlayerTemplate p = seed.getPlayer(id);
            if (p != null) list.add(p);
        }
        list.sort((a, b) -> {
            int ra = roleBatOrder(a.getRole());
            int rb = roleBatOrder(b.getRole());
            if (ra != rb) return Integer.compare(ra, rb);
            return Integer.compare(b.getRating(), a.getRating());
        });
        return list;
    }

    private int roleBatOrder(String role) {
        return switch (role) {
            case "BAT" -> 0;
            case "WK" -> 1;
            case "AR" -> 2;
            default -> 3;
        };
    }

    private List<PlayerTemplate> orderBowlers(TeamState team) {
        List<PlayerTemplate> list = new ArrayList<>();
        for (String id : team.getPlayingXi()) {
            PlayerTemplate p = seed.getPlayer(id);
            if (p != null && ("BOWL".equals(p.getRole()) || "AR".equals(p.getRole()))) {
                list.add(p);
            }
        }
        list.sort((a, b) -> Integer.compare(b.getRating(), a.getRating()));
        if (list.size() > 5) return list.subList(0, 5);
        while (list.size() < 5 && !team.getPlayingXi().isEmpty()) {
            PlayerTemplate fallback = seed.getPlayer(team.getPlayingXi().get(team.getPlayingXi().size() - 1));
            if (fallback != null) list.add(fallback);
            else break;
        }
        return list;
    }

    private void updateStandings(SeasonState season, MatchFixture f, InningsSummary inn1, InningsSummary inn2) {
        Standing s1 = season.getStandings().get(inn1.getBattingTeam());
        Standing s2 = season.getStandings().get(inn2.getBattingTeam());

        s1.setPlayed(s1.getPlayed() + 1);
        s2.setPlayed(s2.getPlayed() + 1);

        int b1 = inn1.getWickets() >= 10 ? 120 : inn1.getBalls();
        int b2 = inn2.getWickets() >= 10 ? 120 : inn2.getBalls();

        s1.setRunsFor(s1.getRunsFor() + inn1.getRuns());
        s1.setBallsFor(s1.getBallsFor() + b1);
        s1.setRunsAgainst(s1.getRunsAgainst() + inn2.getRuns());
        s1.setBallsAgainst(s1.getBallsAgainst() + b2);

        s2.setRunsFor(s2.getRunsFor() + inn2.getRuns());
        s2.setBallsFor(s2.getBallsFor() + b2);
        s2.setRunsAgainst(s2.getRunsAgainst() + inn1.getRuns());
        s2.setBallsAgainst(s2.getBallsAgainst() + b1);

        if (f.getWinner().equals(s1.getTeamCode())) {
            s1.setWon(s1.getWon() + 1);
            s1.setPoints(s1.getPoints() + 2);
            s2.setLost(s2.getLost() + 1);
        } else {
            s2.setWon(s2.getWon() + 1);
            s2.setPoints(s2.getPoints() + 2);
            s1.setLost(s1.getLost() + 1);
        }
        s1.recalcNrr();
        s2.recalcNrr();
    }

    private void updateCaps(SeasonState season) {
        PlayerStat topRun = null;
        PlayerStat topWkt = null;
        for (PlayerStat ps : season.getPlayerStats().values()) {
            if (topRun == null || ps.getRuns() > topRun.getRuns()) topRun = ps;
            if (topWkt == null || ps.getWickets() > topWkt.getWickets()) topWkt = ps;
        }
        if (topRun != null && topRun.getRuns() > 0) season.setOrangeCapPlayerId(topRun.getPlayerId());
        if (topWkt != null && topWkt.getWickets() > 0) season.setPurpleCapPlayerId(topWkt.getPlayerId());
    }
}

