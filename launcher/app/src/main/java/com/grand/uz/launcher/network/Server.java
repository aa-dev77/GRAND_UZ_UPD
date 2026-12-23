package com.grand.uz.launcher.network;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import org.ini4j.Wini;

public final class Server {
    @SerializedName("name")
    private String name = "";
    @SerializedName("ip")
    private String ip = "";

    @SerializedName("port")
    private Integer port = 7777;

    @SerializedName("id")
    private Integer id;

    public Server(String ipAddr, Integer iPort, String serverName, Integer ID) {
        ip = ipAddr;
        port = iPort;
        name = serverName;
        id = ID;
    }

    // An empty host selects the native server 1 default, never the last server played.
    public static boolean select(List<Server> servers, int id, Wini settings) {
        for (Server server : servers) {
            if (server.id != null && server.id == id && server.ip != null
                    && !server.ip.trim().isEmpty() && server.ip.length() <= 127
                    && server.port != null && server.port > 0 && server.port <= 65535) {
                settings.put("client", "server", id);
                settings.put("client", "host", server.ip.trim());
                settings.put("client", "port", server.port);
                return true;
            }
        }
        if (id != 1) return false;
        settings.put("client", "server", 1);
        settings.put("client", "host", "");
        return true;
    }

    public final String getIP() { return ip; }
    public final Integer getPort() { return port; }
    public String getName() { return name; }
    public Integer getID() { return id; }
}
