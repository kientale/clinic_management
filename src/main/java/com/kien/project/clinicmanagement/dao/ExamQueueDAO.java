package com.kien.project.clinicmanagement.dao;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.sql.Date;
import java.util.List;

import com.kien.project.clinicmanagement.entity.ExamQueue;
import com.kien.project.clinicmanagement.utils.ConnectionDatabase;

public class ExamQueueDAO {

    private static final String BASE_SELECT = """
        SELECT q.*, 
               p.name AS patientName,
               pr_doctor.name AS doctorName,
               pr_creator.name AS createdByName
        FROM exam_queue q
        LEFT JOIN patient_profile p ON q.patient_code = p.code
        LEFT JOIN account a_doctor ON q.doctor_code = a_doctor.code
        LEFT JOIN profile pr_doctor ON a_doctor.code = pr_doctor.user_code
        LEFT JOIN account a_creator ON q.created_by = a_creator.code
        LEFT JOIN profile pr_creator ON a_creator.code = pr_creator.user_code
    """;

    public int countExamQueues() {
        String sql = "SELECT COUNT(*) FROM exam_queue";
        return executeCountQuery(sql);
    }

    public List<ExamQueue> getExamQueues(int offset, int limit) {
        String sql = BASE_SELECT + " ORDER BY q.id DESC LIMIT ?, ?";
        return executeListQuery(sql, ps -> {
            ps.setInt(1, offset);
            ps.setInt(2, limit);
        });
    }

    public int countSearchExamQueues(String keyword, String field) {
        String column = getSearchColumn(field);
        String sql = BASE_SELECT + " WHERE " + column + " LIKE ?";
        return executeCountQuery(sql, "%" + keyword + "%");
    }

    public List<ExamQueue> searchExamQueues(String keyword, String field, int offset, int limit) {
        String column = getSearchColumn(field);
        String sql = BASE_SELECT + " WHERE " + column + " LIKE ? ORDER BY q.id DESC LIMIT ?, ?";
        return executeListQuery(sql, ps -> {
            ps.setString(1, "%" + keyword + "%");
            ps.setInt(2, offset);
            ps.setInt(3, limit);
        });
    }

    public int countExamQueuesByUser(String userCode, String role) {
        String condition = role.equalsIgnoreCase("DOCTOR") ? "doctor_code = ?" : "created_by = ?";
        String sql = "SELECT COUNT(*) FROM exam_queue WHERE " + condition;
        return executeCountQuery(sql, userCode);
    }

    public List<ExamQueue> getExamQueuesByUser(String userCode, String role, int offset, int limit) {
        String condition = role.equalsIgnoreCase("DOCTOR") ? "q.doctor_code = ?" : "q.created_by = ?";
        String sql = BASE_SELECT + " WHERE " + condition + " ORDER BY q.id DESC LIMIT ?, ?";
        return executeListQuery(sql, ps -> {
            ps.setString(1, userCode);
            ps.setInt(2, offset);
            ps.setInt(3, limit);
        });
    }

    public List<ExamQueue> getAllExamQueues() {
        String sql = BASE_SELECT + " ORDER BY q.id DESC";
        return executeListQuery(sql, null);
    }

    public int countSearchExamQueuesByUser(String userCode, String role, String keyword, String field) {
        String condition = role.equalsIgnoreCase("DOCTOR") ? "q.doctor_code = ?" : "q.created_by = ?";
        String column = getSearchColumn(field);
        String sql = BASE_SELECT + " WHERE " + condition + " AND " + column + " LIKE ?";
        return executeCountQuery(sql, userCode, "%" + keyword + "%");
    }

    public List<ExamQueue> searchExamQueuesByUser(String userCode, String role, String keyword, String field, int offset, int limit) {
        String condition = role.equalsIgnoreCase("DOCTOR") ? "q.doctor_code = ?" : "q.created_by = ?";
        String column = getSearchColumn(field);
        String sql = BASE_SELECT + " WHERE " + condition + " AND " + column + " LIKE ? ORDER BY q.id DESC LIMIT ?, ?";
        return executeListQuery(sql, ps -> {
            ps.setString(1, userCode);
            ps.setString(2, "%" + keyword + "%");
            ps.setInt(3, offset);
            ps.setInt(4, limit);
        });
    }

    public boolean updateExamQueueStatus(Long id, String status) {
        String sql = "UPDATE exam_queue SET status = ? WHERE id = ? AND status = 'waiting'";
        return executeUpdate(sql, status.toLowerCase(), id);
    }

    public ExamQueue getByExamQueueId(Long id) {
        String sql = "SELECT * FROM exam_queue WHERE id = ?";
        return executeSingleQuery(sql, ps -> ps.setLong(1, id));
    }

