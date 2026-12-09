package com.leviclient.bedrock.model;

public enum NetworkMode {
    VPN("VPN", "Định tuyến qua VpnService nội bộ"),
    CAPTURE("Capture", "Bắt & chuyển tiếp gói tin UDP/RakNet cục bộ"),
    UNIFIED("Unified", "Kết hợp đồng thời VPN + Capture cho LAN & mạng phức tạp");

    private final String title;
    private final String description;

    NetworkMode(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }

    public static NetworkMode fromName(String name) {
        for (NetworkMode mode : values()) {
            if (mode.name().equalsIgnoreCase(name)) return mode;
        }
        return UNIFIED;
    }
}
