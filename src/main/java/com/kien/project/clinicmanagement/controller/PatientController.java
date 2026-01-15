package com.kien.project.clinicmanagement.controller;

import java.awt.Window;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import com.kien.project.clinicmanagement.entity.Patient;
import com.kien.project.clinicmanagement.entity.PrescriptionDetail;
import com.kien.project.clinicmanagement.service.PatientService;
import com.kien.project.clinicmanagement.service.PrescriptionDetailService;
import com.kien.project.clinicmanagement.utils.FormUtilities;
import com.kien.project.clinicmanagement.utils.Validator;
import com.kien.project.clinicmanagement.view.patient.PatientFormView;
import com.kien.project.clinicmanagement.view.patient.PatientManagementView;
import com.kien.project.clinicmanagement.view.patient.PatientProfileView;
import com.kien.project.clinicmanagement.view.prescription.PrescriptionDetailView;

public class PatientController {

    private final PatientManagementView patientManagementView;
    private PatientFormView patientFormView;
    private PatientProfileView patientProfileView;
    private final PatientService patientService = new PatientService();
    private final PrescriptionDetailService prescriptionDetailService = new PrescriptionDetailService();

    private List<Patient> currentPagePatients;
    private int totalPatients;
    private int totalPages;
    private int currentPage = 1;
    private final int rowsPerPage = 10;
    private int currentOffset;
    // Tìm kiếm
    private boolean isSearching = false;
    private String currentSearchKeyword = "";
    private String currentSearchField = "";
    private int totalSearchResults = 0;

    // Constructor
    public PatientController(PatientManagementView patientManagementView) {
        this.patientManagementView = patientManagementView;
        loadAllPatients();
        initHeaderActions();
        initCRUDActions();
        initPagingActions();
    }