    public void insertExamQueue(ExamQueue queue) {
        String sql = """
            INSERT INTO exam_queue (patient_code, doctor_code, queue_number, status, created_by, created_at)
            VALUES (?, ?, ?, ?, ?, ?)
        """;
        executeInsert(sql, ps -> {
            ps.setString(1, queue.getPatientCode());
            ps.setString(2, queue.getDoctorCode());
            ps.setInt(3, queue.getQueueNumber());
            ps.setString(4, queue.getStatus());
            ps.setString(5, queue.getCreatedBy());
            ps.setDate(6, new java.sql.Date(queue.getCreatedAt() != null ?
                    queue.getCreatedAt().getTime() : System.currentTimeMillis()));
        }, generatedId -> queue.setId(generatedId));
    }

    public void updateExamQueue(ExamQueue queue) {
        String sql = """
            UPDATE exam_queue 
            SET patient_code = ?, doctor_code = ?, queue_number = ?, status = ? 
            WHERE id = ?
        """;
        executeUpdate(sql,
                queue.getPatientCode(),
                queue.getDoctorCode(),
                queue.getQueueNumber(),
                queue.getStatus(),
                queue.getId());
    }

    public boolean deleteExamQueue(Long id) {
        return executeUpdate("DELETE FROM exam_queue WHERE id = ?", id);
    }

    public boolean isExistingExamQueue(Long id) {
        String sql = "SELECT COUNT(*) FROM exam_queue WHERE id = ?";
        return executeCountQuery(sql, id) > 0;
    }

    public boolean existsByPatientCode(String patientCode) {
        String sql = """
        SELECT COUNT(*) 
        FROM exam_queue 
        WHERE patient_code = ? 
          AND DATE(created_at) = CURDATE()
          AND status = 'WAITING'
    """;
        return executeCountQuery(sql, patientCode) > 0;
    }

    public List<ExamQueue> getWaitingExamQueues() {
        String sql = BASE_SELECT + " WHERE q.status = 'waiting' ORDER BY q.id DESC";
        return executeListQuery(sql, null);
    }

    public List<ExamQueue> getWaitingQueuesByDoctor(String doctorCode) {
        String sql = BASE_SELECT + " WHERE q.doctor_code = ? AND q.status = 'waiting' ORDER BY q.queue_number ASC";
        return executeListQuery(sql, ps -> ps.setString(1, doctorCode));
    }

    public int countPatientsForDoctorToday(String doctorCode, LocalDate date) {
        String sql = "SELECT COUNT(*) FROM exam_queue WHERE doctor_code = ? AND DATE(created_at) = ?";
        return executeCountQuery(sql, doctorCode, Date.valueOf(date));
    }

    public int getMaxQueueNumberForDoctorToday(String doctorCode, LocalDate date) {
        String sql = "SELECT COALESCE(MAX(queue_number), 0) FROM exam_queue WHERE doctor_code = ? AND DATE(created_at) = ?";
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, doctorCode);
            ps.setDate(2, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return 0;
    }

    private String getSearchColumn(String field) {
        if (field == null) return "p.name";
        return switch (field.toLowerCase()) {
            case "search by doctor name" -> "pr_doctor.name";
            default -> "p.name";
        };
    }

    private ExamQueue extractExamQueueFromResultSet(ResultSet rs) throws SQLException {
        ExamQueue e = new ExamQueue();
        e.setId(rs.getLong("id"));
        e.setPatientCode(rs.getString("patient_code"));
        e.setDoctorCode(rs.getString("doctor_code"));
        e.setQueueNumber(rs.getInt("queue_number"));
        e.setStatus(rs.getString("status"));
        e.setCreatedBy(rs.getString("created_by"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) e.setCreatedAt(new Date(createdAt.getTime()));
        return e;
    }

    @FunctionalInterface
    private interface StatementSetter {
        void setParams(PreparedStatement ps) throws SQLException;
    }

    private int executeCountQuery(String sql, Object... params) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            setParameters(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return 0;
    }

    private boolean executeUpdate(String sql, Object... params) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            setParameters(ps, params);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    private void executeInsert(String sql, StatementSetter setter, java.util.function.LongConsumer idConsumer) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (setter != null) setter.setParams(ps);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) idConsumer.accept(keys.getLong(1));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private ExamQueue executeSingleQuery(String sql, StatementSetter setter) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (setter != null) setter.setParams(ps);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? extractExamQueueFromResultSet(rs) : null;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private List<ExamQueue> executeListQuery(String sql, StatementSetter setter) {
        List<ExamQueue> list = new ArrayList<>();
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (setter != null) setter.setParams(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ExamQueue eq = extractExamQueueFromResultSet(rs);
                    eq.setPatientName(rs.getString("patientName"));
                    eq.setDoctorName(rs.getString("doctorName"));
                    eq.setCreatedByName(rs.getString("createdByName"));
                    list.add(eq);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    private void setParameters(PreparedStatement ps, Object... params) throws SQLException {
        if (params == null) return;
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }
}
