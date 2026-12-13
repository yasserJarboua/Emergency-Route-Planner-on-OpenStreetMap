package com.erp.core;

import java.util.List;

public interface ResponseReports {

    record DistrictAverage(String district, int dispatches, double averageSeconds) {}

    record HourAverage(int hour, int dispatches, double averageSeconds) {}

    List<DistrictAverage> averageResponseByDistrict(long areaId);

    List<HourAverage> averageResponseByHour(long areaId);
}
