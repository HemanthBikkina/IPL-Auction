package com.greatbidder.ipl.service;

import com.greatbidder.ipl.model.*;
import com.greatbidder.ipl.model.IplSeedData.PlayerTemplate;
import com.greatbidder.ipl.model.IplSeedData.TeamTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class AuctionEngine {
    public static final int MAX_SQUAD = 25;
    public static final int MIN_SQUAD = 18;
    public static final int MAX_OVERSEAS = 8;
    public static final int MIN_BASE_RESERVE_PER_SLOT = 30;
    public static final int[] CAPPED_RETENTION_COSTS = {1800, 1400, 1100, 900, 700};
    public static final int UNCAPPED_RETENTION_COST = 400;

    private final SeedDataService seed;

    public AuctionEngine(SeedDataService seed) {
        this.seed = seed;
    }

    public Map<String, TeamState> initTeams(AuctionMode mode, int megaPurseLakhs) {
        Map<String, TeamState> map = new LinkedHashMap<>();
        for (TeamTemplate tpl : seed.getAllTeamTemplates()) {
            TeamState ts = new TeamState();
            ts.setCode(tpl.getCode());
            ts.setName(tpl.getName());
            ts.setCity(tpl.getCity());
            ts.setC1(tpl.getC1());
            ts.setC2(tpl.getC2());
            ts.setCaptainId(tpl.getCap());

            if (mode == AuctionMode.MINI) {
                ts.setPurse(tpl.getPurse());
                ts.setRtmCards(0);
                if (tpl.getSquad() != null) {
                    for (List<Object> row : tpl.getSquad()) {
                        String pid = String.valueOf(row.get(0));
                        int fee = ((Number) row.get(1)).intValue();
                        ts.getSquad().add(new SquadEntry(pid, fee, true, false));
                    }
                }
            } else {
                ts.setPurse(megaPurseLakhs);
                ts.setRtmCards(6);
            }
            map.put(ts.getCode(), ts);
        }
        return map;
    }

    public void autoRetainForBots(RoomState room) {
        for (TeamState team : room.getTeams().values()) {
            if (!team.isHuman() && !team.isRetentionDone()) {
                TeamTemplate tpl = seed.getTeamTemplate(team.getCode());
                List<String> candidates = new ArrayList<>();
                if (tpl != null && tpl.getSquad() != null) {
                    List<String> ids = new ArrayList<>();
                    for (List<Object> row : tpl.getSquad()) {
                        ids.add(String.valueOf(row.get(0)));
                    }
                    ids.sort((a, b) -> {
                        PlayerTemplate pa = seed.getPlayer(a);
                        PlayerTemplate pb = seed.getPlayer(b);
                        int qa = pa != null ? pa.getRating() : 0;
                        int qb = pb != null ? pb.getRating() : 0;
                        if (a.equals(team.getCaptainId())) qa += 6;
                        if (b.equals(team.getCaptainId())) qb += 6;
                        return Integer.compare(qb, qa);
                    });
                    int keepTarget = 3 + ThreadLocalRandom.current().nextInt(3); // 3 to 5
                    for (String id : ids) {
                        if (candidates.size() >= keepTarget) break;
                        PlayerTemplate p = seed.getPlayer(id);
                        if (p != null && p.getRating() >= 76) {
                            candidates.add(id);
                        }
                    }
                }
                applyRetention(room, team, candidates, Map.of());
            }
        }
    }

    public String applyRetention(RoomState room, TeamState team, List<String> playerIds, Map<String, Integer> customOffers) {
        if (playerIds.size() > 5) {
            return "You can keep at most 5 players.";
        }
        TeamTemplate tpl = seed.getTeamTemplate(team.getCode());
        Set<String> validPool = new HashSet<>();
        if (tpl != null && tpl.getSquad() != null) {
            for (List<Object> row : tpl.getSquad()) {
                validPool.add(String.valueOf(row.get(0)));
            }
        }

        int totalCost = 0;
        int cappedIdx = 0;
        List<SquadEntry> retained = new ArrayList<>();
        Set<String> keptSet = new HashSet<>();

        for (String pid : playerIds) {
            if (!validPool.contains(pid) || !keptSet.add(pid)) {
                return "Invalid retention selection.";
            }
            PlayerTemplate p = seed.getPlayer(pid);
            if (p == null) continue;
            int cost;
            if (p.isCapped()) {
                cost = CAPPED_RETENTION_COSTS[Math.min(cappedIdx, CAPPED_RETENTION_COSTS.length - 1)];
                cappedIdx++;
                if (p.getRating() >= 87 && cost < 1400 && customOffers.containsKey(pid)) {
                    cost = Math.max(cost, customOffers.get(pid));
                } else if (p.getRating() >= 88 && cost < 1100 && !customOffers.containsKey(pid)) {
                    // Star player asks for a fair slot if pushed down too far
                    cost = 1400;
                }
            } else {
                cost = UNCAPPED_RETENTION_COST;
            }
            totalCost += cost;
            retained.add(new SquadEntry(pid, cost, true, false));
        }

        int purse = room.getMegaPurseLakhs() - totalCost;
        if (purse < MIN_SQUAD * MIN_BASE_RESERVE_PER_SLOT) {
            return "Not enough purse remaining after retentions.";
        }

        team.setSquad(retained);
        team.setPurse(purse);
        team.setRtmCards(Math.min(3, Math.max(0, 6 - retained.size())));
        team.getReleasedPlayerIds().clear();
        for (String pid : validPool) {
            if (!keptSet.contains(pid)) {
                team.getReleasedPlayerIds().add(pid);
            }
        }
        team.setRetentionDone(true);
        return null;
    }

    public int retentionAskPrice(PlayerTemplate p, int slotCost) {
        if (p == null || !p.isCapped()) return UNCAPPED_RETENTION_COST;
        if (p.getRating() >= 89 && slotCost < 1400) return 1800;
        if (p.getRating() >= 86 && slotCost < 1100) return 1400;
        return slotCost;
    }

    public void buildAuctionLots(RoomState room) {
        Set<String> alreadyInSquad = new HashSet<>();
        Map<String, String> releasingTeamByPlayer = new HashMap<>();
        for (TeamState t : room.getTeams().values()) {
            for (SquadEntry se : t.getSquad()) {
                alreadyInSquad.add(se.getPlayerId());
            }
            for (String relId : t.getReleasedPlayerIds()) {
                releasingTeamByPlayer.put(relId, t.getCode());
            }
        }

        Map<String, List<PlayerTemplate>> bySet = new LinkedHashMap<>();
        for (String setCode : seed.getSets()) {
            bySet.put(setCode, new ArrayList<>());
        }
        List<PlayerTemplate> overflow = new ArrayList<>();

        for (PlayerTemplate p : seed.getAllPlayers()) {
            if (alreadyInSquad.contains(p.getId())) continue;
            String setCode = p.getSet();
            if (setCode == null || !bySet.containsKey(setCode)) {
                // Released star from Mega auction gets placed into a marquee/top set by role
                setCode = inferMegaSet(p);
            }
            List<PlayerTemplate> bucket = bySet.get(setCode);
            if (bucket != null) {
                bucket.add(p);
            } else {
                overflow.add(p);
            }
        }

        List<AuctionLot> lots = new ArrayList<>();
        int idx = 0;
        for (Map.Entry<String, List<PlayerTemplate>> entry : bySet.entrySet()) {
            List<PlayerTemplate> group = entry.getValue();
            Collections.shuffle(group);
            for (PlayerTemplate p : group) {
                AuctionLot lot = new AuctionLot(idx++, p.getId(), entry.getKey());
                lot.setRtmTeamCode(releasingTeamByPlayer.get(p.getId()));
                lots.add(lot);
            }
        }
        Collections.shuffle(overflow);
        for (PlayerTemplate p : overflow) {
            AuctionLot lot = new AuctionLot(idx++, p.getId(), "LATE");
            lot.setRtmTeamCode(releasingTeamByPlayer.get(p.getId()));
            lots.add(lot);
        }

        room.setLots(lots);
        room.setUnsoldLots(new ArrayList<>());
        room.setCurrentLotIndex(-1);
        room.setAcceleratedPrompted(false);
        room.setAcceleratedMode(false);
        room.setFinalUnsoldRound(false);
    }

    private String inferMegaSet(PlayerTemplate p) {
        if (!p.isCapped()) {
            return switch (p.getRole()) {
                case "BAT" -> "UBA1";
                case "WK" -> "UWK1";
                case "AR" -> "UAL1";
                default -> "UFA1";
            };
        }
        if ("BAT".equals(p.getRole())) return "BA1";
        if ("WK".equals(p.getRole())) return "WK1";
        if ("AR".equals(p.getRole())) return "AL1";
        return "s".equals(p.getStyle()) ? "SP1" : "FA1";
    }

    public int nextBidAmount(int currentBid, int basePrice, String highestBidderTeam) {
        if (highestBidderTeam == null || currentBid <= 0) {
            return basePrice;
        }
        int inc;
        if (currentBid < 100) {
            inc = 5;
        } else if (currentBid < 200) {
            inc = 10;
        } else if (currentBid < 1000) {
            inc = 20;
        } else {
            inc = 25;
        }
        return currentBid + inc;
    }

    public int requiredReserveAfterSigning(TeamState team) {
        int nextSize = team.getSquad().size() + 1;
        int remainingToMin = Math.max(0, MIN_SQUAD - nextSize);
        return remainingToMin * MIN_BASE_RESERVE_PER_SLOT;
    }

    public String validateBid(RoomState room, TeamState team, PlayerTemplate player, int bidAmount) {
        if (team.isPassed()) {
            return "You passed on this player.";
        }
        if (team.getCode().equals(room.getHighestBidderTeam())) {
            return "You already hold the highest bid.";
        }
        if (team.getSquad().size() >= MAX_SQUAD) {
            return "Your squad is already full (25/25).";
        }
        if (player.isOverseas() && seed.countOverseas(team) >= MAX_OVERSEAS) {
            return "Overseas limit reached (8/8).";
        }
        int reserve = requiredReserveAfterSigning(team);
        if (team.getPurse() - bidAmount < reserve) {
            return "Must keep " + SeedDataService.formatMoney(reserve) + " for minimum 18-player squad.";
        }
        return null;
    }

    public void prepareLotForAuction(RoomState room, AuctionLot lot) {
        PlayerTemplate p = seed.getPlayer(lot.getPlayerId());
        room.setCurrentBid(p.getBasePrice());
        room.setHighestBidderTeam(null);
        room.setLastOutbidTeam(null);
        for (TeamState t : room.getTeams().values()) {
            t.setPassed(false);
            if (!t.isHuman()) {
                int maxVal = computeBotValuation(room, t, p);
                t.setBotMaxBidForLot(maxVal);
                t.setBotNextBidAtMs(System.currentTimeMillis() + randomDelayMs(room.getSpeed(), 700, 1900));
            }
        }
        room.setStage(AuctionStage.BIDDING);
        room.setStageDeadlineMs(System.currentTimeMillis() + scaledMs(room.getBidTimerSec() * 1000L, room.getSpeed()));
    }

    public long scaledMs(long baseMs, double speed) {
        double s = Math.max(0.5, Math.min(3.0, speed));
        return Math.max(400L, Math.round(baseMs / s));
    }

    private long randomDelayMs(double speed, int minMs, int maxMs) {
        long raw = ThreadLocalRandom.current().nextInt(minMs, maxMs + 1);
        return scaledMs(raw, speed);
    }

    public int computeBotValuation(RoomState room, TeamState team, PlayerTemplate p) {
        if (team.getSquad().size() >= MAX_SQUAD) return 0;
        if (p.isOverseas() && seed.countOverseas(team) >= MAX_OVERSEAS) return 0;

        int reserve = requiredReserveAfterSigning(team);
        int maxAffordable = team.getPurse() - reserve;
        if (maxAffordable < p.getBasePrice()) return 0;

        // Base fair market curve from rating q (47..92)
        double q = p.getRating();
        double baseMarket;
        if (q >= 88) baseMarket = 1700 + (q - 88) * 280;
        else if (q >= 84) baseMarket = 1050 + (q - 84) * 160;
        else if (q >= 79) baseMarket = 520 + (q - 79) * 105;
        else if (q >= 73) baseMarket = 200 + (q - 73) * 52;
        else if (q >= 66) baseMarket = 75 + (q - 66) * 18;
        else baseMarket = 30 + Math.max(0, q - 55) * 4;

        // Role need multiplier
        int roleCount = seed.countRole(team, p.getRole());
        int targetRole = switch (p.getRole()) {
            case "BAT" -> 6;
            case "WK" -> 3;
            case "AR" -> 5;
            default -> 7; // BOWL
        };
        double needFactor = roleCount < targetRole ? 1.15 : (roleCount >= targetRole + 2 ? 0.55 : 0.85);

        // Indian players are slightly scarcer / valuable when overseas slots get tight
        if (!p.isOverseas() && seed.countOverseas(team) >= 6) {
            needFactor *= 1.15;
        }

        // Difficulty scaling
        double diffMult = switch (room.getDifficulty()) {
            case EASY -> 0.80;
            case NORMAL -> 1.00;
            case TOUGH -> 1.16;
        };

        // Purse pressure factor
        int slotsLeft = Math.max(1, MIN_SQUAD - team.getSquad().size());
        double avgPerSlot = (double) team.getPurse() / slotsLeft;
        double purseFactor = Math.min(1.35, Math.max(0.45, avgPerSlot / 250.0));
        if (team.getPurse() > 3500 && q >= 82) {
            purseFactor = Math.max(purseFactor, 1.25);
        }

        // Small per-team random taste variance (+/- 18%)
        double noise = 0.82 + ThreadLocalRandom.current().nextDouble() * 0.36;
        int rawVal = (int) Math.round(baseMarket * needFactor * diffMult * purseFactor * noise);

        // Round to valid increment feel and cap by maxAffordable
        rawVal = Math.min(rawVal, maxAffordable);
        if (rawVal < p.getBasePrice()) {
            // Even low-rated players might get picked at base price if team needs numbers
            if (team.getSquad().size() < MIN_SQUAD && ThreadLocalRandom.current().nextDouble() < 0.35) {
                return p.getBasePrice();
            }
            return 0;
        }
        return rawVal;
    }

    public boolean processBotBids(RoomState room, long nowMs) {
        if (!room.isAiBotsEnabled()) return false;
        AuctionLot lot = room.getCurrentLot();
        if (lot == null) return false;
        if (room.getStage() != AuctionStage.BIDDING
                && room.getStage() != AuctionStage.CALL_1
                && room.getStage() != AuctionStage.CALL_2
                && room.getStage() != AuctionStage.FINAL_CALL) {
            return false;
        }

        PlayerTemplate player = seed.getPlayer(lot.getPlayerId());
        int nextAmount = nextBidAmount(room.getCurrentBid(), player.getBasePrice(), room.getHighestBidderTeam());

        List<TeamState> readyBots = new ArrayList<>();
        for (TeamState t : room.getTeams().values()) {
            if (t.isHuman() || t.isPassed()) continue;
            if (t.getCode().equals(room.getHighestBidderTeam())) continue;
            if (t.getBotMaxBidForLot() >= nextAmount && validateBid(room, t, player, nextAmount) == null) {
                if (nowMs >= t.getBotNextBidAtMs()) {
                    readyBots.add(t);
                }
            }
        }

        if (readyBots.isEmpty()) return false;

        // Pick one ready bot (prefer higher max valuation with slight randomness)
        readyBots.sort((a, b) -> Integer.compare(b.getBotMaxBidForLot(), a.getBotMaxBidForLot()));
        TeamState bidder = readyBots.get(0);
        if (readyBots.size() > 1 && ThreadLocalRandom.current().nextBoolean()) {
            bidder = readyBots.get(ThreadLocalRandom.current().nextInt(Math.min(readyBots.size(), 3)));
        }

        placeBidInternal(room, bidder, player, nextAmount);
        // Push other bots' next bid check out slightly so it looks natural
        for (TeamState t : room.getTeams().values()) {
            if (!t.isHuman() && !t.getCode().equals(bidder.getCode())) {
                t.setBotNextBidAtMs(nowMs + randomDelayMs(room.getSpeed(), 650, 1750));
            }
        }
        return true;
    }

    public String placeBid(RoomState room, String teamCode) {
        AuctionLot lot = room.getCurrentLot();
        if (lot == null) return "No active player on the block.";
        if (room.getStage() != AuctionStage.BIDDING
                && room.getStage() != AuctionStage.CALL_1
                && room.getStage() != AuctionStage.CALL_2
                && room.getStage() != AuctionStage.FINAL_CALL) {
            return "Bidding is not open right now.";
        }
        TeamState team = room.getTeams().get(teamCode);
        if (team == null) return "Invalid team.";

        PlayerTemplate player = seed.getPlayer(lot.getPlayerId());
        int nextAmount = nextBidAmount(room.getCurrentBid(), player.getBasePrice(), room.getHighestBidderTeam());
        String err = validateBid(room, team, player, nextAmount);
        if (err != null) return err;

        placeBidInternal(room, team, player, nextAmount);
        return null;
    }

    private void placeBidInternal(RoomState room, TeamState team, PlayerTemplate player, int amount) {
        room.setLastOutbidTeam(room.getHighestBidderTeam());
        room.setHighestBidderTeam(team.getCode());
        room.setCurrentBid(amount);
        room.setStage(AuctionStage.BIDDING);
        room.setStageDeadlineMs(System.currentTimeMillis() + scaledMs(room.getBidTimerSec() * 1000L, room.getSpeed()));
        room.addEvent("BID", team.getCode(), player.getId(), amount,
                team.getCode() + " bids " + SeedDataService.formatMoney(amount) + " for " + player.getName());
    }

    public void finalizeSale(RoomState room, String winningTeamCode, int price, boolean viaRtm) {
        AuctionLot lot = room.getCurrentLot();
        if (lot == null) return;
        PlayerTemplate player = seed.getPlayer(lot.getPlayerId());
        TeamState winner = room.getTeams().get(winningTeamCode);
        if (winner == null) return;

        winner.setPurse(winner.getPurse() - price);
        winner.getSquad().add(new SquadEntry(player.getId(), price, false, true));
        if (viaRtm) {
            winner.setRtmCards(Math.max(0, winner.getRtmCards() - 1));
        }

        lot.setStatus("SOLD");
        lot.setSoldToTeam(winner.getCode());
        lot.setSoldPrice(price);

        if (price > room.getHighestSalePrice()) {
            room.setHighestSalePrice(price);
            room.setHighestSalePlayerId(player.getId());
            room.setHighestSaleTeam(winner.getCode());
        }

        room.setStage(AuctionStage.SOLD);
        room.setStageDeadlineMs(System.currentTimeMillis() + scaledMs(room.getRestTimerSec() * 1000L, room.getSpeed()));
        String prefix = viaRtm ? "RTM! " : "SOLD! ";
        room.addEvent(viaRtm ? "RTM" : "SOLD", winner.getCode(), player.getId(), price,
                prefix + player.getName() + " to " + winner.getCode() + " for " + SeedDataService.formatMoney(price));
    }

    public void markUnsold(RoomState room) {
        AuctionLot lot = room.getCurrentLot();
        if (lot == null) return;
        PlayerTemplate player = seed.getPlayer(lot.getPlayerId());
        lot.setStatus("UNSOLD");
        room.getUnsoldLots().add(lot);
        room.setStage(AuctionStage.UNSOLD);
        room.setStageDeadlineMs(System.currentTimeMillis() + scaledMs(Math.max(2500L, room.getRestTimerSec() * 700L), room.getSpeed()));
        room.addEvent("UNSOLD", null, player.getId(), 0, player.getName() + " goes UNSOLD");
    }

    public void autoFillShortSquads(RoomState room) {
        // Collect unsold players sorted by rating descending
        List<PlayerTemplate> pool = new ArrayList<>();
        Set<String> owned = new HashSet<>();
        for (TeamState t : room.getTeams().values()) {
            for (SquadEntry se : t.getSquad()) owned.add(se.getPlayerId());
        }
        for (PlayerTemplate p : seed.getAllPlayers()) {
            if (!owned.contains(p.getId())) pool.add(p);
        }
        pool.sort((a, b) -> Integer.compare(b.getRating(), a.getRating()));

        for (TeamState t : room.getTeams().values()) {
            while (t.getSquad().size() < MIN_SQUAD) {
                PlayerTemplate pick = null;
                for (PlayerTemplate p : pool) {
                    if (owned.contains(p.getId())) continue;
                    if (p.isOverseas() && seed.countOverseas(t) >= MAX_OVERSEAS) continue;
                    int cost = Math.min(p.getBasePrice(), MIN_BASE_RESERVE_PER_SLOT);
                    int neededAfter = Math.max(0, MIN_SQUAD - (t.getSquad().size() + 1)) * MIN_BASE_RESERVE_PER_SLOT;
                    if (t.getPurse() - cost >= neededAfter) {
                        pick = p;
                        break;
                    }
                }
                if (pick == null) break;
                int price = Math.min(pick.getBasePrice(), Math.max(MIN_BASE_RESERVE_PER_SLOT, t.getPurse() - Math.max(0, MIN_SQUAD - (t.getSquad().size() + 1)) * MIN_BASE_RESERVE_PER_SLOT));
                t.setPurse(Math.max(0, t.getPurse() - price));
                t.getSquad().add(new SquadEntry(pick.getId(), price, false, false));
                owned.add(pick.getId());
            }
        }
    }

    public void buildAcceleratedLots(RoomState room, boolean fullAuction) {
        if (fullAuction) {
            room.setAcceleratedMode(false);
            room.setPhase(RoomPhase.PLAY);
            return;
        }
        // Keep everything already processed (<= currentLotIndex), then replace remaining lots with nominated players
        int cut = Math.max(0, room.getCurrentLotIndex() + 1);
        List<AuctionLot> prefix = new ArrayList<>(room.getLots().subList(0, Math.min(cut, room.getLots().size())));
        List<AuctionLot> remaining = new ArrayList<>(room.getLots().subList(Math.min(cut, room.getLots().size()), room.getLots().size()));

        // Bots nominate top players based on their squad gaps
        Map<String, List<String>> nominations = new LinkedHashMap<>();
        for (TeamState t : room.getTeams().values()) {
            List<String> picks = t.isHuman() ? t.getAcceleratedPicks() : pickBotAcceleratedPlayers(t, remaining);
            for (String pid : picks) {
                nominations.computeIfAbsent(pid, k -> new ArrayList<>()).add(t.getCode());
            }
        }

        List<AuctionLot> nextLots = new ArrayList<>(prefix);
        int idx = nextLots.size();
        for (AuctionLot lot : remaining) {
            List<String> noms = nominations.get(lot.getPlayerId());
            if (noms != null && !noms.isEmpty()) {
                lot.setIndex(idx++);
                lot.setNominatedBy(noms);
                nextLots.add(lot);
            }
        }
        room.setLots(nextLots);
        room.setAcceleratedMode(true);
        room.setPhase(RoomPhase.PLAY);
        room.addEvent("PHASE", null, null, 0, "Accelerated round begins with " + (nextLots.size() - prefix.size()) + " nominated players!");
    }

    private List<String> pickBotAcceleratedPlayers(TeamState team, List<AuctionLot> remaining) {
        List<AuctionLot> sorted = new ArrayList<>(remaining);
        sorted.sort((a, b) -> {
            PlayerTemplate pa = seed.getPlayer(a.getPlayerId());
            PlayerTemplate pb = seed.getPlayer(b.getPlayerId());
            return Integer.compare(pb != null ? pb.getRating() : 0, pa != null ? pa.getRating() : 0);
        });
        List<String> picks = new ArrayList<>();
        for (AuctionLot lot : sorted) {
            if (picks.size() >= 15) break;
            PlayerTemplate p = seed.getPlayer(lot.getPlayerId());
            if (p == null) continue;
            if (p.isOverseas() && seed.countOverseas(team) >= MAX_OVERSEAS) continue;
            picks.add(p.getId());
        }
        return picks;
    }

    public TradeOffer evaluateAndProcessTrade(RoomState room, String fromCode, String toCode,
                                            List<String> offerIds, List<String> askIds, int cashLakhs) {
        TeamState from = room.getTeams().get(fromCode);
        TeamState to = room.getTeams().get(toCode);
        TradeOffer offer = new TradeOffer();
        offer.setId(UUID.randomUUID().toString().substring(0, 8));
        offer.setFromTeam(fromCode);
        offer.setToTeam(toCode);
        offer.setOfferPlayerIds(offerIds != null ? offerIds : List.of());
        offer.setAskPlayerIds(askIds != null ? askIds : List.of());
        offer.setCashLakhs(cashLakhs);
        offer.setCreatedAtMs(System.currentTimeMillis());

        if (from == null || to == null || fromCode.equals(toCode)) {
            offer.setStatus("REJECTED");
            offer.setMessage("Invalid teams for trade.");
            return offer;
        }
        if (from.getTradesUsed() >= 3 || to.getTradesUsed() >= 3) {
            offer.setStatus("REJECTED");
            offer.setMessage("Maximum 3 trades per team reached.");
            return offer;
        }
        if (offer.getOfferPlayerIds().size() > 3 || offer.getAskPlayerIds().size() > 3) {
            offer.setStatus("REJECTED");
            offer.setMessage("Up to 3 players each way per trade.");
            return offer;
        }
        if (offer.getOfferPlayerIds().isEmpty() && offer.getAskPlayerIds().isEmpty()) {
            offer.setStatus("REJECTED");
            offer.setMessage("Select at least one player to trade.");
            return offer;
        }
        if (from.getPurse() - cashLakhs < 0 || to.getPurse() + cashLakhs < 0) {
            offer.setStatus("REJECTED");
            offer.setMessage("Not enough purse for that cash adjustment.");
            return offer;
        }

        // Verify ownership
        for (String pid : offer.getOfferPlayerIds()) {
            if (from.getSquad().stream().noneMatch(s -> s.getPlayerId().equals(pid))) {
                offer.setStatus("REJECTED");
                offer.setMessage("Offered player is not in your squad.");
                return offer;
            }
        }
        for (String pid : offer.getAskPlayerIds()) {
            if (to.getSquad().stream().noneMatch(s -> s.getPlayerId().equals(pid))) {
                offer.setStatus("REJECTED");
                offer.setMessage("Requested player is not in " + toCode + "'s squad.");
                return offer;
            }
        }

        if (to.isHuman()) {
            offer.setStatus("PENDING");
            offer.setMessage("Offer sent to " + toCode + ".");
            room.getTrades().add(offer);
            room.addEvent("TRADE", fromCode, null, cashLakhs, fromCode + " sent a trade offer to " + toCode);
            return offer;
        }

        // AI evaluation
        if (to.getBotPoorTradeCount() >= 4) {
            offer.setStatus("REJECTED");
            offer.setMessage(to.getCode() + " has left the negotiating table after too many low offers.");
            return offer;
        }

        for (String pid : offer.getAskPlayerIds()) {
            if (pid.equals(to.getCaptainId())) {
                offer.setStatus("REJECTED");
                offer.setMessage(to.getCode() + " will not trade away captain " + seed.getPlayer(pid).getName() + ".");
                return offer;
            }
            PlayerTemplate p = seed.getPlayer(pid);
            if (p != null && p.getRating() >= 86 && offer.getOfferPlayerIds().isEmpty()) {
                offer.setStatus("REJECTED");
                offer.setMessage(to.getCode() + " will not sell star player " + p.getName() + " for cash alone.");
                return offer;
            }
        }

        int offerVal = cashLakhs;
        for (String pid : offer.getOfferPlayerIds()) {
            PlayerTemplate p = seed.getPlayer(pid);
            offerVal += (p != null ? p.getRating() * 14 : 300);
        }
        int askVal = 0;
        for (String pid : offer.getAskPlayerIds()) {
            PlayerTemplate p = seed.getPlayer(pid);
            askVal += (p != null ? p.getRating() * 15 + (p.getRating() >= 85 ? 250 : 0) : 350);
        }

        if (offerVal >= askVal) {
            executeTrade(room, offer);
            offer.setStatus("ACCEPTED");
            offer.setMessage(to.getCode() + " accepted the trade!");
        } else {
            to.setBotPoorTradeCount(to.getBotPoorTradeCount() + 1);
            int gap = askVal - offerVal;
            offer.setStatus("REJECTED");
            offer.setMessage(to.getCode() + " declined. They value their side ~"
                    + SeedDataService.formatMoney(Math.max(50, gap)) + " higher.");
        }
        room.getTrades().add(offer);
        return offer;
    }

    public String respondToTrade(RoomState room, String tradeId, String teamCode, boolean accept) {
        TradeOffer offer = room.getTrades().stream()
                .filter(t -> t.getId().equals(tradeId))
                .findFirst().orElse(null);
        if (offer == null || !"PENDING".equals(offer.getStatus())) return "Trade offer no longer active.";
        if (!offer.getToTeam().equals(teamCode)) return "Not your trade offer.";
        if (accept) {
            executeTrade(room, offer);
            offer.setStatus("ACCEPTED");
            offer.setMessage("Trade completed!");
        } else {
            offer.setStatus("REJECTED");
            offer.setMessage(teamCode + " declined the offer.");
        }
        return null;
    }

    private void executeTrade(RoomState room, TradeOffer offer) {
        TeamState from = room.getTeams().get(offer.getFromTeam());
        TeamState to = room.getTeams().get(offer.getToTeam());

        List<SquadEntry> movingOut = new ArrayList<>();
        from.getSquad().removeIf(se -> {
            if (offer.getOfferPlayerIds().contains(se.getPlayerId())) {
                movingOut.add(se);
                return true;
            }
            return false;
        });

        List<SquadEntry> movingIn = new ArrayList<>();
        to.getSquad().removeIf(se -> {
            if (offer.getAskPlayerIds().contains(se.getPlayerId())) {
                movingIn.add(se);
                return true;
            }
            return false;
        });

        // Fee transfers with the player (plus any net cash)
        int feeOut = movingOut.stream().mapToInt(SquadEntry::getPriceLakhs).sum();
        int feeIn = movingIn.stream().mapToInt(SquadEntry::getPriceLakhs).sum();
        from.setPurse(from.getPurse() + feeOut - feeIn - offer.getCashLakhs());
        to.setPurse(to.getPurse() + feeIn - feeOut + offer.getCashLakhs());

        from.getSquad().addAll(movingIn);
        to.getSquad().addAll(movingOut);
        from.setTradesUsed(from.getTradesUsed() + 1);
        to.setTradesUsed(to.getTradesUsed() + 1);
        room.addEvent("TRADE", from.getCode(), null, offer.getCashLakhs(),
                "TRADE COMPLETED: " + from.getCode() + " & " + to.getCode() + " swapped players!");
    }
}

