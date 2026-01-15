package com.kien.project.clinicmanagement.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import com.kien.project.clinicmanagement.entity.Appointment;
import com.kien.project.clinicmanagement.utils.ConnectionDatabase;

public class AppointmentDAO {

    // ===== SQL BASE =====
    private static final String SELECT_APPOINT_QUERY = """
        SELECT a.*, 
               p.name AS patientName, 
               d.name AS doctorName, 
               cb.name AS createdByName
        FROM appointment a
        LEFT JOIN patient_profile p ON a.patient_code = p.code
        LEFT JOIN profile d ON a.doctor_code = d.user_code
        LEFT JOIN profile cb ON a.created_by = cb.user_code
    """;

    private static final String COUNT_APPOINT_QUERY = "SELECT COUNT(*) FROM appointment";

    // ===== GET ALL =====
    public List<Appointment> getAllAppointments() {
        String sql = SELECT_APPOINT_QUERY + " ORDER BY a.scheduled_date DESC";
        return executeQueryList(sql, null);
    }

    // ===== PAGINATION =====
    public List<Appointment> getAppointments(int offset, int limit) {
        String sql = SELECT_APPOINT_QUERY + " ORDER BY a.scheduled_date DESC LIMIT ? OFFSET ?";
        return executeQueryList(sql, stmt -> {
            stmt.setInt(1, limit);
            stmt.setInt(2, offset);
        });
    }

    public int countAppointments() {
        return executeCountQuery(COUNT_APPOINT_QUERY);
    }

    // ===== SEARCH (ADMIN) =====
    public List<Appointment> searchAppointments(String keyword, String field, int offset, int limit) {
        String column = mapSearchField(field);
        String sql = SELECT_APPOINT_QUERY + " WHERE " + column + " LIKE ? ORDER BY a.scheduled_date DESC LIMIT ? OFFSET ?";
        return executeQueryList(sql, stmt -> {
            stmt.setString(1, "%" + keyword + "%");
            stmt.setInt(2, limit);
            stmt.setInt(3, offset);
        });
    }

    public int countSearchAppointments(String keyword, String field) {
        String column = mapSearchField(field);
        String sql = COUNT_APPOINT_QUERY + " a " +
                "LEFT JOIN patient_profile p ON a.patient_code = p.code " +
                "LEFT JOIN profile d ON a.doctor_code = d.user_code " +
                "WHERE " + column + " LIKE ?";
        return executeCountQuery(sql, "%" + keyword + "%");
    }

    // ===== FILTER BY USER =====
    public List<Appointment> getAppointmentsByUser(String userCode, String role, int offset, int limit) {
        String where = switch (role.toUpperCase()) {
            case "DOCTOR" -> "WHERE a.doctor_code = ?";
            case "RECEPTIONIST" -> "WHERE a.created_by = ?";
            default -> "";
        };
        String sql = SELECT_APPOINT_QUERY + " " + where + " ORDER BY a.scheduled_date DESC LIMIT ? OFFSET ?";
        return executeQueryList(sql, stmt -> {
            int i = 1;
            if (!where.isEmpty()) stmt.setString(i++, userCode);
            stmt.setInt(i++, limit);
            stmt.setInt(i, offset);
        });
    }

    public int countAppointmentsByUser(String userCode, String role) {
        String sql = switch (role.toUpperCase()) {
            case "DOCTOR" -> COUNT_APPOINT_QUERY + " WHERE doctor_code = ?";
            case "RECEPTIONIST" -> COUNT_APPOINT_QUERY + " WHERE created_by = ?";
            default -> COUNT_APPOINT_QUERY;
        };
        return role.equalsIgnoreCase("ADMIN")
                ? executeCountQuery(sql)
                : executeCountQuery(sql, userCode);
    }

    // ===== SEARCH BY USER =====
    public List<Appointment> searchAppointmentsByUser(String userCode, String role, String keyword, String field, int offset, int limit) {
        String userColumn = role.equalsIgnoreCase("DOCTOR") ? "a.doctor_code" : "a.created_by";
        String column = mapSearchField(field);
        String sql = SELECT_APPOINT_QUERY +
                " WHERE " + userColumn + " = ? AND " + column + " LIKE ? ORDER BY a.scheduled_date DESC LIMIT ? OFFSET ?";
        return executeQueryList(sql, stmt -> {
            stmt.setString(1, userCode);
            stmt.setString(2, "%" + keyword + "%");
            stmt.setInt(3, limit);
            stmt.setInt(4, offset);
        });
    }

    public int countSearchAppointmentsByUser(String userCode, String role, String keyword, String field) {
        String userColumn = role.equalsIgnoreCase("DOCTOR") ? "a.doctor_code" : "a.created_by";
        String column = mapSearchField(field);
        String sql = COUNT_APPOINT_QUERY + " a " +
                "LEFT JOIN patient_profile p ON a.patient_code = p.code " +
                "LEFT JOIN profile d ON a.doctor_code = d.user_code " +
                "WHERE " + userColumn + " = ? AND " + column + " LIKE ?";
        return executeCountQuery(sql, userCode, "%" + keyword + "%");
    }

