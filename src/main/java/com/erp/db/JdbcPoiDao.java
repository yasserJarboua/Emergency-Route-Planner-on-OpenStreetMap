package com.erp.db;

import com.erp.core.Hospital;
import com.erp.core.Place;
import com.erp.core.PoiDao;
import com.erp.core.Station;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.ArrayList;
import java.util.List;

/** Stations, hospitals and district names of an area. */
public final class JdbcPoiDao implements PoiDao {

    private final Connection c;

    public JdbcPoiDao(Database database) {
        this.c = database.connection();
    }

    @Override
    public void saveForArea(long areaId, List<Station> stations, List<Hospital> hospitals) {
        boolean ownsTransaction;
        try {
            ownsTransaction = c.getAutoCommit();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot inspect the POI transaction", e);
        }
        Savepoint savepoint = null;
        try {
            if (ownsTransaction) {
                c.setAutoCommit(false);
            } else {
                savepoint = c.setSavepoint();
            }
            for (String table : List.of("stations", "hospitals")) {
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + table + " WHERE area_id = ?")) {
                    ps.setLong(1, areaId);
                    ps.executeUpdate();
                }
            }
            saveStations(areaId, stations);
            saveHospitals(areaId, hospitals);
            if (ownsTransaction) {
                c.commit();
            } else {
                c.releaseSavepoint(savepoint);
            }
        } catch (SQLException | RuntimeException e) {
            try {
                if (ownsTransaction) c.rollback();
                else if (savepoint != null) {
                    c.rollback(savepoint);
                    c.releaseSavepoint(savepoint);
                }
            } catch (SQLException rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            throw new DataAccessException("Cannot replace the area's hospitals and stations", e);
        } finally {
            if (ownsTransaction) {
                try {
                    c.setAutoCommit(true);
                } catch (SQLException e) {
                    throw new DataAccessException("Cannot restore the POI connection", e);
                }
            }
        }
    }

    @Override
    public List<Station> findStations(long areaId) {
        return stations(areaId);
    }

    @Override
    public List<Hospital> findHospitals(long areaId) {
        return hospitals(areaId);
    }

    @Override
    public void saveStations(long areaId, List<Station> stations) {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT OR REPLACE INTO stations(area_id, osm_id, name, lat, lon, node) VALUES (?,?,?,?,?,?)")) {
            for (Station s : stations) {
                bind(ps, areaId, s.id(), s.name(), s.lat(), s.lon(), s.nodeId());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot save the stations", e);
        }
    }

    @Override
    public void saveHospitals(long areaId, List<Hospital> hospitals) {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT OR REPLACE INTO hospitals(area_id, osm_id, name, lat, lon, node) VALUES (?,?,?,?,?,?)")) {
            for (Hospital h : hospitals) {
                bind(ps, areaId, h.id(), h.name(), h.lat(), h.lon(), h.nodeId());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot save the hospitals", e);
        }
    }

    private static void bind(PreparedStatement ps, long areaId, long id, String name,
                             double lat, double lon, int node) throws SQLException {
        ps.setLong(1, areaId);
        ps.setLong(2, id);
        ps.setString(3, name);
        ps.setDouble(4, lat);
        ps.setDouble(5, lon);
        ps.setInt(6, node);
    }

    @Override
    public List<Station> stations(long areaId) {
        List<Station> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT osm_id, name, lat, lon, node FROM stations WHERE area_id = ? ORDER BY osm_id")) {
            ps.setLong(1, areaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new Station(rs.getLong(1), rs.getString(2), rs.getDouble(3),
                            rs.getDouble(4), rs.getInt(5)));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Cannot read the stations", e);
        }
    }

    @Override
    public List<Hospital> hospitals(long areaId) {
        List<Hospital> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT osm_id, name, lat, lon, node FROM hospitals WHERE area_id = ? ORDER BY osm_id")) {
            ps.setLong(1, areaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new Hospital(rs.getLong(1), rs.getString(2), rs.getDouble(3),
                            rs.getDouble(4), rs.getInt(5)));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Cannot read the hospitals", e);
        }
    }

    @Override
    public void savePlaces(long areaId, List<Place> places) {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO places(area_id, name, lat, lon) VALUES (?,?,?,?)")) {
            for (Place p : places) {
                ps.setLong(1, areaId);
                ps.setString(2, p.name());
                ps.setDouble(3, p.lat());
                ps.setDouble(4, p.lon());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot save the district names", e);
        }
    }

    @Override
    public List<Place> places(long areaId) {
        List<Place> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT name, lat, lon FROM places WHERE area_id = ? ORDER BY name")) {
            ps.setLong(1, areaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new Place(rs.getString(1), rs.getDouble(2), rs.getDouble(3)));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Cannot read the district names", e);
        }
    }
}
