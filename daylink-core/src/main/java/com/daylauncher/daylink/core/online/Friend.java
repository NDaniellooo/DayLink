package com.daylauncher.daylink.core.online;

public final class Friend {
    public String id = "";
    public String username = "";
    public String status = "offline";
    public String activity = "";
    public String lastSeen = "";

    public Friend() {}

    public Friend(String id, String username, String status, String activity, String lastSeen) {
        this.id = id == null ? "" : id;
        this.username = username == null ? "" : username;
        this.status = status == null ? "offline" : status;
        this.activity = activity == null ? "" : activity;
        this.lastSeen = lastSeen == null ? "" : lastSeen;
    }

    public boolean isOnline() {
        return "online".equalsIgnoreCase(status) || "playing".equalsIgnoreCase(status);
    }

    public String getSubtitle() {
        if (isOnline()) {
            String act = (activity != null && !activity.trim().isEmpty()) ? activity : "Jugando";
            return "En línea · " + act;
        }
        if (lastSeen != null && !lastSeen.trim().isEmpty()) {
            return "Desconectado · " + lastSeen;
        }
        return "Desconectado";
    }
}
