package com.greatbidder.ipl.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class IplSeedData {
    @JsonProperty("TEAMS")
    private List<TeamTemplate> teams;

    @JsonProperty("SETS")
    private List<String> sets;

    @JsonProperty("PLAYERS")
    private List<PlayerTemplate> players;

    public List<TeamTemplate> getTeams() { return teams; }
    public void setTeams(List<TeamTemplate> teams) { this.teams = teams; }
    public List<String> getSets() { return sets; }
    public void setSets(List<String> sets) { this.sets = sets; }
    public List<PlayerTemplate> getPlayers() { return players; }
    public void setPlayers(List<PlayerTemplate> players) { this.players = players; }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TeamTemplate {
        private String code;
        private String name;
        private String city;
        private String c1;
        private String c2;
        private String cap;
        private int purse;
        private List<List<Object>> squad;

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
        public String getCap() { return cap; }
        public void setCap(String cap) { this.cap = cap; }
        public int getPurse() { return purse; }
        public void setPurse(int purse) { this.purse = purse; }
        public List<List<Object>> getSquad() { return squad; }
        public void setSquad(List<List<Object>> squad) { this.squad = squad; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PlayerTemplate {
        private String id;
        @JsonProperty("n")
        private String name;
        @JsonProperty("r")
        private String role;
        @JsonProperty("c")
        private String country;
        @JsonProperty("s")
        private String style;
        @JsonProperty("q")
        private int rating;
        private int cap;
        @JsonProperty("b")
        private int basePrice;
        private String set;
        private Integer was;
        private List<Object> real;

        public boolean isOverseas() {
            return !"IN".equalsIgnoreCase(country);
        }

        public boolean isCapped() {
            return cap == 1;
        }

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getCountry() { return country; }
        public void setCountry(String country) { this.country = country; }
        public String getStyle() { return style; }
        public void setStyle(String style) { this.style = style; }
        public int getRating() { return rating; }
        public void setRating(int rating) { this.rating = rating; }
        public int getCap() { return cap; }
        public void setCap(int cap) { this.cap = cap; }
        public int getBasePrice() { return basePrice; }
        public void setBasePrice(int basePrice) { this.basePrice = basePrice; }
        public String getSet() { return set; }
        public void setSet(String set) { this.set = set; }
        public Integer getWas() { return was; }
        public void setWas(Integer was) { this.was = was; }
        public List<Object> getReal() { return real; }
        public void setReal(List<Object> real) { this.real = real; }
    }
}

