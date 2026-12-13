package com.erp.db;
import com.erp.core.Scenario;
import com.erp.core.ScenarioDao;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class JdbcScenarioDao implements ScenarioDao{
    private final Connection c;
    public JdbcScenarioDao(Database database){
        this.c = database.connection();
    }
    @Override
    public long save(Scenario s){
        try {
            c.setAutoCommit(false);
            long id;
            try (PreparedStatement ps=c.prepareStatement("INSERT INTO scenarios(area_id, name) VALUES (?,?)", Statement.RETURN_GENERATED_KEYS)){
                ps.setLong(1, s.areaId());
                ps.setString(2, s.name());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()){
                    if (!keys.next()) {
                        throw new SQLException("No id was generated for the scenario");
                    }
                    id=keys.getLong(1);
                }
            }
            try (PreparedStatement ps=c.prepareStatement(
                    "INSERT INTO scenario_closures(scenario_id, edge_id) VALUES (?,?)")){
                for (int edgeId:s.closedEdgeIds()){
                    ps.setLong(1,id);
                    ps.setInt(2,edgeId);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            try (PreparedStatement ps=c.prepareStatement(
                    "INSERT INTO scenario_slowdowns(scenario_id, edge_id, factor) VALUES (?,?,?)")){
                for (Map.Entry<Integer, Double> e:s.speedFactors().entrySet()){
                    ps.setLong(1,id);
                    ps.setInt(2,e.getKey());
                    ps.setDouble(3,e.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            c.commit();
            return id;
        } catch (SQLException e){
            try {
                c.rollback();
            } catch (SQLException ignored){
            }
            throw new DataAccessException("Cannot save the scenario "+s.name(), e);
        } finally{
            try{
                c.setAutoCommit(true);
            } catch (SQLException ignored){
            }
        }
    }
    @Override
    public List<Scenario> findByArea(long areaId){
        List<Scenario> result=new ArrayList<>();
        try (PreparedStatement ps=c.prepareStatement(
                "SELECT id, name FROM scenarios WHERE area_id = ? ORDER BY id")){
            ps.setLong(1, areaId);
            try (ResultSet rs=ps.executeQuery()){
                while (rs.next()){
                    long id = rs.getLong(1);
                    result.add(new Scenario(id, areaId, rs.getString(2),closures(id),slowdowns(id)));
                }
            }
            return result;
        } catch (SQLException e){
            throw new DataAccessException("Cannot read the scenarios",e);
        }
    }
    private Set<Integer> closures(long scenarioId) throws SQLException{
        Set<Integer> ids=new HashSet<>();
        try (PreparedStatement ps=c.prepareStatement(
                "SELECT edge_id FROM scenario_closures WHERE scenario_id = ?")){
            ps.setLong(1,scenarioId);
            try (ResultSet rs=ps.executeQuery()){
                while (rs.next()){
                    ids.add(rs.getInt(1));
                }
            }
        }
        return ids;
    }
    private Map<Integer, Double> slowdowns(long scenarioId) throws SQLException{
        Map<Integer, Double> factors=new HashMap<>();
        try (PreparedStatement ps=c.prepareStatement("SELECT edge_id, factor FROM scenario_slowdowns WHERE scenario_id = ?")){
            ps.setLong(1,scenarioId);
            try (ResultSet rs=ps.executeQuery()){
                while (rs.next()){
                    factors.put(rs.getInt(1),rs.getDouble(2));
                }
            }
        }
        return factors;
    }
    @Override
    public void delete(long scenarioId){
        try (PreparedStatement ps=c.prepareStatement("DELETE FROM scenarios WHERE id = ?")){
            ps.setLong(1, scenarioId);
            ps.executeUpdate();
        } catch (SQLException e){
            throw new DataAccessException("Cannot delete the scenario", e);
        }
    }
}
