package com.kien.project.clinicmanagement.controller;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import com.kien.project.clinicmanagement.entity.Appointment;
import com.kien.project.clinicmanagement.entity.ExamQueue;
import com.kien.project.clinicmanagement.entity.Patient;
import com.kien.project.clinicmanagement.entity.User;
import com.kien.project.clinicmanagement.service.*;
import com.kien.project.clinicmanagement.utils.Session;
import com.kien.project.clinicmanagement.view.appointment.AppointmentManagementView;
import com.kien.project.clinicmanagement.view.patient.PatientProfileView;
import com.kien.project.clinicmanagement.view.patient.PatientSelectionView;
import com.kien.project.clinicmanagement.view.user.DoctorSelectionView;

public class AppointmentController {

    private final AppointmentManagementView appointmentManagementView;
    private final AppointmentService appointmentService = new AppointmentService();
    private final PatientService patientService = new PatientService();
    private final UserService userService = new UserService();
    private final ExamQueueService examQueueService = new ExamQueueService();

    private List<Appointment> currentPageAppointments;
    private int totalAppointments;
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

    // Biến phục vụ chỉnh sửa trực tiếp
    private Appointment editingAppointment = null;

    // Constructor
    public AppointmentController(AppointmentManagementView view) {
        this.appointmentManagementView = view;

        User currentUser = Session.getCurrentUser();
        this.currentUserRole = currentUser.getRole();
        this.currentUserCode = currentUser.getCode();

        loadAllAppointments();
        initHeaderActions();
        initCRUDActions();
        initAppointmentFormActions();
        initPagingActions();
    }

