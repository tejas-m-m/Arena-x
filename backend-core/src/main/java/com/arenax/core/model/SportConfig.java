package com.arenax.core.model;

import java.util.ArrayList;
import java.util.List;

/** Sport rule configuration controlling score units, increments, periods, and positions. */
public class SportConfig {
    private String id;
    private String name;
    private String scoreUnit;
    private List<Integer> increments = new ArrayList<>();
    private List<String> periods = new ArrayList<>();
    private List<String> quickEvents = new ArrayList<>();
    private List<String> positions = new ArrayList<>();

    public SportConfig() {}

    public SportConfig(String id, String name, String scoreUnit, List<Integer> increments,
                       List<String> periods, List<String> quickEvents, List<String> positions) {
        this.id = id;
        this.name = name;
        this.scoreUnit = scoreUnit;
        this.increments = new ArrayList<>(increments);
        this.periods = new ArrayList<>(periods);
        this.quickEvents = new ArrayList<>(quickEvents);
        this.positions = new ArrayList<>(positions);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getScoreUnit() { return scoreUnit; }
    public void setScoreUnit(String scoreUnit) { this.scoreUnit = scoreUnit; }
    public List<Integer> getIncrements() { return increments; }
    public void setIncrements(List<Integer> increments) { this.increments = increments; }
    public List<String> getPeriods() { return periods; }
    public void setPeriods(List<String> periods) { this.periods = periods; }
    public List<String> getQuickEvents() { return quickEvents; }
    public void setQuickEvents(List<String> quickEvents) { this.quickEvents = quickEvents; }
    public List<String> getPositions() { return positions; }
    public void setPositions(List<String> positions) { this.positions = positions; }
}
