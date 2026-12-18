package com.greatbidder.ipl.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.greatbidder.ipl.model.IplSeedData;
import com.greatbidder.ipl.model.IplSeedData.PlayerTemplate;
import com.greatbidder.ipl.model.IplSeedData.TeamTemplate;
import com.greatbidder.ipl.model.SquadEntry;
import com.greatbidder.ipl.model.TeamState;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

@Service
public class SeedDataService {
    private final ObjectMapper objectMapper;
    private IplSeedData seedData;
    private final Map<String, TeamTemplate> teamsByCode = new LinkedHashMap<>();
    private final Map<String, PlayerTemplate> playersById = new LinkedHashMap<>();
    private List<String> sets = List.of();

    public SeedDataService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() throws IOException {
        ClassPathResource resource = new ClassPathResource("data/ipl-data.json");
        try (InputStream is = resource.getInputStream()) {
            this.seedData = objectMapper.readValue(is, IplSeedData.class);
        }
        if (seedData.getTeams() != null) {
            for (TeamTemplate t : seedData.getTeams()) {
                teamsByCode.put(t.getCode(), t);
            }
        }
        if (seedData.getPlayers() != null) {
            for (PlayerTemplate p : seedData.getPlayers()) {
                playersById.put(p.getId(), p);
            }
        }
        if (seedData.getSets() != null) {
            this.sets = List.copyOf(seedData.getSets());
        }
    }

    public List<TeamTemplate> getAllTeamTemplates() {
        return seedData.getTeams();
    }

    public TeamTemplate getTeamTemplate(String code) {
        return teamsByCode.get(code);
    }

    public Collection<PlayerTemplate> getAllPlayers() {
        return playersById.values();
    }

    public PlayerTemplate getPlayer(String id) {
        return playersById.get(id);
    }

    public List<String> getSets() {
        return sets;
    }

    public int countOverseas(TeamState team) {
        int count = 0;
        for (SquadEntry entry : team.getSquad()) {
            PlayerTemplate p = playersById.get(entry.getPlayerId());
            if (p != null && p.isOverseas()) {
                count++;
            }
        }
        return count;
    }

    public int countRole(TeamState team, String role) {
        int count = 0;
        for (SquadEntry entry : team.getSquad()) {
            PlayerTemplate p = playersById.get(entry.getPlayerId());
            if (p != null && role.equals(p.getRole())) {
                count++;
            }
        }
        return count;
    }

    public static String formatMoney(int lakhs) {
        if (lakhs >= 100) {
            double cr = lakhs / 100.0;
            if (Math.abs(cr - Math.round(cr)) < 0.001) {
                return "₹" + Math.round(cr) + " cr";
            }
            return String.format(Locale.US, "₹%.2f cr", cr).replaceAll("0+ cr$", " cr").replace(". cr", " cr");
        }
        return "₹" + lakhs + " L";
    }
}

