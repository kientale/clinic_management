package com.kien.project.clinicmanagement.controller;

import java.time.LocalDate;
import java.util.Date;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import com.kien.project.clinicmanagement.entity.Patient;
import com.kien.project.clinicmanagement.service.PatientService;
import com.kien.project.clinicmanagement.utils.FormUtilities;
import com.kien.project.clinicmanagement.utils.Validator;
import com.kien.project.clinicmanagement.view.patient.PatientFormView;
import com.kien.project.clinicmanagement.view.patient.PatientSelectionView;

public class PatientSelectionController {
	private final PatientSelectionView patientSelectionView;
	private final PatientService patientService = new PatientService();
	private PatientFormView patientFormView;

	private String selectedPatientCode;

	private List<Patient> currentPagePatients;
	private int totalPatients;
	private int totalPages;
	private int currentPage = 1;
	private final int rowsPerPage = 10;
	// Tìm kiếm
	private boolean isSearching = false;
	private String currentSearchKeyword = "";
	private String currentSearchField = "";
	private int totalSearchResults = 0;

	public PatientSelectionController(PatientSelectionView patientSelectionView) {
		this.patientSelectionView = patientSelectionView;
		loadAllPatients();
		initHeaderActions();
		initCRUDActions();
		initPagingActions();
	}

    // Hàm reset trạng thái
    private void resetState() {
        patientSelectionView.getSearchField().setText("");
        isSearching = false;
        currentSearchKeyword = "";
        currentSearchField = "";
        totalSearchResults = 0;
        currentPage = 1;
        updateTable();
    }

