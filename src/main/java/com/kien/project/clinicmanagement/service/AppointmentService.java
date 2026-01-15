package com.kien.project.clinicmanagement.service;

import java.util.Date;
import java.util.List;

import com.kien.project.clinicmanagement.dao.AppointmentDAO;
import com.kien.project.clinicmanagement.dao.SystemLogDAO;
import com.kien.project.clinicmanagement.entity.Appointment;
import com.kien.project.clinicmanagement.utils.Session;

public class AppointmentService {
	private final AppointmentDAO appointmentDAO = new AppointmentDAO();
	private final SystemLogDAO logDAO = new SystemLogDAO();

	// Hàm đếm lịch hẹn
	public int countAppointments() {
		return appointmentDAO.countAppointments();
	}

    // Hàm lấy lịch hẹn theo offset và limit
	public List<Appointment> getAppointments(int offset, int limit) {
		return appointmentDAO.getAppointments(offset, limit);
	}

    // Hàm tìm kếm lịch hẹn và lấy kết quả theo offset và limit
	public List<Appointment> searchAppointments(String keyword, String field, int offset, int limit) {
		return appointmentDAO.searchAppointments(keyword, field, offset, limit);
	}

    // Hàm đếm kết quả
	public int countSearchAppointments(String keyword, String field) {
		return appointmentDAO.countSearchAppointments(keyword, field);
	}

	// Hàm dành cho Doctor và Receptionist
	public int countAppointmentsByUser(String userCode, String role) {
	    return appointmentDAO.countAppointmentsByUser(userCode, role);
	}

	public List<Appointment> getAppointmentsByUser(String userCode, String role, int offset, int limit) {
	    return appointmentDAO.getAppointmentsByUser(userCode, role, offset, limit);
	}

	public int countSearchAppointmentsByUser(String userCode, String role, String keyword, String field) {
	    return appointmentDAO.countSearchAppointmentsByUser(userCode, role, keyword, field);
	}

	public List<Appointment> searchAppointmentsByUser(String userCode, String role, String keyword, String field, int offset, int limit) {
	    return appointmentDAO.searchAppointmentsByUser(userCode, role, keyword, field, offset, limit);
	}

	public boolean cancelAppointment(Long id, String reason) {
		if (id == null)
			return false;
		if (Session.getCurrentUser() != null) {
			logDAO.logAction(Session.getCurrentUser().getCode(), "Cancel appointment: " + reason);
		}
		return appointmentDAO.updateStatusAndNote(id, "CANCELLED", reason);
	}

	public boolean updateAppointmentStatus(Long id, String newStatus) {
		// Ghi log nếu có user
		if (Session.getCurrentUser() != null) {
			logDAO.logAction(Session.getCurrentUser().getCode(), "Update appointment status to: " + newStatus);
		}

		return appointmentDAO.updateAppointmentStatus(id, newStatus);
	}

	public boolean deleteAppointment(Long id) {
		if (id == null)
			return false;
		if (Session.getCurrentUser() != null) {
			logDAO.logAction(Session.getCurrentUser().getCode(), "Delete appointment");
		}
		return appointmentDAO.deleteAppointment(id);
	}

	public boolean isExistingAppointment(Long id) {
		return id != null && appointmentDAO.isExistingAppointment(id);
	}

    public String saveOrUpdateAppointment(Appointment appointment) {
        boolean isUpdate = isExistingAppointment(appointment.getId());
        String userCode = Session.getCurrentUser().getCode();

        if (isUpdate) {
            logDAO.logAction(userCode, "Update appointment");
            appointmentDAO.updateAppointment(appointment);
        } else {
            // Gán người tạo & thời gian tạo
            if (Session.getCurrentUser() != null) {
                appointment.setCreatedBy(Session.getCurrentUser().getCode());
            } else {
                appointment.setCreatedBy("SYSTEM");
            }
            appointment.setCreatedAt(new Date());

            if (appointmentDAO.existsByPatientCode(appointment.getPatientCode())) {
               return "Patient already exists in the appointment list.";
            }

            // Ghi log
            if (Session.getCurrentUser() != null) {
                logDAO.logAction(Session.getCurrentUser().getCode(), "Add new appointment");
            }

            appointmentDAO.insertAppointment(appointment);
        }

        return null;
    }

	// ================== Hàm thống kê Appointment ====================
	/**
	 * Đếm số Appointment theo status
	 */
	public int countByStatus(String status) {
		List<Appointment> all = appointmentDAO.getAllAppointments();
		if (all == null)
			return 0;
		return (int) all.stream().filter(a -> a.getStatus() != null && a.getStatus().equalsIgnoreCase(status)).count();
	}
}
