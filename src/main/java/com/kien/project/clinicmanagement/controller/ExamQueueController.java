package com.kien.project.clinicmanagement.controller;

import java.util.List;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import com.kien.project.clinicmanagement.entity.ExamQueue;
import com.kien.project.clinicmanagement.entity.Patient;
import com.kien.project.clinicmanagement.entity.User;
import com.kien.project.clinicmanagement.service.ExamQueueService;
import com.kien.project.clinicmanagement.service.PatientService;
import com.kien.project.clinicmanagement.service.UserService;
import com.kien.project.clinicmanagement.utils.Session;
import com.kien.project.clinicmanagement.view.examqueue.ExamQueueManagementView;
import com.kien.project.clinicmanagement.view.patient.PatientProfileView;
import com.kien.project.clinicmanagement.view.patient.PatientSelectionView;
import com.kien.project.clinicmanagement.view.user.DoctorSelectionView;

public class ExamQueueController {

    private final ExamQueueManagementView view;
    private final ExamQueueService examQueueService = new ExamQueueService();
    private final UserService userService = new UserService();
    private final PatientService patientService = new PatientService();

    private List<ExamQueue> currentPageExamQueues;
    private int totalExamQueues;
    private int totalPages;
    private int currentPage = 1;
    private final int rowsPerPage = 5;

    // Tìm kiếm
    private boolean isSearching = false;
    private String currentSearchKeyword = "";
    private String currentSearchField = "";
    private int totalSearchResults = 0;

    // Phân quyền
    private final String currentUserRole;
    private final String currentUserCode;

    // Biến phục vụ chỉnh sửa
    private ExamQueue editingExamQueue = null;

    public ExamQueueController(ExamQueueManagementView view) {
        this.view = view;
        User currentUser = Session.getCurrentUser();
        this.currentUserCode = currentUser.getCode();
        this.currentUserRole = currentUser.getRole();

        loadAllExamQueues();
        initHeaderActions();
        initCRUDActions();
        initExamQueueFormActions();
        initPagingActions();
    }

