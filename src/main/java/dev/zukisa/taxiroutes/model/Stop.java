package dev.zukisa.taxiroutes.model;

/** A taxi rank or stop. Coordinates are approximate and only used to draw the map. */
public record Stop(String id, String name, String area, double lat, double lon) {}
