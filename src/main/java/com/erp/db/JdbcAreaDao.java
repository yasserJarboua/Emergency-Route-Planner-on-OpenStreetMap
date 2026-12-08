package com.erp.db;

import com.erp.core.Area;
import com.erp.core.AreaDao;
import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.osm.InMemoryRoadGraph;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Saves and reloads an area with its graph.
 *
 * A district has tens of thousands of nodes and edges. Sending them one INSERT at
 * a time, each in its own transaction, takes minutes. Here all rows are added to a
 * BATCH inside ONE transaction, which takes about a second.
 */
public final class JdbcAreaDao implements AreaDao {

    private static final int BATCH_SIZE = 5000;

    private final Connection c;

    public JdbcAreaDao(Database database) {
        this.c = database.connection();
    }

    @Override
    public long save(Area area, RoadGraph graph) {
        try {
            c.setAutoCommit(false);
            long areaId;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO areas(name, min_lat, min_lon, max_lat, max_lon, downloaded_at) VALUES (?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, area.name());
                ps.setDouble(2, area.minLat());
                ps.setDouble(3, area.minLon());
                ps.setDouble(4, area.maxLat());
                ps.setDouble(5, area.maxLon());
                ps.setString(6, area.downloadedAt().toString());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    areaId = keys.getLong(1);
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO nodes(area_id, idx, lat, lon) VALUES (?,?,?,?)")) {
                for (int n = 0; n < graph.nodeCount(); n++) {
                    ps.setLong(1, areaId);
                    ps.setInt(2, n);
                    ps.setDouble(3, graph.lat(n));
                    ps.setDouble(4, graph.lon(n));
                    ps.addBatch();
                    if ((n + 1) % BATCH_SIZE == 0) {
                        ps.executeBatch();
                    }
                }
                ps.executeBatch();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO edges(area_id, id, from_node, to_node, seconds, meters, street_name) "
                            + "VALUES (?,?,?,?,?,?,?)")) {
                int pending = 0;
                for (int n = 0; n < graph.nodeCount(); n++) {
                    for (Edge e : graph.outgoing(n)) {
                        ps.setLong(1, areaId);
                        ps.setInt(2, e.id());
                        ps.setInt(3, e.from());
                        ps.setInt(4, e.to());
                        ps.setDouble(5, e.seconds());
                        ps.setDouble(6, e.meters());
                        ps.setString(7, e.streetName());
                        ps.addBatch();
                        if (++pending % BATCH_SIZE == 0) {
                            ps.executeBatch();
                        }
                    }
                }
                ps.executeBatch();
            }
            c.commit();
            return areaId;
        } catch (SQLException e) {
            rollback();
            throw new DataAccessException("Cannot save the area " + area.name(), e);
        } finally {
            autoCommitOn();
        }
    }

    @Override
    public List<Area> findAll() {
        List<Area> areas = new ArrayList<>();
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name, min_lat, min_lon, max_lat, max_lon, downloaded_at "
                     + "FROM areas ORDER BY downloaded_at DESC, id DESC")) {
            while (rs.next()) {
                areas.add(new Area(rs.getLong(1), rs.getString(2), rs.getDouble(3), rs.getDouble(4),
                        rs.getDouble(5), rs.getDouble(6), Instant.parse(rs.getString(7))));
            }
            return areas;
        } catch (SQLException e) {
            throw new DataAccessException("Cannot list the saved areas", e);
        }
    }

    @Override
    public Optional<RoadGraph> loadGraph(long areaId) {
        try {
            List<double[]> positions = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT lat, lon FROM nodes WHERE area_id = ? ORDER BY idx")) {
                ps.setLong(1, areaId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        positions.add(new double[] {rs.getDouble(1), rs.getDouble(2)});
                    }
                }
            }
            if (positions.isEmpty()) {
                return Optional.empty();
            }
            double[] lat = new double[positions.size()];
            double[] lon = new double[positions.size()];
            for (int i = 0; i < lat.length; i++) {
                lat[i] = positions.get(i)[0];
                lon[i] = positions.get(i)[1];
            }
            List<Edge> edges = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, from_node, to_node, seconds, meters, street_name FROM edges "
                            + "WHERE area_id = ? ORDER BY id")) {
                ps.setLong(1, areaId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        edges.add(new Edge(rs.getInt(1), rs.getInt(2), rs.getInt(3),
                                rs.getDouble(4), rs.getDouble(5), rs.getString(6)));
                    }
                }
            }
            return Optional.of(new InMemoryRoadGraph(lat, lon, edges));
        } catch (SQLException e) {
            throw new DataAccessException("Cannot load the graph of area " + areaId, e);
        }
    }

    @Override
    public void delete(long areaId) {
        // ON DELETE CASCADE removes the nodes, edges, stations, incidents and scenarios of the area.
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM areas WHERE id = ?")) {
            ps.setLong(1, areaId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot delete area " + areaId, e);
        }
    }

    private void rollback() {
        try {
            c.rollback();
        } catch (SQLException ignored) {
            // nothing more can be done
        }
    }

    private void autoCommitOn() {
        try {
            c.setAutoCommit(true);
        } catch (SQLException ignored) {
            // nothing more can be done
        }
    }
}