    // ------------------ LOAD & TABLE ------------------
    public void loadAllExamQueues() {
        resetState();
        totalExamQueues = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalExamQueues / rowsPerPage));
        currentPage = 1;
        updateTable();
    }

    private void resetState() {
        view.getSearchField().setText("");
        isSearching = false;
        currentSearchKeyword = "";
        currentSearchField = "";
        totalSearchResults = 0;
        currentPage = 1;
        updateTable();
    }

    private void updateTable() {
        totalExamQueues = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalExamQueues / rowsPerPage));
        currentPage = Math.max(1, Math.min(currentPage, totalPages));

        int offset = (currentPage - 1) * rowsPerPage;
        List<ExamQueue> pageExamQueues = fetchExamQueues(offset, rowsPerPage);
        currentPageExamQueues = (pageExamQueues != null) ? pageExamQueues : List.of();

        view.renderExamQueueTable(currentPageExamQueues, offset);
        view.updatePageInfo(currentPage, totalPages);
    }

    private List<ExamQueue> fetchExamQueues(int offset, int limit) {
        if (isSearching) {
            return isAdmin()
                    ? examQueueService.searchExamQueues(currentSearchKeyword, currentSearchField, offset, limit)
                    : examQueueService.searchExamQueuesByUser(currentUserCode, currentUserRole, currentSearchKeyword, currentSearchField, offset, limit);
        }
        return isAdmin()
                ? examQueueService.getExamQueues(offset, limit)
                : examQueueService.getExamQueuesByUser(currentUserCode, currentUserRole, offset, limit);
    }

    private int getTotalCount() {
        if (isSearching) return totalSearchResults;
        return isAdmin()
                ? examQueueService.countExamQueues()
                : examQueueService.countExamQueuesByUser(currentUserCode, currentUserRole);
    }

    private boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(currentUserRole);
    }

    // ------------------ HEADER ACTIONS ------------------
    private void initHeaderActions() {
        view.getSearchButton().addActionListener(e -> searchExamQueues());
        view.getRefreshButton().addActionListener(e -> resetState());
        view.getSearchField().addActionListener(e -> view.getSearchButton().doClick());
    }

    private void searchExamQueues() {
        currentSearchKeyword = view.getSearchField().getText().trim();
        currentSearchField = (String) view.getSearchTypeCombo().getSelectedItem();

        if (currentSearchKeyword.isEmpty()) {
            loadAllExamQueues();
            return;
        }

        isSearching = true;
        totalSearchResults = isAdmin()
                ? examQueueService.countSearchExamQueues(currentSearchKeyword, currentSearchField)
                : examQueueService.countSearchExamQueuesByUser(currentUserCode, currentUserRole, currentSearchKeyword, currentSearchField);

        if (totalSearchResults <= 0) {
            handleNoResults("No exam queues found!");
            return;
        }

        currentPage = 1;
        updateTable();
    }

    private void handleNoResults(String message) {
        view.showInfo(message);
        renderEmptyTable();
    }

    private void renderEmptyTable() {
        view.renderExamQueueTable(List.of(), 0);
        view.updatePageInfo(1, 1);
    }

    // ------------------ CRUD ------------------
    private void initCRUDActions() {
        view.getEditButton().addActionListener(e -> editSelectedQueue(view.getExamQueueTable().getSelectedRow()));
        view.getDeleteButton().addActionListener(e -> deleteSelectedQueue(view.getExamQueueTable().getSelectedRow()));
        view.getViewPatientProfileButton().addActionListener(e -> viewPatientProfile(view.getExamQueueTable().getSelectedRow()));
    }

    private boolean isRowSelected(int rowIndex) {
        if (currentPageExamQueues == null || currentPageExamQueues.isEmpty()) {
            view.showWarning("No queues available.");
            return false;
        }
        if (rowIndex < 0 || rowIndex >= currentPageExamQueues.size()) {
            view.showWarning("Please select a valid queue.");
            return false;
        }
        return true;
    }

    private ExamQueue getSelectedExamQueue(int rowIndex) {
        return currentPageExamQueues.get(rowIndex);
    }

    private void editSelectedQueue(int rowIndex) {
        if (!isRowSelected(rowIndex)) return;
        ExamQueue selected = getSelectedExamQueue(rowIndex);

        view.getPatientCodeField().setText(selected.getPatientCode());
        view.getPatientNameField().setText(selected.getPatientName());
        view.getDoctorCodeField().setText(selected.getDoctorCode());
        view.getDoctorNameField().setText(selected.getDoctorName());
        view.getSaveInlineButton().setText("Update");

        editingExamQueue = selected;
    }

    private void deleteSelectedQueue(int rowIndex) {
        if (!isRowSelected(rowIndex)) return;
        ExamQueue selected = getSelectedExamQueue(rowIndex);

        if (!view.confirmDeletion(selected)) return;

        boolean success = examQueueService.deleteExamQueue(selected.getId());
        if (success) {
            loadAllExamQueues();
            view.showInfo("Queue deleted successfully.");
        } else {
            view.showError("Failed to delete queue.");
        }
    }

    // ------------------ FORM ACTIONS ------------------
    private void initExamQueueFormActions() {
        view.getSelectPatientButton().addActionListener(e -> openSelectionPatient());
        view.getSelectDoctorButton().addActionListener(e -> openSelectionDoctor());
        view.getSaveInlineButton().addActionListener(e -> handleSaveInline());
        view.getCancelEditButton().addActionListener(e -> clearInput());
    }

    private void openSelectionDoctor() {
        DoctorSelectionView doctorView = new DoctorSelectionView(null);
        DoctorSelectionController doctorController = new DoctorSelectionController(doctorView);
        doctorView.setVisible(true);

        String code = doctorController.getSelectedDoctorCode();
        if (code == null || code.isBlank()) return;

        User doctor = userService.getByUserCode(code);
        if (doctor == null || doctor.getName() == null || doctor.getName().isBlank()) return;

        view.getDoctorCodeField().setText(code);
        view.getDoctorNameField().setText(doctor.getName());
    }

    private void openSelectionPatient() {
        PatientSelectionView patientView = new PatientSelectionView(null, true);
        PatientSelectionController patientController = new PatientSelectionController(patientView);
        patientView.setVisible(true);

        String code = patientController.getSelectedPatientCode();
        if (code == null || code.isBlank()) return;

        Patient patient = patientService.getByPatientCode(code);
        if (patient == null || patient.getName() == null || patient.getName().isBlank()) return;

        view.getPatientCodeField().setText(code);
        view.getPatientNameField().setText(patient.getName());
    }

    private void clearInput() {
        editingExamQueue = null;
        view.getPatientCodeField().setText("");
        view.getPatientNameField().setText("");
        view.getDoctorCodeField().setText("");
        view.getDoctorNameField().setText("");
        view.getSaveInlineButton().setText("Save");
    }

    private void handleSaveInline() {
        ExamQueue queue = prepareExamQueueFromForm();
        boolean isUpdate = (editingExamQueue != null);

        String validationErrors = validateExamQueueInput(queue);
        if (!validationErrors.isEmpty()) {
            view.showWarning("Please fix the following errors:\n\n" + validationErrors);
            return;
        }

        String error = examQueueService.saveOrUpdateExamQueue(queue);
        if (error == null) {
            loadAllExamQueues();
            clearInput();
            view.showInfo(isUpdate ? "Queue updated successfully." : "Queue saved successfully.");
        } else {
            view.showWarning(error);
        }
    }

    private ExamQueue prepareExamQueueFromForm() {
        String patientCode = view.getPatientCodeField().getText().trim();
        String doctorCode = view.getDoctorCodeField().getText().trim();

        ExamQueue queue = (editingExamQueue != null) ? editingExamQueue : new ExamQueue();
        queue.setPatientCode(patientCode);
        queue.setDoctorCode(doctorCode);

        if (editingExamQueue == null) {
            queue.setQueueNumber(examQueueService.getNextQueueNumberForDoctor(doctorCode));
            queue.setStatus("WAITING");
        } else {
            boolean doctorChanged = !doctorCode.equals(editingExamQueue.getDoctorCode());
            if (doctorChanged) {
                queue.setQueueNumber(examQueueService.getNextQueueNumberForDoctor(doctorCode));
            }
        }
        return queue;
    }

    private String validateExamQueueInput(ExamQueue queue) {
        StringBuilder errors = new StringBuilder();
        if (queue.getPatientCode() == null || queue.getPatientCode().isBlank())
            errors.append("- Patient code is required.\n");
        if (queue.getDoctorCode() == null || queue.getDoctorCode().isBlank())
            errors.append("- Doctor code is required.\n");
        return errors.toString();
    }

    // ------------------ VIEW PATIENT PROFILE ------------------
    private void viewPatientProfile(int rowIndex) {
        if (!isRowSelected(rowIndex)) return;

        ExamQueue selected = getSelectedExamQueue(rowIndex);
        Patient patient = patientService.getByPatientCode(selected.getPatientCode());
        if (patient == null) {
            view.showError("Patient not found!");
            return;
        }

        JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(view);
        PatientProfileView profileView = new PatientProfileView(frame, patient);
        profileView.setVisible(true);
    }

    // ------------------ PAGING ------------------
    private void initPagingActions() {
        view.getPrevPageButton().addActionListener(e -> previousPage());
        view.getNextPageButton().addActionListener(e -> nextPage());
    }

    private void nextPage() {
        if (currentPage < totalPages) {
            currentPage++;
            updateTable();
        }
    }

    private void previousPage() {
        if (currentPage > 1) {
            currentPage--;
            updateTable();
        }
    }
}