    private void loadAllPatients() {
        resetState();
        totalPatients = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalPatients / rowsPerPage));
        currentPage = 1;
        updateTable();
    }

    private void updateTable() {
        // Đảm bảo totalPages luôn đúng
        totalPatients = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalPatients / rowsPerPage));

        currentPage = Math.max(1, Math.min(currentPage, totalPages));
        int offset = (currentPage - 1) * rowsPerPage;

        List<Patient> pagePatients = fetchPatients(offset, rowsPerPage);
        currentPagePatients = (pagePatients != null) ? pagePatients : List.of();

        patientSelectionView.renderPatientTable(currentPagePatients, offset);
        patientSelectionView.updatePageInfo(currentPage, totalPages);
    }

    // Hàm trả về danh sách bệnh nhân
    private List<Patient> fetchPatients(int offset, int limit) {
        if (isSearching)
            return patientService.searchPatients(currentSearchKeyword, currentSearchField, offset, limit);
        return patientService.getPatients(offset, limit);
    }

    // Hàm lấy số lượng bệnh nhân
    private int getTotalCount() {
        if (isSearching)
            return totalSearchResults;
        return patientService.countPatients();
    }

	// Gắn sự kiện cho header
	public void initHeaderActions() {
		// ----- Gắn sự kiện nút phần header ------
		patientSelectionView.getSearchButton().addActionListener(e -> searchPatients());
		patientSelectionView.getRefreshButton().addActionListener(e -> resetState());
		// ----- Gắn sự kiện cho bàn phím ------
		patientSelectionView.getSearchField().addActionListener(e -> patientSelectionView.getSearchButton().doClick());
	}

    // Hàm tìm kiếm bệnh nhân
	private void searchPatients() {
		currentSearchKeyword = patientSelectionView.getSearchField().getText().trim();
		currentSearchField = (String) patientSelectionView.getSearchCombo().getSelectedItem();

        // Nếu keyword trống -> trả về danh sách gốc
		if (currentSearchKeyword.isEmpty()) {
			loadAllPatients();
			return;
		}

        // Đặt trạng thái tìm kiếm
		isSearching = true;
		totalSearchResults = patientService.countSearchPatients(currentSearchKeyword, currentSearchField);
		
		if (totalSearchResults <= 0) {
			patientSelectionView.showInfo("No patients found!");
			renderEmptyTable();
			return;
		}
		
		currentPage = 1;
		updateTable();
	}

    // Hàm tạo bảng trống
	private void renderEmptyTable() {
		patientSelectionView.renderPatientTable(List.of(), 0);
		patientSelectionView.updatePageInfo(1, 1);
	}
	

	// Gắn sự kiện cho CRUD
	public void initCRUDActions() {
		patientSelectionView.getSelectButton()
				.addActionListener(e -> selectPatient(patientSelectionView.getPatientTable().getSelectedRow()));
		patientSelectionView.getAddNewPatientButton().addActionListener(e -> showPatientForm(null));
	}

    // Hàm chọn bệnh nhân
	private void selectPatient(int rowIndex) {
		if (!isRowSelected(rowIndex))
			return;

		Patient selectedPatient = getSelectedPatient(rowIndex);
		selectedPatientCode = selectedPatient.getCode();
		patientSelectionView.dispose();
	}

    // Code thêm / sửa bệnh nhân
    public void showPatientForm(Patient patient) {
        JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(patientSelectionView);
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

    private void handleSavePatient() {
        Patient existingPatient = patientFormView.getPatient();
        boolean isUpdate = existingPatient != null && patientService.isExistingPatient(existingPatient.getCode());

        // Lấy dữ liệu từ Form
        String name = patientFormView.getNameField().getText().trim();
        String email = patientFormView.getEmailField().getText().trim();
        String phoneNumber = patientFormView.getPhoneNumberField().getText().trim();
        String address = patientFormView.getAddressField().getText().trim();
        String citizenId = patientFormView.getCitizenIdField().getText().trim();
        LocalDate dobDate = null;
        try {
            Date selected = patientFormView.getDobChooser().getDate();
            if (selected != null) dobDate = new java.sql.Date(selected.getTime()).toLocalDate();
        } catch (Exception ignored) {}

        // Kiểm tra hợp lệ
        StringBuilder errors = new StringBuilder();

        if (FormUtilities.isEmpty(name, email, phoneNumber, address, citizenId) || dobDate == null) {
            errors.append("- Please fill in all required fields and select a valid date of birth.\n");
        }

        // Validate định dạng
        if(!Validator.isValidName(name)) errors.append("- Invalid full name.\n");
        if (!Validator.isValidEmail(email)) errors.append("- Invalid email format.\n");
        if (!Validator.isValidPhone(phoneNumber)) errors.append("- Invalid phone number.\n");
        if (!Validator.isValidCitizenId(citizenId)) errors.append("- Invalid citizen ID.\n");
        if (dobDate != null && Validator.isValidDob(dobDate)) errors.append("- Date of birth cannot be in the future.\n");

        String currentCode = isUpdate ? existingPatient.getCode() : null;
        if (patientService.isEmailTaken(email, currentCode))
            errors.append("- Email is already registered.\n");
        if (patientService.isPhoneNumberTaken(phoneNumber, currentCode))
            errors.append("- Phone number is already registered.\n");
        if (patientService.isCitizenIdTaken(citizenId, currentCode))
            errors.append("- Citizen ID is already registered.\n");

        if (!errors.isEmpty()) {
            patientFormView.showWarning("Please fix the following errors:\n\n" + errors);
            return;
        }

        // Chuẩn bị dữ liệu người dùng trước khi lưu
        Patient patient = isUpdate ? existingPatient : new Patient();

        if (!isUpdate) {
            patient.setCode(patientService.generateNextPatientCode());
            patient.setProfileImage("/images/for_avatar/avt_default.png");
        }

        patient.setName(name);
        patient.setEmail(email);
        patient.setPhoneNumber(phoneNumber);
        patient.setAddress(address);
        patient.setCitizenId(citizenId);
        patient.setDateOfBirth(dobDate);

        // Lưu bệnh nhân
        patientService.saveOrUpdatePatient(patient);
        patientFormView.setSaved(true);
        patientFormView.dispose();

        if (!isUpdate) currentPage = 1;
        updateTable();

        patientSelectionView.showInfo("Patient " + (isUpdate ? "updated" : "created") + " successfully.");
    }
	
	private boolean isRowSelected(int rowIndex) {
		if (currentPagePatients == null || currentPagePatients.isEmpty()) {
			patientSelectionView.showWarning("No patients available.");
			return false;
		}
		if (rowIndex < 0 || rowIndex >= currentPagePatients.size()) {
			patientSelectionView.showWarning("Please select a valid patient.");
			return false;
		}
		return true;
	}
	
	private Patient getSelectedPatient(int rowIndex) {
		return currentPagePatients.get(rowIndex);
	}

    public String getSelectedPatientCode() {
        return selectedPatientCode;
    }

	// Gắn sự kiện phần phân trang
	public void initPagingActions() {
		patientSelectionView.getPrevPageButton().addActionListener(e -> previousPage());
		patientSelectionView.getNextPageButton().addActionListener(e -> nextPage());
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
