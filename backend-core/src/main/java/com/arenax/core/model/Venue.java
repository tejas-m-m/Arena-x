package com.arenax.core.model;

import java.util.ArrayList;
import java.util.List;

/** Physical stadium or court facility. */
public class Venue {
    private String id;
    private String name;
    private String location;
    private int capacity;
    private List<String> sports = new ArrayList<>();
    private String status;

    public Venue() {}

    public Venue(String id, String name, String location, int capacity, List<String> sports, String status) {
        this.id = id;
        this.name = name;
        this.location = location;
        this.capacity = capacity;
        this.sports = new ArrayList<>(sports);
        this.status = status;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public List<String> getSports() { return sports; }
    public void setSports(List<String> sports) { this.sports = sports; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
