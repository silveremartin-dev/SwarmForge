/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.*;
import org.swarmforge.client.util.I18nManager;

import java.util.Locale;

/**
 * Builds and updates the live meteorological overlay HUD for {@link WorldEditorPane}.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public final class WorldEditorWeatherOverlayHelper {

    private WorldEditorWeatherOverlayHelper() {
    }

    static VBox createWeatherOverlayPane(WorldEditorPane pane) {
        VBox box = new VBox(6);
        box.setPadding(new Insets(10, 14, 10, 14));
        box.setMinWidth(440);
        box.setPrefWidth(465);
        box.setMaxWidth(520);
        box.setMinHeight(Region.USE_PREF_SIZE);
        box.setMaxHeight(Region.USE_PREF_SIZE);
        box.getStyleClass().addAll("card-pane", "weather-hud-box");
        box.setPickOnBounds(false);
        box.setMouseTransparent(true);
        box.setVisible(pane.isSimulationMode && pane.isWeatherOverlayVisible);
        box.setManaged(pane.isSimulationMode && pane.isWeatherOverlayVisible);

        Label title = new Label();
        title.textProperty().bind(I18nManager.getInstance().createStringBinding("weather.info_overlay.title"));
        title.getStyleClass().add("weather-hud-title");
        title.setWrapText(true);
        title.setMinHeight(Region.USE_PREF_SIZE);
        title.setMaxWidth(Double.MAX_VALUE);

        pane.lblWeatherCoords = new Label("📍 Lat: -- • Lon: -- • Alt: --");
        pane.lblWeatherCoords.getStyleClass().add("bold-label");
        pane.lblWeatherCoords.setWrapText(true);
        pane.lblWeatherCoords.setMinHeight(Region.USE_PREF_SIZE);
        pane.lblWeatherCoords.setMaxWidth(Double.MAX_VALUE);

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(5);
        ColumnConstraints col0 = new ColumnConstraints();
        col0.setMinWidth(205);
        col0.setPrefWidth(212);
        col0.setHgrow(Priority.ALWAYS);
        ColumnConstraints col1 = new ColumnConstraints();
        col1.setMinWidth(205);
        col1.setPrefWidth(212);
        col1.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(col0, col1);

        pane.lblWeatherTemp = createWeatherHudLabel("🌡️ Temp: --", "inspector-line");
        pane.lblWeatherHum = createWeatherHudLabel("💧 Humidité: --", "inspector-line");
        pane.lblWeatherLight = createWeatherHudLabel("☀️ Lumière: --", "inspector-line");
        pane.lblWeatherWindSpd = createWeatherHudLabel("💨 Vent: --", "inspector-line");
        pane.lblWeatherWindDir = createWeatherHudLabel("🧭 Dir: --", "inspector-line");
        pane.lblWeatherRain = createWeatherHudLabel("🌧️ Pluie: --", "inspector-line");
        pane.lblWeatherPressure = createWeatherHudLabel("📉 Pression: --", "inspector-line");
        pane.lblWeatherMoon = createWeatherHudLabel("🌔 Lune: --", "inspector-line");

        grid.add(pane.lblWeatherTemp, 0, 0);
        grid.add(pane.lblWeatherWindSpd, 1, 0);

        grid.add(pane.lblWeatherHum, 0, 1);
        grid.add(pane.lblWeatherWindDir, 1, 1);

        grid.add(pane.lblWeatherLight, 0, 2);
        grid.add(pane.lblWeatherRain, 1, 2);

        grid.add(pane.lblWeatherPressure, 0, 3);
        grid.add(pane.lblWeatherMoon, 1, 3);

        pane.lblWeatherStatus = createWeatherHudLabel("☀️ Ensoleillé • Jour", "inspector-title");
        pane.lblWeatherPhotoperiod = createWeatherHudLabel("🌅 Lever: -- • 🌇 Coucher: --", "inspector-line");

        box.getChildren().addAll(title, pane.lblWeatherCoords, grid, new Separator(), pane.lblWeatherStatus, pane.lblWeatherPhotoperiod);
        StackPane.setAlignment(box, Pos.TOP_LEFT);
        StackPane.setMargin(box, new Insets(10, 10, 10, 10));
        return box;
    }

    private static Label createWeatherHudLabel(String initialText, String styleClass) {
        Label lbl = new Label(initialText);
        lbl.getStyleClass().add(styleClass);
        lbl.setWrapText(true);
        lbl.setMinHeight(Region.USE_PREF_SIZE);
        lbl.setMaxWidth(Double.MAX_VALUE);
        return lbl;
    }

    static void updateWeatherOverlay(WorldEditorPane pane) {
        if (pane.weatherOverlayPane == null || !pane.isSimulationMode || !pane.isWeatherOverlayVisible) return;
        if (pane.activeSimulation == null || pane.activeSimulation.getWeather() == null) {
            pane.weatherOverlayPane.setVisible(false);
            pane.weatherOverlayPane.setManaged(false);
            return;
        }
        pane.weatherOverlayPane.setVisible(pane.isWeatherOverlayVisible);
        pane.weatherOverlayPane.setManaged(pane.isWeatherOverlayVisible);

        org.swarmforge.core.world.WeatherSystem w = pane.activeSimulation.getWeather();
        double lat = w.getLatitude();
        double lon = w.getLongitude();
        double alt = w.getAltitude();
        float temp = w.getTemperature();
        float hum = w.getHumidity();
        float light = w.getLightLevel() * 100.0f;
        float windSpd = w.getWindSpeed();
        String windDir = w.getWindDirection();
        float windAngle = w.getWindDirectionAngle();
        float rain = w.getRainfall();
        float snow = w.getSnowfall();
        float press = w.getPressure();
        boolean isDay = w.isDaytime();

        if (pane.lblWeatherCoords != null) {
            String latStr = String.format(Locale.US, "%.2f°%s", Math.abs(lat), lat >= 0 ? "N" : "S");
            String lonStr = String.format(Locale.US, "%.2f°%s", Math.abs(lon), lon >= 0 ? "E" : "W");
            pane.lblWeatherCoords.setText(String.format(Locale.US, "📍 %s, %s • %.0f m", latStr, lonStr, alt));
        }

        pane.lblWeatherTemp.setText(String.format(Locale.US, "🌡️ Temp: %.1f °C", temp));
        pane.lblWeatherHum.setText(String.format(Locale.US, "💧 Humidité: %.0f %%", hum));
        pane.lblWeatherLight.setText(String.format(Locale.US, "☀️ Lumière: %.0f %%", light));
        pane.lblWeatherWindSpd.setText(String.format(Locale.US, "💨 Vent: %.1f km/h", windSpd));
        pane.lblWeatherWindDir.setText(String.format("🧭 Dir: %s (%.0f°)", windDir != null ? windDir : "SO", windAngle));
        pane.lblWeatherPressure.setText(String.format(Locale.US, "📉 Pression: %.1f hPa", press));

        String moonIcon = "🌕";
        String moonName = "Pleine Lune";
        try {
            java.lang.reflect.Method mIcon = w.getClass().getMethod("getMoonPhaseIcon");
            java.lang.reflect.Method mKey = w.getClass().getMethod("getMoonPhaseKey");
            if (mIcon != null) moonIcon = (String) mIcon.invoke(w);
            if (mKey != null) {
                String k = (String) mKey.invoke(w);
                if (k != null) {
                    String val = I18nManager.getInstance().get(k);
                    if (val != null && !val.isBlank()) moonName = val;
                }
            }
        } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("WorldEditorWeatherOverlayHelper").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
        pane.lblWeatherMoon.setText(String.format("%s Lune: %s", moonIcon, moonName));

        if (rain > 0) {
            pane.lblWeatherRain.setText(String.format(Locale.US, "🌧️ Pluie: %.1f mm/h", rain));
        } else if (snow > 0) {
            pane.lblWeatherRain.setText(String.format(Locale.US, "❄️ Neige: %.1f mm/h", snow));
        } else {
            pane.lblWeatherRain.setText("🌧️ Pluie: 0.0 mm/h");
        }

        String dayStr = I18nManager.getInstance().get("weather.daytime");
        if (dayStr == null) dayStr = "Jour";
        String nightStr = I18nManager.getInstance().get("weather.nighttime");
        if (nightStr == null) nightStr = "Nuit";
        String dayNightStr = isDay ? dayStr : nightStr;

        org.swarmforge.core.world.WeatherMarkovChain.WeatherState state = w.getWeatherState();
        String weatherLabel = formatWeatherStateLabel(state);

        pane.lblWeatherStatus.setText(String.format("%s • %s", weatherLabel, dayNightStr));

        int dayOfYear = w.getDayOfYear() > 0 ? w.getDayOfYear() : 80;
        int[] photo = computePhotoperiodParts(lat, dayOfYear);
        pane.lblWeatherPhotoperiod.setText(String.format(Locale.US, "🌅 %02dh%02d • 🌇 %02dh%02d (%dh%02dm)",
            photo[0], photo[1], photo[2], photo[3], photo[4], photo[5]));
    }

    /**
     * Computes sunrise, sunset, and day length [sunriseH, sunriseM, sunsetH, sunsetM, dayH, dayM].
     */
    public static int[] computePhotoperiodParts(double latDeg, int dayOfYear) {
        double latRad = Math.toRadians(latDeg);
        double declinationRad = Math.toRadians(23.45 * Math.sin(Math.toRadians(360.0 / 365.0 * (dayOfYear - 81))));
        double tanProduct = -Math.tan(latRad) * Math.tan(declinationRad);
        double dayHours;
        if (tanProduct < 1.0 && tanProduct > -1.0) {
            dayHours = Math.toDegrees(Math.acos(tanProduct)) / 15.0 * 2.0;
        } else if (tanProduct <= -1.0) {
            dayHours = 24.0;
        } else {
            dayHours = 0.0;
        }
        int dayH = (int) dayHours;
        int dayM = (int) Math.round((dayHours - dayH) * 60);
        double halfDay = dayHours / 2.0;
        int sunriseH = Math.max(0, (int) (12.0 - halfDay));
        int sunriseM = Math.max(0, (int) Math.round(((12.0 - halfDay) - sunriseH) * 60));
        int sunsetH = Math.min(23, (int) (12.0 + halfDay));
        int sunsetM = Math.max(0, (int) Math.round(((12.0 + halfDay) - sunsetH) * 60));
        return new int[]{sunriseH, sunriseM, sunsetH, sunsetM, dayH, dayM};
    }

    /**
     * Maps a Markov weather state to its compact visual indicator label.
     */
    public static String formatWeatherStateLabel(org.swarmforge.core.world.WeatherMarkovChain.WeatherState state) {
        if (state == null) return "🌤️";
        return switch (state) {
            case SUNNY -> "☀️ " + state.label;
            case PARTLY_CLOUDY -> "⛅ " + state.label;
            case OVERCAST -> "☁️ " + state.label;
            case LIGHT_RAIN, HEAVY_RAIN -> "🌧️ " + state.label;
            case THUNDERSTORM -> "⛈️ " + state.label;
            case SANDSTORM -> "🏜️ " + state.label;
            case HAIL -> "🌨️ " + state.label;
            case BLIZZARD, SNOW -> "❄️ " + state.label;
            case TEMPEST -> "🌪️ " + state.label;
            case HEATWAVE -> "🔥 " + state.label;
            case DROUGHT -> "🌵 " + state.label;
            case FOG -> "🌫️ " + state.label;
            default -> state.label != null ? state.label : "🌤️ " + state.name();
        };
    }
}
