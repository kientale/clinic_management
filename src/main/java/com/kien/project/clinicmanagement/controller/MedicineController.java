package com.kien.project.clinicmanagement.controller;

import java.math.BigDecimal;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

import com.kien.project.clinicmanagement.entity.Medicine;
import com.kien.project.clinicmanagement.service.MedicineService;
import com.kien.project.clinicmanagement.utils.FormUtilities;
import com.kien.project.clinicmanagement.utils.Validator;
import com.kien.project.clinicmanagement.view.medicine.MedicineFormView;
import com.kien.project.clinicmanagement.view.medicine.MedicineManagementView;

public class MedicineController {
	private final MedicineManagementView medicineManagementView;
	private MedicineFormView medicineFormView;
	private final MedicineService medicineService = new MedicineService();

	private List<Medicine> currentPageMedicines;
	private int totalMedicines;
	private int totalPages;
	private int currentPage = 1;
	private final int rowsPerPage = 10;
	// Tìm kiếm
	private boolean isSearching = false;
	private String currentSearchKeyword = "";
	private String currentSearchField = "";
	private int totalSearchResults = 0;

    // Constructor
	public MedicineController(MedicineManagementView medicineManagementView, DefaultTableModel tableModel) {
		this.medicineManagementView = medicineManagementView;
		loadAllMedicines();
		initHeaderActions();
		initCRUDActions();
		initPagingActions();
	}

    // Hàm reset lại trạng thái
    private void resetState() {
        medicineManagementView.getSearchField().setText("");
        isSearching = false;
        currentSearchKeyword = "";
        currentSearchField = "";
        totalSearchResults = 0;
        currentPage = 1;
        updateTable();
    }

    public void loadAllMedicines() {
        resetState();
        totalMedicines = medicineService.countMedicines();
        totalPages = Math.max(1, (int) Math.ceil((double) totalMedicines / rowsPerPage));
        currentPage = 1;
        updateTable();
    }

