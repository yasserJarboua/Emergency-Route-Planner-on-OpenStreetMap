package com.erp.core;

import java.time.Instant;

public record Incident(long id, long areaId, int nodeId, double lat, double lon,
                       String address, String district, Instant reportedAt) {
}