    // Hàm lấy tất cả bệnh nhân
    public void loadAllPatients() {
        resetState();
        totalPatients = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalPatients / rowsPerPage));
        currentPage = 1;
        updateTable();
    }

    // Hàm reset biến trạng thái, không đụng UI
    private void resetState() {
        patientManagementView.getSearchField().setText("");
        isSearching = false;
        currentSearchKeyword = "";
        currentSearchField = "";
        totalSearchResults = 0;
        currentPage = 1;
        updateTable();
    }

    // Hàm cập nhật bảng người dùng với phân trang
    private void updateTable() {
        recalculatePagination();
        currentPagePatients = loadPagePatients();
        renderPatientTable(currentPagePatients, currentOffset, currentPage, totalPages);
    }

    // Hàm tính toán lại số trang
    private void recalculatePagination() {
        totalPatients = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalPatients / rowsPerPage));
        currentPage = Math.min(Math.max(currentPage,  1), totalPages);
        currentOffset = calculateOffset();
    }

    // Tính offset
    private int calculateOffset() {
        return (currentPage - 1) * rowsPerPage;
    }

    // Lấy danh sách patient 1 trang
    private List<Patient> loadPagePatients() {
        List<Patient> patients = fetchPatients(currentOffset);
        return (patients != null && !patients.isEmpty() ? patients : List.of());
    }

    // Render patient vào bảng
    private void renderPatientTable(List<Patient> patients, int offset, int page, int totalPages) {
        patientManagementView.renderPatientTable(patients, offset);
        patientManagementView.updatePageInfo(page, totalPages);
    }

    // Hàm trả về danh sách Petient theo các trường hợp
    private List<Patient> fetchPatients(int offset) {
        int limit = rowsPerPage;
        if (isSearching)
            return patientService.searchPatients(currentSearchKeyword, currentSearchField, offset, limit);
        return patientService.getPatients(offset, limit);
    }

    // Hàm lấy số lượng bệnh nhân
    private int getTotalCount() {
        if (isSearching)
            return totalSearchResults;
        return totalPatients;
    }

    // Gắn sự kiện cho header
    private void initHeaderActions() {
        // Gắn sự kiện chức năng phần Header
        patientManagementView.getSearchButton().addActionListener(e -> searchPatients());
        patientManagementView.getRefreshButton().addActionListener(e -> resetState());
        // Gắn sự kiện có phím tắt
        patientManagementView.getSearchField().addActionListener(e -> patientManagementView.getSearchButton().doClick());
    }

    // Hàm chức năng tìm kiếm người dùng
    private void searchPatients() {
        currentSearchKeyword = patientManagementView.getSearchField().getText().trim();
        currentSearchField = (String) patientManagementView.getSearchTypeCombo().getSelectedItem();

        // Nếu keyword trống -> trở về danh sách gốc
        if (currentSearchKeyword.isEmpty()) {
            loadAllPatients();
            return;
        }

        // Đặt trạng thái tìm kiếm
        isSearching = true;
        totalSearchResults = patientService.countSearchPatients(currentSearchKeyword, currentSearchField);

        if (totalSearchResults <= 0) {
            patientManagementView.showInfo("No patients found!");
            renderEmptyTable();
            return;
        }

        currentPage = 1;
        updateTable();
    }

    // Hàm tạo bảng trống khi không có kết quả
    private void renderEmptyTable() {
        patientManagementView.renderPatientTable(List.of(), 0);
        patientManagementView.updatePageInfo(1, 1);
    }

    private void initCRUDActions() {
        // Gắn sự kiện chức năng phần Footer
        patientManagementView.getAddPatientButton().addActionListener(e -> showPatientForm(null));
        patientManagementView.getEditPatientButton()
                .addActionListener(e -> editSelectedPatient(patientManagementView.getPatientTable().getSelectedRow()));
        patientManagementView.getDeletePatientButton().addActionListener(
                e -> deleteSelectedPatient(patientManagementView.getPatientTable().getSelectedRow()));
        patientManagementView.getPatientProfileButton()
                .addActionListener(e -> showPatientProfile(patientManagementView.getPatientTable().getSelectedRow()));
    }

    // Code thêm / sửa bệnh nhân
    public void showPatientForm(Patient patient) {
        JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(patientManagementView);
        patientFormView = new PatientFormView(owner, patient);

        initPatientFormActions();
        applyRealtimeValidation();

        patientFormView.showPatientForm();
    }

    // Hàm gắn chức năng cho PatientForm
    public void initPatientFormActions() {
        patientFormView.getSaveButton().addActionListener(e -> handleSavePatient());
        patientFormView.getCancelButton().addActionListener(e -> patientFormView.dispose());
    }

    // Áp dụng kiểm tra realtime cho từng field
    private void applyRealtimeValidation() {
        FormUtilities.validateOnFocusLost(
                patientFormView.getNameField(),
                Validator::isValidName,
                "Full name must not contain digits or special characters."
        );

        FormUtilities.validateOnFocusLost(
                patientFormView.getEmailField(),
                Validator::isValidEmail,
                "Invalid email format."
        );

        FormUtilities.validateOnFocusLost(
                patientFormView.getPhoneNumberField(),
                Validator::isValidPhone,
                "Phone number must start with 0 and be 10 digits."
        );

        FormUtilities.validateOnFocusLost(
                patientFormView.getCitizenIdField(),
                Validator::isValidCitizenId,
                "Citizen ID must be 9 or 12 digits."
        );
    }

    // Hàm lưu Patient
    private void handleSavePatient() {
        Patient existingPatient = patientFormView.getPatient();
        boolean isUpdate = existingPatient != null && patientService.isExistingPatient(existingPatient.getCode());

        Patient patient = collectPatientData(existingPatient, isUpdate);
        String validationErrors = validatePatient(patient, isUpdate);

        if (!validationErrors.isEmpty()) {
            patientFormView.showWarning("Please fix the following errors:\n\n" + validationErrors);
            return;
        }

        savePatient(patient);
        afterSave(isUpdate);
    }

    // Hàm lấy dữ liệu từ Form
    private Patient collectPatientData (Patient existingPatient, boolean isUpdate) {
        Patient patient = isUpdate ? existingPatient : new Patient();

        if (!isUpdate) {
            patient.setCode(patientService.generateNextPatientCode());
            patient.setProfileImage("/images/for_avatar/avt_default.png");
        }

        patient.setName(patientFormView.getNameField().getText().trim());
        patient.setEmail(patientFormView.getEmailField().getText().trim());
        patient.setPhoneNumber(patientFormView.getPhoneNumberField().getText().trim());
        patient.setAddress(patientFormView.getAddressField().getText().trim());
        patient.setCitizenId(patientFormView.getCitizenIdField().getText().trim());
        patient.setGender((String) patientFormView.getGenderComboBox().getSelectedItem());

        Date selected = patientFormView.getDobChooser().getDate();
        if (selected != null) {
            patient.setDateOfBirth(new java.sql.Date(selected.getTime()).toLocalDate());
        }

        return patient;
    }

    // Hàm validate dữ liệu
    private String validatePatient(Patient patient, boolean isUpdate) {
        StringBuilder errors = new StringBuilder();

        String name = patient.getName();
        String email = patient.getEmail();
        String phoneNumber = patient.getPhoneNumber();
        String address = patient.getAddress();
        String citizenId = patient.getCitizenId();
        LocalDate date = patient.getDateOfBirth();

        if (FormUtilities.isEmpty(name, email, phoneNumber, address, citizenId) || date == null) {
            errors.append("- Please fill in all required fields and select a valid date of birth.\n");
        }

        // Validate định dạng
        if(!Validator.isValidName(name)) errors.append("- Invalid full name.\n");
        if (!Validator.isValidEmail(email)) errors.append("- Invalid email format.\n");
        if (!Validator.isValidPhone(phoneNumber)) errors.append("- Invalid phone number.\n");
        if (!Validator.isValidCitizenId(citizenId)) errors.append("- Invalid citizen ID.\n");
        if (date != null && Validator.isValidDob(date)) errors.append("- Date of birth cannot be in the future.\n");

        String currentCode = isUpdate ? patient.getCode() : null;
        if (patientService.isEmailTaken(email, currentCode))
            errors.append("- Email is already registered.\n");
        if (patientService.isPhoneNumberTaken(phoneNumber, currentCode))
            errors.append("- Phone number is already registered.\n");
        if (patientService.isCitizenIdTaken(citizenId, currentCode))
            errors.append("- Citizen ID is already registered.\n");

        return errors.toString();
    }

    private void savePatient(Patient patient) {
        patientService.saveOrUpdatePatient(patient);
    }

    private void afterSave(boolean isUpdate) {
        patientFormView.setSaved(true);
        patientFormView.dispose();
        if (!isUpdate) currentPage = 1;
        updateTable();
        patientManagementView.showInfo("Patient " + (isUpdate ? "updated" : "created") + " successfully.");

    }

    // Code làm việc với bệnh nhân trong bảng
    private boolean isRowSelected(int rowIndex) {
        // Thông báo nếu không có dữ liệu
        if (currentPagePatients == null || currentPagePatients.isEmpty()) {
            patientManagementView.showWarning("No patients available.");
            return true;
        }

        // Nếu chưa chọn hoặc chọn chưa hợp lệ
        if (rowIndex < 0 || rowIndex >= currentPagePatients.size()) {
            patientManagementView.showWarning("Please select a valid user.");
            return true;
        }
        return false;
    }

    // Hàm lấy Patient từ trang
    private Patient getSelectedPatient(int rowIndex) {
        return currentPagePatients.get(rowIndex);
    }


    // Chỉnh sửa bệnh nhân
    public void editSelectedPatient(int rowIndex) {
        if (isRowSelected(rowIndex))
            return;

        Patient selectedPatient = getSelectedPatient(rowIndex);
        Patient fullPatient = patientService.getByPatientCode(selectedPatient.getCode());

        if (fullPatient == null) {
            patientManagementView.showError("Patient not found.");
            return;
        }

        showPatientForm(fullPatient);
    }

    // Xóa người dùng
    public void deleteSelectedPatient(int rowIndex) {
        if (isRowSelected(rowIndex))
            return;

        Patient selectedPatient = getSelectedPatient(rowIndex);

        if (!patientManagementView.confirmDeletePatient(selectedPatient))
            return;

        String result = patientService.deletePatient(selectedPatient.getCode());

        if (result == null) {
            adjustPaginationAfterDelete();
            updateTable();
            patientManagementView.showInfo("Patient deleted successfully.");
        } else {
            patientManagementView.showError(result);
        }
    }

    // Hàm căn chỉnh lại trang khi xóa
    private void adjustPaginationAfterDelete() {
        int totalUsers = patientService.countPatients();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalUsers / rowsPerPage));
        if (currentPage > totalPages)
            currentPage = totalPages;
    }

    private void showPatientProfile(int rowIndex) {
        if (isRowSelected(rowIndex))
            return;

        Patient selectedPatient = getSelectedPatient(rowIndex);
        Patient patient = patientService.getByPatientCode(selectedPatient.getCode());

        if (patient == null) {
            patientManagementView.showError("Patient not found.");
            return;
        }

        patientProfileView = new PatientProfileView((JFrame) SwingUtilities.getWindowAncestor(patientManagementView),
                patient);
        initPatientProfileActions();
        patientProfileView.setVisible(true);
    }

    public void initPatientProfileActions() {
        patientProfileView.getEditProfileButton()
                .addActionListener(e -> showPatientForm(patientProfileView.getPatient()));
        patientProfileView.getViewPrescriptionDetailButton().addActionListener(
                e -> viewPrescriptionDetail(patientProfileView.getPrescriptionTable().getSelectedRow()));
    }

    private void viewPrescriptionDetail(int rowIndex) {
        if (rowIndex < 0)
            return;

        JTable table = patientProfileView.getPrescriptionTable();
        Object value = table.getValueAt(rowIndex, 0);
        long prescriptionId = Long.parseLong(value.toString());
        List<PrescriptionDetail> details = prescriptionDetailService
                .getPrescriptionDetailsByPrescriptionId(prescriptionId);
        Window owner = SwingUtilities.getWindowAncestor(patientProfileView);
        PrescriptionDetailView dialog = new PrescriptionDetailView(owner, prescriptionId);
        dialog.renderPrescriptionDetailTable(details, 0);
        dialog.setVisible(true);
    }

    private void initPagingActions() {
        // Gắn sự kiện nút phần trang
        patientManagementView.getPrevPageButton().addActionListener(e -> previousPage());
        patientManagementView.getNextPageButton().addActionListener(e -> nextPage());
    }

    public void nextPage() {
        if (currentPage < totalPages) {
            currentPage++;
            updateTable();
        }
    }

    public void previousPage() {
        if (currentPage > 1) {
            currentPage--;
            updateTable();
        }
    }
}