    // Hàm lấy lịch hẹn
    public void loadAllAppointments() {
        resetState();
        totalAppointments = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalAppointments / rowsPerPage));
        currentPage = 1;
        updateTable();
    }

    private void resetState() {
        appointmentManagementView.getSearchField().setText("");
        isSearching = false;
        currentSearchKeyword = "";
        currentSearchField = "";
        totalSearchResults = 0;
        currentPage = 1;
        updateTable();
    }

    private void updateTable() {
        totalAppointments = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalAppointments / rowsPerPage));

        currentPage = Math.max(1, Math.min(currentPage, totalPages));
        int offset = (currentPage - 1) * rowsPerPage;

        List<Appointment> pageAppointments = fetchAppointments(offset, rowsPerPage);
        currentPageAppointments = (pageAppointments != null) ? pageAppointments : List.of();

        appointmentManagementView.renderAppointmentTable(currentPageAppointments, offset);
        appointmentManagementView.updatePageInfo(currentPage, totalPages);
    }

    private List<Appointment> fetchAppointments(int offset, int limit) {
        if (isSearching) {
            return isAdmin()
                    ? appointmentService.searchAppointments(currentSearchKeyword, currentSearchField, offset, limit)
                    : appointmentService.searchAppointmentsByUser(currentUserCode, currentUserRole, currentSearchKeyword, currentSearchField, offset, limit);
        }

        return isAdmin()
                ? appointmentService.getAppointments(offset, limit)
                : appointmentService.getAppointmentsByUser(currentUserCode, currentUserRole, offset, limit);
    }

    private int getTotalCount() {
        if (isSearching) return totalSearchResults;
        return isAdmin()
                ? appointmentService.countAppointments()
                : appointmentService.countAppointmentsByUser(currentUserCode, currentUserRole);
    }

    private boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(currentUserRole);
    }

    public void initHeaderActions() {
        appointmentManagementView.getSearchButton().addActionListener(e -> searchAppointments());
        appointmentManagementView.getRefreshButton().addActionListener(e -> resetState());
        appointmentManagementView.getSearchField().addActionListener(e -> appointmentManagementView.getSearchButton().doClick());
    }

    private void searchAppointments() {
        currentSearchKeyword = appointmentManagementView.getSearchField().getText().trim();
        currentSearchField = (String) appointmentManagementView.getSearchTypeCombo().getSelectedItem();

        if (currentSearchKeyword.isEmpty()) {
            loadAllAppointments();
            return;
        }

        isSearching = true;
        totalSearchResults = isAdmin()
                ? appointmentService.countSearchAppointments(currentSearchKeyword, currentSearchField)
                : appointmentService.countSearchAppointmentsByUser(currentUserCode, currentUserRole, currentSearchKeyword, currentSearchField);

        if (totalSearchResults <= 0) {
            handleNoResults("No appointments found!");
            return;
        }

        currentPage = 1;
        updateTable();
    }

    private void handleNoResults(String message) {
        appointmentManagementView.showInfo(message);
        renderEmptyTable();
    }

    private void renderEmptyTable() {
        appointmentManagementView.renderAppointmentTable(List.of(), 0);
        appointmentManagementView.updatePageInfo(1, 1);
    }

    public void initCRUDActions() {
        appointmentManagementView.getEditButton().addActionListener(e -> editSelectedAppointment(appointmentManagementView.getAppointmentTable().getSelectedRow()));
        appointmentManagementView.getDeleteButton().addActionListener(e -> deleteSelectedAppointment(appointmentManagementView.getAppointmentTable().getSelectedRow()));
        appointmentManagementView.getCancelAppointmentButton().addActionListener(e -> cancelAppointment(appointmentManagementView.getAppointmentTable().getSelectedRow()));
        appointmentManagementView.getCheckInButton().addActionListener(e -> checkIn(appointmentManagementView.getAppointmentTable().getSelectedRow()));
        appointmentManagementView.getViewPatientProfileButton().addActionListener(e -> viewPatientProfile(appointmentManagementView.getAppointmentTable().getSelectedRow()));
    }

    public void initAppointmentFormActions() {
        appointmentManagementView.getSelectPatientButton().addActionListener(e -> openSelectionPatient());
        appointmentManagementView.getSelectDoctorButton().addActionListener(e -> openSelectionDoctor());
        appointmentManagementView.getSaveInlineButton().addActionListener(e -> handleSaveInline());
        appointmentManagementView.getCancelEditButton().addActionListener(e -> clearInput());
    }

    private void openSelectionDoctor() {
        DoctorSelectionView view = new DoctorSelectionView(null);
        DoctorSelectionController controller = new DoctorSelectionController(view);
        view.setVisible(true);

        String code = controller.getSelectedDoctorCode();
        if (code == null || code.isBlank()) return;

        User doctor = userService.getByUserCode(code);
        if (doctor == null || doctor.getName() == null || doctor.getName().isBlank()) return;

        appointmentManagementView.getDoctorCodeField().setText(code);
        appointmentManagementView.getDoctorNameField().setText(doctor.getName());
    }

    private void openSelectionPatient() {
        PatientSelectionView view = new PatientSelectionView(null, true);
        PatientSelectionController controller = new PatientSelectionController(view);
        view.setVisible(true);

        String code = controller.getSelectedPatientCode();
        if (code == null || code.isBlank()) return;

        Patient patient = patientService.getByPatientCode(code);
        if (patient == null || patient.getName() == null || patient.getName().isBlank()) return;

        appointmentManagementView.getPatientCodeField().setText(code);
        appointmentManagementView.getPatientNameField().setText(patient.getName());
    }

    private void clearInput() {
        editingAppointment = null;
        appointmentManagementView.getPatientCodeField().setText("");
        appointmentManagementView.getPatientNameField().setText("");
        appointmentManagementView.getDoctorCodeField().setText("");
        appointmentManagementView.getDoctorNameField().setText("");
        appointmentManagementView.getNoteTextArea().setText("");
        appointmentManagementView.getScheduledDateChooser().setDate(null);
        appointmentManagementView.getSaveInlineButton().setText("Save");
    }

    private void handleSaveInline() {
        Appointment appointment = prepareAppointmentFromForm();
        boolean isUpdate = (editingAppointment != null);

        String validationErrors = validateAppointmentInput(appointment);
        if (!validationErrors.isEmpty()) {
            appointmentManagementView.showWarning("Please fix the following errors:\n\n" + validationErrors);
            return;
        }

        String error = appointmentService.saveOrUpdateAppointment(appointment);
        if (error == null) {
            loadAllAppointments();
            clearInput();
            appointmentManagementView.showInfo(isUpdate ? "Appointment updated successfully." : "Appointment saved successfully.");
        } else {
            appointmentManagementView.showWarning(error);
        }
    }

    private Appointment prepareAppointmentFromForm() {
        String patientCode = appointmentManagementView.getPatientCodeField().getText().trim();
        User currentUser = Session.getCurrentUser();
        String doctorCode = "Doctor".equalsIgnoreCase(currentUser.getRole())
                ? currentUser.getCode()
                : appointmentManagementView.getDoctorCodeField().getText().trim();
        Date date = appointmentManagementView.getScheduledDateChooser().getDate();
        String note = appointmentManagementView.getNoteTextArea().getText().trim();

        Appointment appt = (editingAppointment != null) ? editingAppointment : new Appointment();
        appt.setPatientCode(patientCode);
        appt.setDoctorCode(doctorCode);
        appt.setScheduledDate(date);
        appt.setNote(note.isEmpty() ? null : note);
        if (editingAppointment == null) appt.setStatus("SCHEDULED");
        return appt;
    }

    private String validateAppointmentInput(Appointment appt) {
        StringBuilder errors = new StringBuilder();

        if (appt.getPatientCode() == null || appt.getPatientCode().isBlank())
            errors.append("- Patient code is required.\n");
        if (appt.getDoctorCode() == null || appt.getDoctorCode().isBlank())
            errors.append("- Doctor code is required.\n");

        Date scheduledDate = appt.getScheduledDate();
        if (scheduledDate == null)
            errors.append("- Scheduled date is required.\n");
        else {
            LocalDate today = LocalDate.now();
            LocalDate apptDate = scheduledDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            if (apptDate.isBefore(today)) errors.append("- Scheduled date cannot be in the past.\n");
        }

        return errors.toString();
    }

    private boolean isRowSelected(int rowIndex) {
        if (currentPageAppointments == null || currentPageAppointments.isEmpty()) {
            appointmentManagementView.showWarning("No appointments available.");
            return false;
        }
        if (rowIndex < 0 || rowIndex >= currentPageAppointments.size()) {
            appointmentManagementView.showWarning("Please select a valid appointment.");
            return false;
        }
        return true;
    }

    private Appointment getSelectedAppointment(int rowIndex) {
        return currentPageAppointments.get(rowIndex);
    }

    private void editSelectedAppointment(int rowIndex) {
        if (!isRowSelected(rowIndex)) return;
        Appointment selected = getSelectedAppointment(rowIndex);

        appointmentManagementView.getPatientCodeField().setText(selected.getPatientCode());
        appointmentManagementView.getPatientNameField().setText(selected.getPatientName());
        appointmentManagementView.getDoctorCodeField().setText(selected.getDoctorCode());
        appointmentManagementView.getDoctorNameField().setText(selected.getDoctorName());
        appointmentManagementView.getNoteTextArea().setText(selected.getNote());
        appointmentManagementView.getScheduledDateChooser().setDate(selected.getScheduledDate());
        appointmentManagementView.getSaveInlineButton().setText("Update");

        editingAppointment = selected;
    }

    private void deleteSelectedAppointment(int rowIndex) {
        if (!isRowSelected(rowIndex)) return;
        Appointment selected = getSelectedAppointment(rowIndex);

        if (!appointmentManagementView.confirmDeletion(selected)) return;

        boolean success = appointmentService.deleteAppointment(selected.getId());
        if (success) {
            loadAllAppointments();
            appointmentManagementView.showInfo("Appointment deleted successfully.");
        } else {
            appointmentManagementView.showError("Failed to delete appointment.");
        }
    }

    private void checkIn(int rowIndex) {
        if (!isRowSelected(rowIndex)) return;
        Appointment selected = getSelectedAppointment(rowIndex);

        if ("CANCELLED".equalsIgnoreCase(selected.getStatus())) {
            appointmentManagementView.showWarning("Cannot check-in a cancelled appointment.");
            return;
        }
        if ("CHECKED-IN".equalsIgnoreCase(selected.getStatus())) {
            appointmentManagementView.showWarning("This appointment has already been checked in.");
            return;
        }

        boolean updated = appointmentService.updateAppointmentStatus(selected.getId(), "CHECKED-IN");

        ExamQueue queue = new ExamQueue();
        queue.setPatientCode(selected.getPatientCode());
        queue.setDoctorCode(selected.getDoctorCode());
        queue.setQueueNumber(examQueueService.getNextQueueNumberForDoctor(selected.getDoctorCode()));
        queue.setStatus("WAITING");

        String error = examQueueService.saveOrUpdateExamQueue(queue);
        if (error == null && updated) {
            loadAllAppointments();
            appointmentManagementView.showInfo("Appointment checked in successfully and added to queue.");
        } else {
            appointmentManagementView.showWarning("Failed to check-in appointment: " + error);
        }
    }

    private void cancelAppointment(int rowIndex) {
        if (!isRowSelected(rowIndex)) return;
        Appointment appt = getSelectedAppointment(rowIndex);

        if ("CANCELLED".equalsIgnoreCase(appt.getStatus())) {
            appointmentManagementView.showWarning("This appointment is already cancelled.");
            return;
        }
        if ("CHECKED-IN".equalsIgnoreCase(appt.getStatus())) {
            appointmentManagementView.showWarning("Cannot cancel an appointment that has been checked in.");
            return;
        }

        String reason = javax.swing.JOptionPane.showInputDialog(appointmentManagementView,
                "Please enter the reason for cancellation:", "Cancel Appointment",
                javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (reason == null || reason.trim().isEmpty()) {
            appointmentManagementView.showWarning("Cancellation reason cannot be empty.");
            return;
        }

        boolean success = appointmentService.cancelAppointment(appt.getId(), reason.trim());
        if (success) {
            loadAllAppointments();
            appointmentManagementView.showInfo("Appointment cancelled successfully.");
        } else {
            appointmentManagementView.showWarning("Failed to cancel appointment.");
        }
    }

    private void viewPatientProfile(int rowIndex) {
        if (!isRowSelected(rowIndex)) return;

        Appointment selected = getSelectedAppointment(rowIndex);

        String patientCode = selected.getPatientCode();
        Patient patient = patientService.getByPatientCode(patientCode);

        if (patient == null) {
            appointmentManagementView.showError("Patient not found!");
            return;
        }

        JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(appointmentManagementView);
        PatientProfileView profileView = new PatientProfileView(frame, patient);
        profileView.setVisible(true);
    }

    private void initPagingActions() {
        appointmentManagementView.getPrevPageButton().addActionListener(e -> previousPage());
        appointmentManagementView.getNextPageButton().addActionListener(e -> nextPage());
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