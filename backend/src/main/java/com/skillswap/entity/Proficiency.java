package com.skillswap.entity;
public enum Proficiency {
    BEGINNER(1), INTERMEDIATE(2), ADVANCED(4), EXPERT(5);
    private final int value;
    Proficiency(int value) { this.value = value; }
    public int value() { return value; }
    public static Proficiency fromValue(int value) {
        return switch (value) {
            case 1 -> BEGINNER;
            case 2, 3 -> INTERMEDIATE;
            case 4 -> ADVANCED;
            case 5 -> EXPERT;
            default -> throw new IllegalArgumentException("Invalid proficiency");
        };
    }
}
