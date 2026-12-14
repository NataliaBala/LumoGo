package pl.lumogo.backend.service;

import java.util.Locale;

public enum TemperatureUnit {
    C,
    F;

    public static TemperatureUnit fromPreference(String value) {
        if (value == null || value.isBlank()) {
            return C;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Jednostka temperatury musi mieć wartość C albo F");
        }
    }

    public double convertFromCelsius(double celsius) {
        return this == F ? celsius * 9.0 / 5.0 + 32.0 : celsius;
    }

    public String symbol() {
        return this == C ? "°C" : "°F";
    }
}
