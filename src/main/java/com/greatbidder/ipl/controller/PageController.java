package com.greatbidder.ipl.controller;

import com.greatbidder.ipl.model.IplSeedData.TeamTemplate;
import com.greatbidder.ipl.model.RoomState;
import com.greatbidder.ipl.service.RoomManager;
import com.greatbidder.ipl.service.SeedDataService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PageController {
    private final SeedDataService seed;
    private final RoomManager roomManager;

    public PageController(SeedDataService seed, RoomManager roomManager) {
        this.seed = seed;
        this.roomManager = roomManager;
    }

    private void populateBase(Model model, String activeNav, String roomCode) {
        model.addAttribute("activeNav", activeNav);
        model.addAttribute("teams", seed.getAllTeamTemplates());
        model.addAttribute("sets", seed.getSets());
        model.addAttribute("roomCode", roomCode);
        if (roomCode != null) {
            RoomState r = roomManager.getRoom(roomCode);
            model.addAttribute("room", r);
        }
    }

    @GetMapping("/")
    public String home(Model model, @RequestParam(required = false) String team) {
        populateBase(model, "home", null);
        model.addAttribute("selectedTeam", team != null ? team : "CSK");
        model.addAttribute("allPlayers", seed.getAllPlayers());
        model.addAttribute("stats", roomManager.getGlobalStats());
        return "index";
    }

    @GetMapping("/friends")
    public String friends(Model model, @RequestParam(required = false) String code) {
        populateBase(model, "friends", code);
        return "friends";
    }

    @GetMapping("/join/{code}")
    public String joinCode(@PathVariable String code, Model model) {
        String upper = code.toUpperCase();
        populateBase(model, "friends", upper);
        model.addAttribute("joinCode", upper);
        return "friends";
    }

    @GetMapping("/retain/{code}")
    public String retain(@PathVariable String code, Model model) {
        String upper = code.toUpperCase();
        populateBase(model, "room", upper);
        if (roomManager.getRoom(upper) == null) return "redirect:/friends?code=" + upper;
        return "retain";
    }

    @GetMapping("/deals/{code}")
    public String deals(@PathVariable String code, Model model) {
        String upper = code.toUpperCase();
        populateBase(model, "room", upper);
        if (roomManager.getRoom(upper) == null) return "redirect:/friends?code=" + upper;
        return "deals";
    }

    @GetMapping("/room/{code}")
    public String room(@PathVariable String code, Model model) {
        String upper = code.toUpperCase();
        populateBase(model, "room", upper);
        if (roomManager.getRoom(upper) == null) return "redirect:/friends?code=" + upper;
        return "room";
    }

    @GetMapping("/squad")
    public String defaultSquad(@RequestParam(required = false) String room, Model model) {
        if (room != null && !room.isBlank()) return "redirect:/squad/" + room.toUpperCase();
        populateBase(model, "squad", null);
        model.addAttribute("teamTemplate", seed.getTeamTemplate("CSK"));
        return "squad";
    }

    @GetMapping("/squad/{code}")
    public String roomSquad(@PathVariable String code, @RequestParam(required = false) String team, Model model) {
        String upper = code.toUpperCase();
        populateBase(model, "squad", upper);
        model.addAttribute("focusTeam", team);
        return "squad";
    }

    @GetMapping("/teams")
    public String teams(@RequestParam(required = false) String room, Model model) {
        populateBase(model, "teams", room != null ? room.toUpperCase() : null);
        return "teams";
    }

    @GetMapping("/team/{teamCode}")
    public String singleTeam(@PathVariable String teamCode, @RequestParam(required = false) String room, Model model) {
        String upperTeam = teamCode.toUpperCase();
        TeamTemplate tpl = seed.getTeamTemplate(upperTeam);
        if (tpl == null) return "redirect:/teams";
        populateBase(model, "teams", room != null ? room.toUpperCase() : null);
        model.addAttribute("teamTemplate", tpl);
        return "squad";
    }

    @GetMapping("/players")
    public String players(@RequestParam(required = false) String room, Model model) {
        populateBase(model, "players", room != null ? room.toUpperCase() : null);
        model.addAttribute("allPlayers", seed.getAllPlayers());
        return "players";
    }

    @GetMapping("/season")
    public String seasonDefault(@RequestParam(required = false) String room, Model model) {
        if (room != null && !room.isBlank()) return "redirect:/season/" + room.toUpperCase();
        populateBase(model, "season", null);
        return "season";
    }

    @GetMapping("/season/{code}")
    public String season(@PathVariable String code, Model model) {
        String upper = code.toUpperCase();
        populateBase(model, "season", upper);
        if (roomManager.getRoom(upper) == null) return "redirect:/";
        return "season";
    }

    @GetMapping("/how-to-play")
    public String howToPlay(Model model) {
        populateBase(model, "home", null);
        return "how-to-play";
    }
}

