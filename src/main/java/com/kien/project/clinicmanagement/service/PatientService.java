package com.kien.project.clinicmanagement.service;

import java.time.ZoneId;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JTextField;

import com.kien.project.clinicmanagement.dao.PatientDAO;
import com.kien.project.clinicmanagement.dao.SystemLogDAO;
import com.kien.project.clinicmanagement.entity.Patient;
import com.kien.project.clinicmanagement.utils.Session;
import com.toedter.calendar.JDateChooser;

public class PatientService {

    private final PatientDAO patientDAO = new PatientDAO();
    private final SystemLogDAO logDAO = new SystemLogDAO();

    // Hàm đếm bệnh nhân
    public int countPatients() {
        return patientDAO.countPatients();
    }

    // Hàm lấy bệnh nhân theo offset và limit
    public List<Patient> getPatients(int offset, int limit) {
        return patientDAO.getPatients(offset, limit);
    }

    // Hàm tìm kiếm bệnh nhân và lấy bệnh nhân theo limit và offset
    public List<Patient> searchPatients(String keyword, String field, int offset, int limit) {
        logDAO.logAction(Session.getCurrentUser().getCode(), "Search patient");
        return patientDAO.searchPatients(keyword, field, offset, limit);
    }

    // Hàm đếm kết quả tìm kiếm
    public int countSearchPatients(String keyword, String field) {
        return patientDAO.countSearchPatient(keyword, field);
    }

    // Hàm lấy bệnh nhân theo patient code
    public Patient getByPatientCode(String code) {
        return patientDAO.getByPatientCode(code);
    }

    // Hàm kiểm tra bệnh nhân có tồn tại
    public boolean isExistingPatient(String code) {
        return patientDAO.isExistingPatient(code);
    }

    //Kiểm tra trùng lặp thông tin
    public boolean isPhoneNumberTaken(String phone, String excludeCode) {
        return patientDAO.isPhoneNumberTaken(phone, excludeCode);
    }

    public boolean isEmailTaken(String email, String excludeCode) {
        return patientDAO.isEmailTaken(email, excludeCode);
    }

    public boolean isCitizenIdTaken(String citizenId, String excludeCode) {
        return patientDAO.isCitizenIdTaken(citizenId, excludeCode);
    }

    // Thêm hoặc chỉnh sửa bệnh nhân
    public void saveOrUpdatePatient(Patient patient) {
        boolean isUpdate = isExistingPatient(patient.getCode());
        String currentUserCode = Session.getCurrentUser().getCode();

        if (isUpdate) {
            logDAO.logAction(currentUserCode, "Update patient");
            patientDAO.updatePatient(patient);
        } else {
            logDAO.logAction(currentUserCode, "Add new patient");
            patientDAO.addPatient(patient);
        }
    }

    // Xóa bệnh nhân
    public String deletePatient(String patientCode) {
        logDAO.logAction(Session.getCurrentUser().getCode(), "Delete patient");
        try {
            return patientDAO.deletePatient(patientCode);
        } catch (Exception e) {
            e.printStackTrace();
            return "Unexpected error: " + e.getMessage();
        }
    }

    // Gắn dữ liệu từ form vào đối tượng PatientProfile
    public void fillPatientData(Patient patient, JTextField nameField, JComboBox<String> genderCombo,
                                JDateChooser dobChooser, JTextField emailField, JTextField phoneField,
                                JTextField addressField, JTextField citizenIdField) {
        patient.setName(nameField.getText().trim());
        patient.setGender((String) genderCombo.getSelectedItem());
        patient.setDateOfBirth(dobChooser.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
        patient.setEmail(emailField.getText().trim());
        patient.setPhoneNumber(phoneField.getText().trim());
        patient.setAddress(addressField.getText().trim());
        patient.setCitizenId(citizenIdField.getText().trim());
    }

    public String generateNextPatientCode() {
        return patientDAO.generateNextPatientCode();
    }

    // ================== Hàm thống kê User ====================
    public int countByGender(String gender) {
        List<Patient> all = patientDAO.getAllPatients();
        if (all == null) return 0;
        return (int) all.stream()
                .filter(u -> u.getGender() != null && u.getGender().equalsIgnoreCase(gender))
                .count();
    }
}
