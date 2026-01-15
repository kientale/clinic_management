package com.kien.project.clinicmanagement.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import com.kien.project.clinicmanagement.entity.Patient;
import com.kien.project.clinicmanagement.utils.ConnectionDatabase;

public class PatientDAO {

    // SQL base
    private static final String SELECT_PATIENT_QUERY = "SELECT * FROM patient_profile";
    private static final String COUNT_PATIENT_QUERY = "SELECT COUNT(*) FROM patient_profile";

    private static final String INSERT_PATIENT_QUERY = """
                INSERT INTO patient_profile
                (code, name, email, phone_number, address, date_of_birth, gender, citizen_id, profile_image)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_PATIENT_QUERY = """
                UPDATE patient_profile SET
                name = ?, email = ?, phone_number = ?, address = ?,
                date_of_birth = ?, gender = ?, citizen_id = ?, profile_image = ?
                WHERE code = ?
            """;

    private static final String DELETE_PATIENT_QUERY = "DELETE FROM patient_profile WHERE code = ?";

    // Hàm đếm tổng bệnh nhân
    public int countPatients() {
        return executeCountQuery(COUNT_PATIENT_QUERY);
    }

    // Hàm lấy bệnh nhân theo offset và limit
    public List<Patient> getPatients(int offset, int limit) {
        String sql = SELECT_PATIENT_QUERY + " ORDER BY id DESC LIMIT ? OFFSET ?";
        return executeQueryList(sql, stmt -> {
            stmt.setInt(1, limit);
            stmt.setInt(2, offset);
        });
    }

    // Hàm đếm số kết quả tìm kiếm bệnh nhân
    public int countSearchPatient(String keyword, String field) {
        String column = mapSearchField(field);
        String sql = COUNT_PATIENT_QUERY + " WHERE " + column + " LIKE ?";
        return executeCountQuery(sql, "%" + keyword + "%");
    }

    // Hàm tìm kiếm bệnh nhân
    public List<Patient> searchPatients(String keyword, String field, int offset, int limit) {
        String column = mapSearchField(field);
        String sql = SELECT_PATIENT_QUERY + " WHERE " + column + " LIKE ? ORDER BY id ASC LIMIT ? OFFSET ?";
        return executeQueryList(sql, stmt -> {
            stmt.setString(1, "%" + keyword + "%");
            stmt.setInt(2, limit);
            stmt.setInt(3, offset);
        });
    }

    // Lấy bệnh nhân theo patient code
    public Patient getByPatientCode(String patientCode) {
        String sql = SELECT_PATIENT_QUERY + " WHERE code = ?";
        return executeQuerySingle(sql, stmt ->
                stmt.setString(1, patientCode));
    }

    // Hàm lấy tất cả bệnh nhân
    public List<Patient> getAllPatients() {
        String sql = SELECT_PATIENT_QUERY + " ORDER BY id ASC";
        return executeQueryList(sql, null);
    }

    // Hàm thêm bệnh nhân
    public void addPatient(Patient patient) {
        executeUpdate(INSERT_PATIENT_QUERY, stmt -> {
            stmt.setString(1, patient.getCode());
            stmt.setString(2, patient.getName());
            stmt.setString(3, patient.getEmail());
            stmt.setString(4, patient.getPhoneNumber());
            stmt.setString(5, patient.getAddress());
            stmt.setDate(6, Date.valueOf(patient.getDateOfBirth()));
            stmt.setString(7, patient.getGender());
            stmt.setString(8, patient.getCitizenId());
            stmt.setString(9, patient.getProfileImage());
        });
    }

    // Hàm sửa bệnh nhân
    public void updatePatient(Patient patient) {
        executeUpdate(UPDATE_PATIENT_QUERY, stmt -> {
            stmt.setString(1, patient.getName());
            stmt.setString(2, patient.getEmail());
            stmt.setString(3, patient.getPhoneNumber());
            stmt.setString(4, patient.getAddress());
            stmt.setDate(5, Date.valueOf(patient.getDateOfBirth()));
            stmt.setString(6, patient.getGender());
            stmt.setString(7, patient.getCitizenId());
            stmt.setString(8, patient.getProfileImage());
            stmt.setString(9, patient.getCode());
        });
    }

    // Hàm xóa bệnh nhân
    public String deletePatient(String patientCode) {
        try (Connection conn = ConnectionDatabase.getConnection()) {
            conn.setAutoCommit(false);

            if (isPatientReferenced(conn, patientCode)) {
                return "Cannot delete patient because related data exists (exam queue, appointment, medical result, prescription)";
            }

            try (PreparedStatement patientProfileStmt = conn.prepareStatement(DELETE_PATIENT_QUERY)) {
                patientProfileStmt.setString(1, patientCode);
                patientProfileStmt.executeUpdate();

                conn.commit();
                return null;
            } catch (Exception e) {
                conn.rollback();
                logError("Error deleting patient: ", e);
                return "Error deleting patient: " + e.getMessage();
            }
        } catch (Exception e) {
            logError("Database error during delete patient", e);
            return "Database error: " + e.getMessage();
        }
    }

    // Hàm kiểm tra User có tham chiếu đến bảng khác không
    private boolean isPatientReferenced(Connection conn, String patientCode) {
        String[] queries = {
                "SELECT 1 FROM appointment WHERE patient_code = ? LIMIT 1",
                "SELECT 1 FROM exam_queue WHERE patient_code = ? LIMIT 1",
                "SELECT 1 FROM medical_result WHERE patient_code = ? LIMIT 1",
                "SELECT 1 FROM prescription WHERE patient_code = ? LIMIT 1"
        };

        for (String query : queries) {
            try (PreparedStatement stmt = conn.prepareStatement(query)) {
                stmt.setString(1, patientCode);
                if (query.contains("OR")) stmt.setString(2, patientCode);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) return true;
                }
            } catch (Exception e) {
                logError("Error checking reference for patient " + patientCode, e);
            }
        }
        return false;
    }

    // Code kiểm tra trùng lặp trường
    public boolean isExistingPatient(String code) {
        return checkExist("code", code, null);
    }

    public boolean isEmailTaken(String email, String excludePatientCode) {
        return checkExist("email", email, excludePatientCode);
    }

    public boolean isPhoneNumberTaken(String phone, String excludePatientCode) {
        return checkExist("phone_number", phone, excludePatientCode);
    }

    public boolean isCitizenIdTaken(String citizenId, String excludePatientCode) {
        return checkExist("citizen_id", citizenId, excludePatientCode);
    }

    // Hàm gen patient code mới
    public String generateNextPatientCode() {
        String sql = "SELECT MAX(code) FROM patient_profile WHERE code LIKE 'P%'";
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            if (rs.next() && rs.getString(1) != null) {
                // Lấy last code
                String lastCode = rs.getString(1);
                int num = Integer.parseInt(lastCode.substring(1));
                return String.format("P%03d", num + 1);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "P001";
    }

    // Tiện ích
    private boolean checkExist(String column, String value, String excludeCode) {
        String sql = COUNT_PATIENT_QUERY + " WHERE " + column + " = ?";
        if (excludeCode != null) sql += " AND code != ?";

        return executeCountQuery(sql, excludeCode == null ?
                new Object[]{value} : new Object[]{value, excludeCode}) > 0;
    }

    private String mapSearchField(String field) {
        if (field == null) return "name";
        return switch (field.toLowerCase()) {
            case "search by phone number" -> "phone_number";
            case "search by citizen id" -> "citizen_id";
            default -> "name";
        };
    }

    private Patient extractPatientFromResultSet(ResultSet rs) throws SQLException {
        Patient p = new Patient();
        p.setId(rs.getLong("id"));
        p.setCode(rs.getString("code"));
        p.setName(rs.getString("name"));
        p.setEmail(rs.getString("email"));
        p.setPhoneNumber(rs.getString("phone_number"));
        p.setAddress(rs.getString("address"));
        p.setDateOfBirth(rs.getDate("date_of_birth").toLocalDate());
        p.setGender(rs.getString("gender"));
        p.setCitizenId(rs.getString("citizen_id"));
        p.setProfileImage(rs.getString("profile_image"));
        p.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        return p;
    }

    // Generic query helper
    @FunctionalInterface
    private interface StatementSetter {
        void setParameters(PreparedStatement stmt) throws SQLException;
    }

    private List<Patient> executeQueryList(String sql, StatementSetter setter) {
        List<Patient> list = new ArrayList<>();
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (setter != null) setter.setParameters(stmt);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) list.add(extractPatientFromResultSet(rs));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    private Patient executeQuerySingle(String sql, StatementSetter setter) {
        List<Patient> result = executeQueryList(sql, setter);
        return result.isEmpty() ? null : result.get(0);
    }

    private int executeCountQuery(String sql, Object... params) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                stmt.setObject(i + 1, params[i]);
            }

            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getInt(1);

        } catch (Exception e) {
            e.printStackTrace();
        }
        return 0;
    }

    private void executeUpdate(String sql, StatementSetter setter) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            setter.setParameters(stmt);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void logError(String msg, Exception e) {
        System.err.println("[PatientDAO] " + msg);
        e.printStackTrace();
    }
}
