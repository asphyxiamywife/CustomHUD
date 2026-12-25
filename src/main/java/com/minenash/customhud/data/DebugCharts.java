package com.minenash.customhud.data;

public enum DebugCharts {
    PROFILER, FPS, TICK, PING, PACKET_SIZE, NONE;

    static DebugCharts parse(String name) {
        switch (name) {
            case "profiler": return PROFILER;
            case "fps": return FPS;
            case "tick": return TICK;
            case "ping": return PING;
            case "packetsize": return PACKET_SIZE;
            case "none": return NONE;
            default: return null;
        }
    }
}
