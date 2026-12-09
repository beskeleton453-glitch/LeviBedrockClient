package com.leviclient.bedrock.model;

public enum NetworkMode {
    MITM_CLOUDBURST("MITM Proxy", "CloudburstMC 2 chiều - chạy Modules & Script (Không VPN, tránh lỗi NetherNet)"),
    CAPTURE("Direct Relay", "Chuyển tiếp UDP+TCP trực tiếp vào mọi server (Không VPN)"),
    VPN("VPN (Tùy chọn)", "Định tuyến qua VpnService (Có thể gây lỗi NetherNet trên Android mới)");

    private final String title;
    private final String description;

    NetworkMode(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }

    public static NetworkMode fromName(String name) {
        if ("UNIFIED".equalsIgnoreCase(name)) return MITM_CLOUDBURST;
        for (NetworkMode mode : values()) {
            if (mode.name().equalsIgnoreCase(name)) return mode;
        }
        return MITM_CLOUDBURST;
    }
}