    // Hàm cập nhật bảng người dùng và phân trang
    private void updateTable() {
        // Đảm bảo totalPages luôn đúng
        totalMedicines = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalMedicines / rowsPerPage));

        currentPage = Math.max(1, Math.min(currentPage, totalPages));
        int offset = (currentPage - 1) * rowsPerPage;

        // Tạo danh sách chứa thuốc trong 1 trang
        List<Medicine> pageMedicines = fetchMedicines(offset, rowsPerPage);
        currentPageMedicines = (pageMedicines != null) ? pageMedicines : List.of();

        medicineManagementView.renderMedicineTable(currentPageMedicines, offset);
        medicineManagementView.updatePageInfo(currentPage, totalPages);
    }

    // Hàm trả về danh sách thuốc theo các trường hợp
    private List<Medicine> fetchMedicines(int offset, int limit) {
        if (isSearching)
            return medicineService.searchMedicines(currentSearchKeyword, currentSearchField, offset, limit);
        return medicineService.getMedicines(offset, limit);
    }

    // Hàm lấy số lượng thuốc
    private int getTotalCount() {
        if (isSearching)
            return totalSearchResults;
        return medicineService.countMedicines();
    }

    // Gắn sự kiện cho header
	public void initHeaderActions() {
		medicineManagementView.getSearchButton().addActionListener(e -> searchMedicines());
		medicineManagementView.getRefreshButton().addActionListener(e -> resetState());
		medicineManagementView.getSearchField()
				.addActionListener(e -> medicineManagementView.getSearchButton().doClick());
	}

	// Tìm kiếm thuốc
	private void searchMedicines() {
		currentSearchKeyword = medicineManagementView.getSearchField().getText().trim();
		currentSearchField = (String) medicineManagementView.getSearchTypeCombo().getSelectedItem();

        // Nếu keyword trống -> trả về danh sách gốc
		if (currentSearchKeyword.isEmpty()) {
			resetState();
			loadAllMedicines();
			return;
		}

		isSearching = true;
		totalSearchResults = medicineService.countSearchMedicines(currentSearchKeyword, currentSearchField);

		if (totalSearchResults <= 0) {
			medicineManagementView.showInfo("No medicines found!");
			renderEmptyTable();
			return;
		}

		currentPage = 1;
		updateTable();
	}

    // Tạo bảng trống khi không có kết quả
	private void renderEmptyTable() {
		medicineManagementView.renderMedicineTable(List.of(), 0);
		medicineManagementView.updatePageInfo(1, 1);
	}

	public void initCRUDActions() {
		medicineManagementView.getAddButton().addActionListener(e -> showMedicineForm(null));
		medicineManagementView.getEditButton().addActionListener(
				e -> editSelectedMedicine(medicineManagementView.getMedicineTable().getSelectedRow()));
		medicineManagementView.getDeleteButton().addActionListener(
				e -> deleteSelectedMedicine(medicineManagementView.getMedicineTable().getSelectedRow()));
		medicineManagementView.getAddStockButton().addActionListener(
				e -> addStockToSelectedMedicine(medicineManagementView.getMedicineTable().getSelectedRow()));
	}

    // Mở Form để thêm hoặc sửa bệnh nhân
	public void showMedicineForm(Medicine medicine) {
		JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(medicineManagementView);
		medicineFormView = new MedicineFormView(owner, medicine);

		initMedicineFormActions();
		applyRealtimeValidation();

		medicineFormView.showFormView();
	}

	public void initMedicineFormActions() {
		medicineFormView.getSaveButton().addActionListener(e -> handleSaveMedicine());
		medicineFormView.getCancelButton().addActionListener(e -> medicineFormView.dispose());
	}

	private void applyRealtimeValidation() {
		FormUtilities.validateOnFocusLost(
                medicineFormView.getNameField(),
                text -> !text.trim().isEmpty(),
				"Medicine name must not be empty.");

		FormUtilities.validateOnFocusLost(
                medicineFormView.getUnitField(),
                text -> !text.trim().isEmpty(),
				"Unit must not be empty.");

        FormUtilities.validateOnFocusLost(
                medicineFormView.getPriceField(),
                Validator::isValidPrice,
                "Price must be a positive number."
        );

        FormUtilities.validateOnFocusLost(
                medicineFormView.getMinAgeField(),
                Validator::isValidMinAge,
                "Min age must be a non-negative integer."
        );

        FormUtilities.validateOnFocusLost(
                medicineFormView.getMaxAgeField(),
                text -> Validator.isValidMaxAge(text, medicineFormView.getMinAgeField().getText()),
                "Max age must be ≥ Min age and ≤ 150."
        );

        FormUtilities.validateOnFocusLost(
                medicineFormView.getQuantityField(),
                Validator::isValidQuantity,
                "Quantity must be a non-negative integer."
        );
    }

    // Hàm lưu
    private void handleSaveMedicine() {
        Medicine existingMedicine = medicineFormView.getMedicine();
        boolean isUpdate = existingMedicine != null && medicineService.isExistingMedicine(existingMedicine.getCode());

        // --- Lấy dữ liệu từ form ---
        String name = medicineFormView.getNameField().getText().trim();
        String description = medicineFormView.getDescriptionField().getText().trim();
        String unit = medicineFormView.getUnitField().getText().trim();
        String priceStr = medicineFormView.getPriceField().getText().trim();
        String minAgeStr = medicineFormView.getMinAgeField().getText().trim();
        String maxAgeStr = medicineFormView.getMaxAgeField().getText().trim();
        String quantityStr = medicineFormView.getQuantityField().getText().trim();

        // --- Kiểm tra hợp lệ ---
        StringBuilder errors = new StringBuilder();

        if (FormUtilities.isEmpty(name, description, unit, priceStr, minAgeStr, maxAgeStr, quantityStr))
            errors.append("- Please fill in all required fields.\n");

        if (!Validator.isValidMedicineName(name))
            errors.append("- Medicine name must be 2–100 characters and cannot contain invalid characters.\n");

        if (!Validator.isValidMedicineUnit(unit))
            errors.append("- Unit must be 1–20 characters.\n");

        if (!Validator.isValidPrice(priceStr))
            errors.append("- Price must be a positive number.\n");

        if (!Validator.isValidMinAge(minAgeStr))
            errors.append("- Min age must be a non-negative number.\n");

        if (!Validator.isValidMaxAge(maxAgeStr, minAgeStr))
            errors.append("- Max age must be ≥ Min age and ≤ 150.\n");

        if (!Validator.isValidQuantity(quantityStr))
            errors.append("- Quantity must be a non-negative integer.\n");

        // --- Kiểm tra trùng lặp tên thuốc ---
        String currentCode = isUpdate ? existingMedicine.getCode() : null;
        if (medicineService.isExistingName(name, currentCode))
            errors.append("- Medicine name already exists.\n");

        if (!errors.isEmpty()) {
            medicineFormView.showWarning("Please fix the following errors:\n\n" + errors);
            return;
        }

        // --- Chuẩn bị đối tượng Medicine ---
        Medicine medicine = isUpdate ? existingMedicine : new Medicine();
        if (!isUpdate) {
            medicine.setCode(medicineService.generateNextMedicineCode());
        }

        medicine.setName(name);
        medicine.setDescription(description);
        medicine.setUnit(unit);
        medicine.setPrice(BigDecimal.valueOf(Double.valueOf(priceStr)));
        medicine.setMinAge(Integer.parseInt(minAgeStr));
        medicine.setMaxAge(Integer.parseInt(maxAgeStr));
        medicine.setQuantity(Integer.parseInt(quantityStr));

        // --- Lưu hoặc cập nhật ---
        medicineService.saveOrUpdateMedicine(medicine);
        medicineFormView.setSaved(true);
        medicineFormView.dispose();

        if (!isUpdate) currentPage = 1;
        updateTable();

        medicineManagementView.showInfo("Medicine " + (isUpdate ? "updated" : "created") + " successfully.");
    }


    private boolean isRowSelected(int rowIndex) {
		if (currentPageMedicines == null || currentPageMedicines.isEmpty()) {
			medicineManagementView.showWarning("No medicines avaiable.");
			return false;
		}
		if (rowIndex < 0 || rowIndex >= currentPageMedicines.size()) {
			medicineManagementView.showWarning("Please select a valid medicine.");
			return false;
		}
		return true;
	}
	
	private Medicine getSelectedMedicine(int rowIndex) {
		return currentPageMedicines.get(rowIndex);
	}
	
	// Hàm chỉnh sửa thuốc
	public void editSelectedMedicine(int rowIndex) {
		if (!isRowSelected(rowIndex))
			return;

		Medicine selectedMedicine = getSelectedMedicine(rowIndex);
		Medicine fullMedicine = medicineService.getByMedicineCode(selectedMedicine.getCode());
		
		if (fullMedicine == null) {
			medicineManagementView.showError("Medicine not found.");
			return;
		}
		
		showMedicineForm(fullMedicine);
	}

	// Hàm xóa thuốc
	public void deleteSelectedMedicine(int rowIndex) {
		if (!isRowSelected(rowIndex))
			return;

		Medicine medicine = getSelectedMedicine(rowIndex);

		if (!medicineManagementView.confirmDeletion(medicine))
			return;

		if (medicineService.deleteMedicine(medicine.getCode())) {
			adjustPaginationAfterDelete();
			updateTable();
			medicineManagementView.showInfo("Medicine deleted successfully.");
		} else {
			medicineManagementView.showError("Failed to delete medicine.");
		}
	}
	
	private void adjustPaginationAfterDelete() {
		int totalMedicines = medicineService.countMedicines();
		int totalPages = Math.max(1, (int) Math.ceil((double) totalMedicines / rowsPerPage));
		if (currentPage > totalPages)
			currentPage = totalPages;
	}

	public void addStockToSelectedMedicine(int rowIndex) {
	    if (!isRowSelected(rowIndex))
	        return;

	    Medicine medicine = getSelectedMedicine(rowIndex);

	    String input = JOptionPane.showInputDialog(
	            medicineManagementView,
	            "Enter quantity to add for \"" + medicine.getName() + "\":",
	            "Add Stock",
	            JOptionPane.PLAIN_MESSAGE
	    );

	    if (input == null || input.trim().isEmpty())
	        return;

	    try {
	        int addedQty = Integer.parseInt(input.trim());

	        if (addedQty <= 0) {
	            medicineManagementView.showWarning("Quantity must be a positive integer.");
	            return;
	        }

	        boolean success = medicineService.addStock(medicine.getCode(), addedQty, medicineManagementView);

	        if (success) {
	            medicineManagementView.showInfo("Stock added successfully.");
	            updateTable();
	        } else {
	            medicineManagementView.showError("Failed to update stock.");
	        }

	    } catch (NumberFormatException e) {
	        medicineManagementView.showError("Quantity must be a valid integer.");
	    }
	}

	public String generateNextMedicineCode() {
		return medicineService.generateNextMedicineCode();
	}

	public void initPagingActions() {
		medicineManagementView.getPrevPageButton().addActionListener(e -> previousPage());
		medicineManagementView.getNextPageButton().addActionListener(e -> nextPage());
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
