package com.lvntix.donutprofit;

public final class Config {
    public int resetHour = 7, resetMinute = 0;
    public boolean hudEnabled = true, compactNumbers = true;
    public boolean compactHud = false;
    public int hudX = 8, hudY = 8;
    public float hudScale = 1f, backgroundOpacity = .75f;
    public void normalize() {
        if (resetHour < 0 || resetHour > 23) resetHour = 7;
        if (resetMinute < 0 || resetMinute > 59) resetMinute = 0;
        hudX = Math.clamp(hudX, 0, 10000); hudY = Math.clamp(hudY, 0, 10000);
        hudScale = Float.isFinite(hudScale) ? Math.clamp(hudScale, .5f, 2f) : 1f;
        backgroundOpacity = Float.isFinite(backgroundOpacity) ? Math.clamp(backgroundOpacity, 0f, 1f) : .75f;
    }
    public java.time.LocalTime resetTime() { return java.time.LocalTime.of(resetHour, resetMinute); }
    public Config copy() { return new com.google.gson.Gson().fromJson(new com.google.gson.Gson().toJson(this), Config.class); }
}
