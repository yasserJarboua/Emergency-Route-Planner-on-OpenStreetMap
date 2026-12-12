package com.erp.db;

import com.erp.core.Incident;
import com.erp.core.IncidentDao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class JdbcIncidentDao implements IncidentDao {
    private final Connection connection;

    public JdbcIncidentDao(Database database) {
        this.connection = database.connection();
    }

    @Override
    public long save(Incident incident) {
        String sql = "INSERT INTO incidents(area_id, node, lat, lon, address, district, reported_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            insert.setLong(1, incident.areaId());
            insert.setInt(2, incident.nodeId());
            insert.setDouble(3, incident.lat());
            insert.setDouble(4, incident.lon());
            insert.setString(5, Objects.toString(incident.address(), ""));
            insert.setString(6, Objects.toString(incident.district(), ""));
            insert.setString(7, incident.reportedAt().toString());
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database gave no id to the incident");
                }
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the incident", e);
        }
    }

    @Override
    public List<Incident> findByArea(long areaId) {
        String sql = "SELECT id, area_id, node, lat, lon, address, district, reported_at FROM incidents "
                + "WHERE area_id = ? ORDER BY julianday(reported_at), id";
        List<Incident> found = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement(sql)) {
            select.setLong(1, areaId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    found.add(new Incident(rs.getLong(1), rs.getLong(2), rs.getInt(3), rs.getDouble(4),
                            rs.getDouble(5), rs.getString(6), rs.getString(7), Instant.parse(rs.getString(8))));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the incidents of area " + areaId, e);
        }
        return List.copyOf(found);
    }

    @Override
    public void recordDispatch(long incidentId, long ambulanceId, long stationId, long hospitalId,
                               double responseSeconds, double hospitalSeconds, Instant decidedAt) {
        String sql = """
                INSERT INTO dispatch_decisions(incident_id, ambulance_id, station_id, hospital_id,
                                               seconds_to_patient, seconds_to_hospital, decided_at)
                SELECT id, ?, ?, ?, ?, ?, COALESCE(?, reported_at) FROM incidents WHERE id = ?
                """;
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setLong(1, ambulanceId);
            insert.setLong(2, stationId);
            insert.setLong(3, hospitalId);
            insert.setDouble(4, responseSeconds);
            insert.setDouble(5, hospitalSeconds);
            insert.setString(6, decidedAt == null ? null : decidedAt.toString());
            insert.setLong(7, incidentId);
            if (insert.executeUpdate() == 0) {
                throw new SQLException("Unknown incident " + incidentId);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not record the dispatch for incident " + incidentId, e);
        }
    }
}
