package com.kien.project.clinicmanagement.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import com.kien.project.clinicmanagement.entity.Medicine;
import com.kien.project.clinicmanagement.utils.ConnectionDatabase;

public class MedicineDAO {

    // SQL base
    private static final String SELECT_MEDICINE_QUERY = "SELECT * FROM medicine";
    private static final String COUNT_MEDICINE_QUERY = "SELECT COUNT(*) FROM medicine";

    private static final String INSERT_MEDICINE_QUERY = """
                INSERT INTO medicine
                (code, name, description, unit, price, max_age, min_age, quantity)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_MEDICINE_QUERY = """
                UPDATE medicine SET
                name = ?, description = ?, unit = ?, price = ?, max_age = ?, min_age = ?, quantity = ?
                WHERE code = ?
            """;

    private static final String DELETE_MEDICINE_QUERY = "DELETE FROM medicine WHERE code = ?";


    // Hàm đếm tổng số thuốc
    public int countMedicines() {
        return executeCountQuery(COUNT_MEDICINE_QUERY);
    }

    // Hàm lấy thuốc theo offset và limit
    public List<Medicine> getMedicines(int offset, int limit) {
        String sql = SELECT_MEDICINE_QUERY + " ORDER BY id DESC LIMIT ? OFFSET ?";
        return executeQueryList(sql, stmt -> {
            stmt.setInt(1, limit);
            stmt.setInt(2, offset);
        });
    }

    // Hàm lấy tất cả thuốc
    public List<Medicine> getAllMedicines() {
        String sql = SELECT_MEDICINE_QUERY + " ORDER BY id ASC";
        return executeQueryList(sql, null);
    }

    // Hàm đếm tổng kết quả
    public int countSearchMedicines(String keyword, String field) {
        String column = mapSearchField(field);
        String sql = COUNT_MEDICINE_QUERY + " WHERE " + column + " LIKE ?";
        return executeCountQuery(sql, "%" + keyword + "%");
    }

    // Hàm tìm kiếm thuốc
    public List<Medicine> searchMedicines(String keyword, String field, int offset, int limit) {
        String column = mapSearchField(field);
        String sql = SELECT_MEDICINE_QUERY + " WHERE " + column + " LIKE ? ORDER BY id ASC LIMIT ? OFFSET ?";
        return executeQueryList(sql, stmt -> {
            stmt.setString(1, "%" + keyword + "%");
            stmt.setInt(2, limit);
            stmt.setInt(3, offset);
        });
    }

    // Hàm lấy thuốc theo medicine code
    public Medicine getByMedicineCode(String code) {
        String sql = SELECT_MEDICINE_QUERY + " WHERE code = ?";
        return executeQuerySingle(sql, stmt ->
                stmt.setString(1, code));
    }

    // Hàm thêm thuốc
    public void addMedicine(Medicine medicine) {
        executeUpdate(INSERT_MEDICINE_QUERY, stmt -> {
            stmt.setString(1, medicine.getCode());
            stmt.setString(2, medicine.getName());
            stmt.setString(3, medicine.getDescription());
            stmt.setString(4, medicine.getUnit());
            stmt.setBigDecimal(5, medicine.getPrice());
            stmt.setInt(6, medicine.getMaxAge());
            stmt.setInt(7, medicine.getMinAge());
            stmt.setInt(8, medicine.getQuantity());
        });
    }

    // Hàm sửa thuốc
    public void updateMedicine(Medicine medicine) {
        executeUpdate(UPDATE_MEDICINE_QUERY, stmt -> {
            stmt.setString(1, medicine.getName());
            stmt.setString(2, medicine.getDescription());
            stmt.setString(3, medicine.getUnit());
            stmt.setBigDecimal(4, medicine.getPrice());
            stmt.setInt(5, medicine.getMaxAge());
            stmt.setInt(6, medicine.getMinAge());
            stmt.setInt(7, medicine.getQuantity());
            stmt.setString(8, medicine.getCode());
        });
    }

    // Hàm xóa thuốc
    public void deleteMedicine(String code) {
        executeUpdate(DELETE_MEDICINE_QUERY, stmt ->
                stmt.setString(1, code));
    }

    // Hàm cập nhật số lượng thuốc
    public boolean updateQuantity(String medicineCode, int newQuantity) {
        String sql = "UPDATE medicine SET quantity = ? WHERE code = ?";
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, newQuantity);
            stmt.setString(2, medicineCode);
            return stmt.executeUpdate() > 0;

        } catch (Exception e) {
            logError("Error updating quantity for medicine " + medicineCode, e);
            return false;
        }
    }

    // Hàm thêm số lượng thuốc
    public boolean addStock(String code, int addedQuantity) {
        String sql = "UPDATE medicine SET quantity = quantity + ? WHERE code = ?";
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, addedQuantity);
            stmt.setString(2, code);
            return stmt.executeUpdate() > 0;

        } catch (Exception e) {
            logError("Error adding stock for medicine " + code, e);
            return false;
        }
    }


    // Code kiểm tra trùng lặp trường
    public boolean isExistingMedicine(String code) {
        return checkExist("code", code, null);
    }

    public boolean isExistingName(String name, String excludeCode) {
        return checkExist("name", name, excludeCode);
    }


    // Hàm gen patient code mới
    public String generateNextMedicineCode() {
        String sql = "SELECT MAX(code) FROM medicine WHERE code LIKE 'MED%'";
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            if (rs.next() && rs.getString(1) != null) {
                String lastCode = rs.getString(1);
                int num = Integer.parseInt(lastCode.substring(3));
                return String.format("MED%03d", num + 1);
            }
        } catch (Exception e) {
            logError("Error generating next medicine code", e);
        }
        return "MED001";
    }


    // Tiện ích
    private boolean checkExist(String column, String value, String excludeCode) {
        String sql = COUNT_MEDICINE_QUERY + " WHERE " + column + " = ?";
        if (excludeCode != null) sql += " AND code != ?";

        return executeCountQuery(sql, excludeCode == null ?
                new Object[]{value} : new Object[]{value, excludeCode}) > 0;
    }

    private String mapSearchField(String field) {
        if (field == null) return "name";
        return switch (field.toLowerCase()) {
            case "search by unit" -> "unit";
            default -> "name";
        };
    }

    private Medicine extractMedicineFromResultSet(ResultSet rs) throws SQLException {
        Medicine m = new Medicine();
        m.setId(rs.getLong("id"));
        m.setCode(rs.getString("code"));
        m.setName(rs.getString("name"));
        m.setDescription(rs.getString("description"));
        m.setUnit(rs.getString("unit"));
        m.setPrice(rs.getBigDecimal("price"));
        m.setMaxAge(rs.getInt("max_age"));
        m.setMinAge(rs.getInt("min_age"));
        m.setQuantity(rs.getInt("quantity"));
        return m;
    }


    // Generic query helper
    @FunctionalInterface
    private interface StatementSetter {
        void setParameters(PreparedStatement stmt) throws SQLException;
    }

    private List<Medicine> executeQueryList(String sql, StatementSetter setter) {
        List<Medicine> list = new ArrayList<>();
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (setter != null) setter.setParameters(stmt);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) list.add(extractMedicineFromResultSet(rs));
            }

        } catch (Exception e) {
            logError("Error executing query list", e);
        }
        return list;
    }

    private Medicine executeQuerySingle(String sql, StatementSetter setter) {
        List<Medicine> result = executeQueryList(sql, setter);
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
            logError("Error executing count query", e);
        }
        return 0;
    }

    private void executeUpdate(String sql, StatementSetter setter) {
        try (Connection conn = ConnectionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            setter.setParameters(stmt);
            stmt.executeUpdate();
        } catch (Exception e) {
            logError("Error executing update", e);
        }
    }

    private void logError(String msg, Exception e) {
        System.err.println("[MedicineDAO] " + msg);
        e.printStackTrace();
    }
}