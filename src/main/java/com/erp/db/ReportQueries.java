package com.erp.db;

import com.erp.core.ResponseReports;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ReportQueries implements ResponseReports {

    private final Connection connection;

    public ReportQueries(Database database) {
        this.connection = database.connection();
    }

    @Override
    public List<DistrictAverage> averageResponseByDistrict(long areaId) {
        String sql = """
                SELECT i.district, COUNT(*), AVG(d.seconds_to_patient) AS average
                FROM dispatch_decisions d JOIN incidents i ON i.id = d.incident_id
                WHERE i.area_id = ?
                GROUP BY i.district
                ORDER BY average DESC, i.district
                """;
        List<DistrictAverage> rows = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement(sql)) {
            select.setLong(1, areaId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    rows.add(new DistrictAverage(rs.getString(1), rs.getInt(2), rs.getDouble(3)));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not compute the response times per district", e);
        }
        return List.copyOf(rows);
    }

    @Override
    public List<HourAverage> averageResponseByHour(long areaId) {
        String sql = """
                SELECT CAST(strftime('%H', i.reported_at) AS INTEGER) AS hour,
                       COUNT(*), AVG(d.seconds_to_patient)
                FROM dispatch_decisions d JOIN incidents i ON i.id = d.incident_id
                WHERE i.area_id = ?
                GROUP BY hour
                ORDER BY hour
                """;
        List<HourAverage> rows = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement(sql)) {
            select.setLong(1, areaId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    rows.add(new HourAverage(rs.getInt(1), rs.getInt(2), rs.getDouble(3)));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not compute the response times per hour", e);
        }
        return List.copyOf(rows);
    }
}