    public boolean updateAppointmentStatus(Long id, String newStatus) {
        String sql = "UPDATE appointment SET status = ? WHERE id = ?";
        return executeUpdate(sql, stmt -> {
            stmt.setString(1, newStatus);
            stmt.setLong(2, id);
        }) > 0;
    }

    public boolean isExistingAppointment(Long id) {
        String sql = "SELECT COUNT(*) FROM appointment WHERE id = ?";
        return executeCountQuery(sql, id) > 0;
    }

    public boolean existsByPatientCode(String patientCode) {
        String sql = "SELECT COUNT(*) FROM appointment WHERE patient_code = ?";
        return executeCountQuery(sql, patientCode) > 0;
    }

    public void insertAppointment(Appointment a) {
        String sql = """
            INSERT INTO appointment (patient_code, doctor_code, scheduled_date, note, status, created_by, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """;
        executeUpdate(sql, stmt -> {
            stmt.setString(1, a.getPatientCode());
            stmt.setString(2, a.getDoctorCode());
            stmt.setTimestamp(3, new Timestamp(a.getScheduledDate().getTime()));
            stmt.setString(4, a.getNote());
            stmt.setString(5, a.getStatus());
            stmt.setString(6, a.getCreatedBy());
            stmt.setTimestamp(7, new Timestamp(a.getCreatedAt().getTime()));
        });
    }

    public void updateAppointment(Appointment a) {
        String sql = """
            UPDATE appointment 
            SET patient_code=?, doctor_code=?, scheduled_date=?, note=?, status=? 
            WHERE id=?
        """;
        executeUpdate(sql, stmt -> {
            stmt.setString(1, a.getPatientCode());
            stmt.setString(2, a.getDoctorCode());
            stmt.setTimestamp(3, new Timestamp(a.getScheduledDate().getTime()));
            stmt.setString(4, a.getNote());
            stmt.setString(5, a.getStatus());
            stmt.setLong(6, a.getId());
        });
    }

    public boolean updateStatusAndNote(Long id, String newStatus, String note) {
        String sql = "UPDATE appointment SET status = ?, note = ? WHERE id = ?";
        return executeUpdate(sql, stmt -> {
            stmt.setString(1, newStatus);
            stmt.setString(2, note);
            stmt.setLong(3, id);
        }) > 0;
    }

    public boolean deleteAppointment(Long id) {
        return executeUpdate("DELETE FROM appointment WHERE id = ?", stmt -> stmt.setLong(1, id)) > 0;
    }

    // ===== MAP FIELD =====
    private String mapSearchField(String field) {
        if (field == null) return "p.name";
        return switch (field.toLowerCase()) {
            case "search by doctor name" -> "d.name";
            case "search by patient name" -> "p.name";
            default -> "p.name";
        };
    }

    // ===== GENERIC HELPER =====
    @FunctionalInterface
    private interface StatementSetter {
        void setParameters(PreparedStatement stmt) throws SQLException;
    }

    private List<Appointment> executeQueryList(String sql, StatementSetter setter) {
        List<Appointment> list = new ArrayList<>();
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (setter != null) setter.setParameters(stmt);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) list.add(mapResultSetToAppointment(rs));
            }
        } catch (Exception e) {
            logError("executeQueryList", e);
        }
        return list;
    }

    private int executeCountQuery(String sql, Object... params) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) stmt.setObject(i + 1, params[i]);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (Exception e) {
            logError("executeCountQuery", e);
        }
        return 0;
    }

    private int executeUpdate(String sql, StatementSetter setter) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            setter.setParameters(stmt);
            return stmt.executeUpdate();
        } catch (Exception e) {
            logError("executeUpdate", e);
        }
        return 0;
    }

    private Appointment mapResultSetToAppointment(ResultSet rs) throws SQLException {
        Appointment a = new Appointment();
        a.setId(rs.getLong("id"));
        a.setPatientCode(rs.getString("patient_code"));
        a.setDoctorCode(rs.getString("doctor_code"));
        a.setScheduledDate(rs.getTimestamp("scheduled_date"));
        a.setNote(rs.getString("note"));
        a.setStatus(rs.getString("status"));
        a.setCreatedBy(rs.getString("created_by"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) a.setCreatedAt(new java.util.Date(createdAt.getTime()));
        try { a.setPatientName(rs.getString("patientName")); } catch (SQLException ignored) {}
        try { a.setDoctorName(rs.getString("doctorName")); } catch (SQLException ignored) {}
        try { a.setCreatedByName(rs.getString("createdByName")); } catch (SQLException ignored) {}
        return a;
    }

    private void logError(String method, Exception e) {
        System.err.println("[AppointmentDAO] Error in " + method + ": " + e.getMessage());
        e.printStackTrace();
    }
}