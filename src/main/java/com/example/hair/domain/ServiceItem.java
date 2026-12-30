package com.example.hair.domain;

public final class ServiceItem {
    private final int id;
    private final String name;
    private final int durationMinutes;
    private final int priceFen;

    public ServiceItem(int id, String name, int durationMinutes, int priceFen) {
        this.id = id;
        this.name = name;
        this.durationMinutes = durationMinutes;
        this.priceFen = priceFen;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public int getPriceFen() {
        return priceFen;
    }
}
