package com.kien.project.clinicmanagement.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import org.mindrot.jbcrypt.BCrypt;

import com.kien.project.clinicmanagement.entity.User;
import com.kien.project.clinicmanagement.utils.ConnectionDatabase;

public class UserDAO {

    // SQL base
    private static final String SELECT_USER_QUERY = """
                SELECT a.*, p.name, p.email, p.phone_number, p.address,
                       p.date_of_birth, p.gender, p.citizen_id, p.profile_image
                FROM account a
                JOIN profile p ON a.code = p.user_code
            """;

    private static final String COUNT_USER_QUERY = """
                SELECT COUNT(*)
                FROM account a
                JOIN profile p ON a.code = p.user_code
            """;

    private static final String INSERT_ACCOUNT_QUERY = """
                INSERT INTO account (username, password_hash, code, role)
                VALUES (?, ?, ?, ?)
            """;

    private static final String INSERT_PROFILE_QUERY = """
                INSERT INTO profile (user_code, name, email, phone_number, address,
                                     date_of_birth, gender, citizen_id, profile_image)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_ACCOUNT_QUERY = """
                UPDATE account SET username = ?, role = ? WHERE code = ?
            """;

    private static final String UPDATE_PROFILE_QUERY = """
                UPDATE profile SET
                name = ?, email = ?, phone_number = ?, address = ?,
                date_of_birth = ?, gender = ?, citizen_id = ?, profile_image = ?
                WHERE user_code = ?
            """;

    private static final String DELETE_ACCOUNT_QUERY = "DELETE FROM account WHERE code = ?";
    private static final String DELETE_PROFILE_QUERY = "DELETE FROM profile WHERE user_code = ?";
    private static final String FIND_BY_USERNAME_QUERY = SELECT_USER_QUERY + " WHERE a.username = ?";

    // Authentication
    public User checkLogin(String username, String password) {
        User user = executeQuerySingle(FIND_BY_USERNAME_QUERY, stmt ->
                stmt.setString(1, username));
        if (user != null && BCrypt.checkpw(password, user.getPasswordHash())) {
            return user;
        }
        return null;
    }

    public User findByUsername(String username) {
        return executeQuerySingle(FIND_BY_USERNAME_QUERY, stmt ->
                stmt.setString(1, username));
    }

    public void updatePassword(Long userId, String newPassword) {
        String sql = "UPDATE account SET password_hash = ? WHERE id = ?";
        String hashed = BCrypt.hashpw(newPassword, BCrypt.gensalt());
        executeUpdate(sql, stmt -> {
            stmt.setString(1, hashed);
            stmt.setLong(2, userId);
        });
    }

    public boolean updatePasswordByUserCode(String userCode, String hashedPassword) {
        String sql = "UPDATE account SET password_hash = ? WHERE code = ?";
        return executeUpdate(sql, stmt -> {
            stmt.setString(1, hashedPassword);
            stmt.setString(2, userCode);
        });
    }

    // Hàm lấy tổng số người dùng
    public int countUsers(String role) {
        String sql = COUNT_USER_QUERY;
        if (hasFilter(role)) sql += " WHERE a.role = ?";
        return executeCountQuery(sql, hasFilter(role) ? new Object[]{role} : new Object[]{});
    }

    // Hàm ly người dùng theo role,offset và limit
    public List<User> getUsers(String role, int offset, int limit) {
        String sql = SELECT_USER_QUERY +
                (hasFilter(role) ? " WHERE a.role = ?" : "") +
                " ORDER BY a.id DESC LIMIT ? OFFSET ?";

        return executeQueryList(sql, stmt -> {
            int i = 1;
            if (hasFilter(role)) stmt.setString(i++, role);
            stmt.setInt(i++, limit);
            stmt.setInt(i, offset);
        });
    }

    // Hàm đếm kết quả tìm kiếm người dùng
    public int countSearchUsers(String keyword, String field, String role) {
        String column = mapSearchField(field);
        String sql = COUNT_USER_QUERY + " WHERE " + column + " LIKE ?";
        if (hasFilter(role)) sql += " AND a.role = ?";
        return executeCountQuery(sql,
                // Nếu có role thì tìm kiếm theo role đó
                hasFilter(role) ? new Object[]{"%" + keyword + "%", role}
                        : new Object[]{"%" + keyword + "%"});
    }

    // Hàm tìm kiếm người dùng
    public List<User> searchUsers(String keyword, String field, String role, int offset, int limit) {
        String column = mapSearchField(field);
        String sql = SELECT_USER_QUERY +
                " WHERE " + column + " LIKE ?" +
                (hasFilter(role) ? " AND a.role = ?" : "") +
                " ORDER BY a.id DESC LIMIT ? OFFSET ?";

        return executeQueryList(sql, stmt -> {
            int i = 1;
            stmt.setString(i++, "%" + keyword + "%");

            if (hasFilter(role)) stmt.setString(i++, role);
            stmt.setInt(i++, limit);
            stmt.setInt(i, offset);
        });
    }

    public List<User> getAllUsers() {
        String sql = SELECT_USER_QUERY + " ORDER BY a.id ASC";
        return executeQueryList(sql, null);
    }

    public User getByUserCode(String userCode) {
        String sql = SELECT_USER_QUERY + " WHERE a.code = ?";
        return executeQuerySingle(sql, stmt ->
                stmt.setString(1, userCode));
    }

    // Hàm thêm user
    public void addUser(User user) {
        try (Connection conn = ConnectionDatabase.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement accStmt = conn.prepareStatement(INSERT_ACCOUNT_QUERY);
                 PreparedStatement proStmt = conn.prepareStatement(INSERT_PROFILE_QUERY)) {

                accStmt.setString(1, user.getUsername());
                accStmt.setString(2, user.getPasswordHash());
                accStmt.setString(3, user.getCode());
                accStmt.setString(4, user.getRole());
                accStmt.executeUpdate();

                proStmt.setString(1, user.getCode());
                proStmt.setString(2, user.getName());
                proStmt.setString(3, user.getEmail());
                proStmt.setString(4, user.getPhoneNumber());
                proStmt.setString(5, user.getAddress());
                proStmt.setDate(6, Date.valueOf(user.getDateOfBirth()));
                proStmt.setString(7, user.getGender());
                proStmt.setString(8, user.getCitizenId());
                proStmt.setString(9, user.getProfileImage());
                proStmt.executeUpdate();

                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                logError("Error during addUser transaction", e);
            }
        } catch (Exception e) {
            logError("Database error during addUser", e);
        }
    }

    // Hàm sửa người dùng
    public void updateUser(User user) {
        try (Connection conn = ConnectionDatabase.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement accStmt = conn.prepareStatement(UPDATE_ACCOUNT_QUERY);
                 PreparedStatement proStmt = conn.prepareStatement(UPDATE_PROFILE_QUERY)) {

                accStmt.setString(1, user.getUsername());
                accStmt.setString(2, user.getRole());
                accStmt.setString(3, user.getCode());
                accStmt.executeUpdate();

                proStmt.setString(1, user.getName());
                proStmt.setString(2, user.getEmail());
                proStmt.setString(3, user.getPhoneNumber());
                proStmt.setString(4, user.getAddress());
                proStmt.setDate(5, Date.valueOf(user.getDateOfBirth()));
                proStmt.setString(6, user.getGender());
                proStmt.setString(7, user.getCitizenId());
                proStmt.setString(8, user.getProfileImage());
                proStmt.setString(9, user.getCode());
                proStmt.executeUpdate();

                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                logError("Error updating user", e);
            }
        } catch (Exception e) {
            logError("Database error during updateUser", e);
        }
    }

    // Hàm xóa người dùng
    public String deleteUser(String userCode) {
        try (Connection conn = ConnectionDatabase.getConnection()) {
            conn.setAutoCommit(false);

            // Kiểm tra tham chiếu đến bảng khác
            if (isUserReferenced(conn, userCode)) {
                return "Cannot delete user because related data exists (exam queue, appointment, etc.)";
            }

            try (PreparedStatement profileStmt = conn.prepareStatement(DELETE_PROFILE_QUERY);
                 PreparedStatement accountStmt = conn.prepareStatement(DELETE_ACCOUNT_QUERY)) {

                profileStmt.setString(1, userCode);
                profileStmt.executeUpdate();

                accountStmt.setString(1, userCode);
                accountStmt.executeUpdate();

                conn.commit();
                return null;
            } catch (Exception e) {
                conn.rollback();
                logError("Error deleting user", e);
                return "Error deleting user: " + e.getMessage();
            }
        } catch (Exception e) {
            logError("Database error during deleteUser", e);
            return "Database error: " + e.getMessage();
        }
    }

    // Hàm kiểm tra User có tham chiếu đến bảng khác không
    private boolean isUserReferenced(Connection conn, String userCode) {
        String[] queries = {
                "SELECT 1 FROM exam_queue WHERE created_by = ? LIMIT 1",
                "SELECT 1 FROM appointment WHERE doctor_code = ? LIMIT 1",
                "SELECT 1 FROM medical_result WHERE doctor_code = ? LIMIT 1",
                "SELECT 1 FROM system_log WHERE user_code = ? LIMIT 1"
        };

        for (String sql : queries) {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, userCode);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) return true;
                }
            } catch (Exception e) {
                logError("Error checking reference for user " + userCode, e);
            }
        }
        return false;
    }

    public boolean isExistingUser(String userCode) {
        return checkExist("a.code", userCode, null);
    }

    private String mapSearchField(String field) {
        if (field == null) return "p.name";
        return switch (field.toLowerCase()) {
            case "search by address" -> "p.address";
            case "search by phone number" -> "p.phone_number";
            case "search by citizen id" -> "p.citizen_id";
            default -> "p.name";
        };
    }

    private boolean hasFilter(String role) {
        return role != null && !"ALL".equalsIgnoreCase(role);
    }

    // Code kiểm tra trường trùng lặp
    public boolean isEmailTaken(String email, String exclude) {
        return checkExist("p.email", email, exclude);
    }

    public boolean isPhoneNumberTaken(String phone, String exclude) {
        return checkExist("p.phone_number", phone, exclude);
    }

    public boolean isCitizenIdTaken(String id, String exclude) {
        return checkExist("p.citizen_id", id, exclude);
    }

    public boolean isUsernameTaken(String username, String exclude) {
        return checkExist("a.username", username, exclude);
    }

    private boolean checkExist(String column, String value, String exclude) {
        String sql = COUNT_USER_QUERY + " WHERE " + column + " = ?";
        if (exclude != null) sql += " AND a.code != ?";
        return executeCountQuery(sql, exclude == null ? new Object[]{value} : new Object[]{value, exclude}) > 0;
    }


    // Hàm lấy lịch sử người dùng
    public List<String> getActivityLogs(String userCode) {
        List<String> logs = new ArrayList<>();
        String sql = "SELECT action, timestamp FROM system_log WHERE user_code = ? ORDER BY timestamp DESC";
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, userCode);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    // Tạo log ghi lịch sử người dùng
                    logs.add(rs.getTimestamp("timestamp") + " - " + rs.getString("action"));
                }
            }
        } catch (Exception e) {
            logError("Error getting activity logs", e);
        }
        return logs;
    }

    // Hàm gen user code mới
    public String generateNextUserCode() {
        String sql = "SELECT MAX(code) FROM account WHERE code LIKE 'U%'";
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            if (rs.next() && rs.getString(1) != null) {
                int number = Integer.parseInt(rs.getString(1).substring(1));
                return String.format("U%03d", number + 1);
            }
        } catch (Exception e) {
            logError("Error generating next user code", e);
        }
        return "U001";
    }

    private User extractUserFromResultSet(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setCode(rs.getString("code"));
        u.setRole(rs.getString("role"));
        u.setName(rs.getString("name"));
        u.setEmail(rs.getString("email"));
        u.setPhoneNumber(rs.getString("phone_number"));
        u.setAddress(rs.getString("address"));
        u.setDateOfBirth(rs.getDate("date_of_birth").toLocalDate());
        u.setGender(rs.getString("gender"));
        u.setCitizenId(rs.getString("citizen_id"));
        u.setProfileImage(rs.getString("profile_image"));
        return u;
    }


    // =============================
    // 🔹 GENERIC QUERY HELPERS
    // =============================
    @FunctionalInterface
    private interface StatementSetter {
        void setParameters(PreparedStatement stmt) throws SQLException;
    }

    private List<User> executeQueryList(String sql, StatementSetter setter) {
        List<User> list = new ArrayList<>();
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (setter != null) setter.setParameters(stmt);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) list.add(extractUserFromResultSet(rs));
            }
        } catch (Exception e) {
            logError("Error executing query list", e);
        }
        return list;
    }

    private User executeQuerySingle(String sql, StatementSetter setter) {
        List<User> result = executeQueryList(sql, setter);
        return result.isEmpty() ? null : result.get(0);
    }

    private int executeCountQuery(String sql, Object... params) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                stmt.setObject(i + 1, params[i]);
            }

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (Exception e) {
            logError("Error executing count query", e);
        }
        return 0;
    }

    private boolean executeUpdate(String sql, StatementSetter setter) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            setter.setParameters(stmt);
            stmt.executeUpdate();
            return true;
        } catch (Exception e) {
            logError("Error executing update: " + sql, e);
        }
        return false;
    }

    private void logError(String msg, Exception e) {
        System.err.println("[UserDAO] " + msg);
        e.printStackTrace();
    }
}
