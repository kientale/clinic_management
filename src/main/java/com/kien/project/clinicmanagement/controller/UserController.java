package com.kien.project.clinicmanagement.controller;

import java.time.LocalDate;
import java.util.Date;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import com.kien.project.clinicmanagement.entity.User;
import com.kien.project.clinicmanagement.service.UserService;
import com.kien.project.clinicmanagement.utils.FormUtilities;
import com.kien.project.clinicmanagement.utils.Validator;
import com.kien.project.clinicmanagement.view.user.UserFormView;
import com.kien.project.clinicmanagement.view.user.UserManagementView;
import com.kien.project.clinicmanagement.view.user.UserProfileView;

public class UserController {

    private final UserManagementView userManagementView;
    private UserFormView userFormView;
    private final UserService userService = new UserService();

    private List<User> currentPageUsers;
    private int totalUsers;
    private int totalPages;
    private int currentPage = 1;
    private final int rowsPerPage = 10;
    private int currentOffset;

    private enum UserViewMode {ALL, SEARCH, FILTER};
    private UserViewMode currentMode = UserViewMode.ALL;
    // Tìm kiếm
    private String currentSearchKeyword = "";
    private String currentSearchField = "";
    private int totalSearchResults = 0;
    // Lọc
    private String currentRoleFilter = "All";
    private int totalRoleUsers = 0;

    // Constructor
    public UserController(UserManagementView userManagementView) {
        this.userManagementView = userManagementView;
        loadAllUsers();
        initHeaderActions();
        initCRUDActions();
        initPagingActions();
    }

    // Hàm lấy tất cả người dùng
    public void loadAllUsers() {
        resetState();
        totalUsers = userService.countUsersByRole("ALL");// Lấy toàn bộ người dùng
        totalPages = Math.max(1, (int) Math.ceil((double) totalUsers / rowsPerPage));
        currentPage = 1;
        updateTable();
    }

    // Chỉ reset biến trạng thái, không đụng UI
    private void resetState() {
        userManagementView.getSearchField().setText("");
        currentMode = UserViewMode.ALL;
        currentSearchKeyword = "";
        currentSearchField = "";
        currentRoleFilter = "";
        totalSearchResults = 0;
        totalRoleUsers = 0;
        currentPage = 1;
        updateTable();
    }

    // Cập nhật bảng người dùng với phân trang
    private void updateTable() {
        recalculatePagination();
        currentPageUsers = loadPageUsers();
        renderUserTable(currentPageUsers, currentOffset, currentPage, totalPages);
    }

    // Tính toán lại số trang
    private void recalculatePagination() {
        totalUsers = getTotalCount();
        totalPages = Math.max(1, (int) Math.ceil((double) totalUsers / rowsPerPage));
        currentPage = Math.min(Math.max(currentPage, 1), totalPages);
        currentOffset = calculateOffset();
    }

    // Tính offset (tách riêng để tái sử dụng)
    private int calculateOffset() {
        return (currentPage - 1) * rowsPerPage;
    }

    // Lấy danh sách User 1 trang
    private List<User> loadPageUsers() {
        List<User> users = fetchUsers(currentOffset);
        return (users != null && !users.isEmpty()) ? users : List.of();
    }

    // Render user vào bảng
    private void renderUserTable(List<User> users, int offset, int page, int totalPages) {
        userManagementView.renderUserTable(users, offset);
        userManagementView.updatePageInfo(page, totalPages);
    }

    // Trả về danh sách User theo chế độ
    private List<User> fetchUsers(int offset) {
        int limit = rowsPerPage;
        return switch (currentMode) {
            case SEARCH -> userService.searchUsers(currentSearchKeyword, currentSearchField, "All", offset, limit);
            case FILTER -> userService.filterUsersByRole(currentRoleFilter, offset, limit);
            default -> userService.getUsers("ALL", offset, limit);
        };
    }

    // Tổng số lượng user tùy chế độ
    private int getTotalCount() {
        return switch (currentMode) {
            case SEARCH -> totalSearchResults;
            case FILTER -> totalRoleUsers;
            default -> totalUsers;
        };
    }

    // Gắn sự kiện cho header
    public void initHeaderActions() {
        // ----- Gắn sự kiện nút phần header ------
        userManagementView.getSearchButton().addActionListener(e -> searchUsers());
        userManagementView.getRefreshButton().addActionListener(e -> resetState());
        userManagementView.getFilterUserByRoleComboBox().addActionListener(e -> filterUserByRole());
        // ----- Gắn sự kiện cho bàn phím ------
        userManagementView.getSearchField().addActionListener(e -> userManagementView.getSearchButton().doClick());
    }

    // Tìm kiếm người dùng
    private void searchUsers() {
        currentSearchKeyword = userManagementView.getSearchField().getText().trim();
        currentSearchField = (String) userManagementView.getSearchTypeCombo().getSelectedItem();

        if (currentSearchKeyword.isEmpty()) {
            loadAllUsers();
            return;
        }

        int count = userService.countSearchUsers(currentSearchKeyword, currentSearchField, "ALL");
        applyViewMode(UserViewMode.SEARCH, count, "No users found!");
    }

    // Lọc người dùng theo vai trò
    public void filterUserByRole() {
        currentRoleFilter = (String) userManagementView.getFilterUserByRoleComboBox().getSelectedItem();

        if ("All".equalsIgnoreCase(currentRoleFilter)) {
            loadAllUsers();
            return;
        }

        int count = userService.countUsersByRole(currentRoleFilter);
        applyViewMode(UserViewMode.FILTER, count, "No users found for selected role!");
    }

    // Hàm chung để áp dụng chế độ hiển thị (Search / Filter)
    private void applyViewMode(UserViewMode mode, int totalCount, String noResultMessage) {
        currentMode = mode;

        switch (mode) {
            case SEARCH -> totalSearchResults = totalCount;
            case FILTER -> totalRoleUsers = totalCount;
        }

        if (totalCount <= 0) {
            handleNoResults(noResultMessage);
            return;
        }

        currentPage = 1;
        updateTable();
    }

    // Xử lý khi không có kết quả tìm kiếm hoặc lọc
    private void handleNoResults(String message) {
        userManagementView.showInfo(message);
        // Tạo bảng trống
        renderUserTable(List.of(), 0, 1, 1);
    }

    // Gắn sự kiện cho CRUD
    public void initCRUDActions() {
        // ----- Gắn sự kiện phần footer ------
        userManagementView.getAddNewUserButton().addActionListener(e -> showUserForm(null));
        userManagementView.getEditUserButton()
                .addActionListener(e -> editSelectedUser(userManagementView.getUserTable().getSelectedRow()));
        userManagementView.getDeleteUserButton()
                .addActionListener(e -> deleteSelectedUser(userManagementView.getUserTable().getSelectedRow()));
        userManagementView.getResetPasswordButton()
                .addActionListener(e -> resetPassword(userManagementView.getUserTable().getSelectedRow()));
        userManagementView.getViewActivityLogButton()
                .addActionListener(e -> viewActivityLog(userManagementView.getUserTable().getSelectedRow()));
        userManagementView.getViewUserDetailButton()
                .addActionListener(e -> showUserDetail(userManagementView.getUserTable().getSelectedRow()));
    }

    // Code thêm / sửa User
    public void showUserForm(User user) {
        JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(userManagementView);
        userFormView = new UserFormView(owner, user);

        initUserFormActions();
        applyRealtimeValidation();

        userFormView.showUserForm();
    }

    // Hàm gắn chức năng cho UserForm
    private void initUserFormActions() {
        userFormView.getSaveButton().addActionListener(e -> handleSaveUser());
        userFormView.getCancelButton().addActionListener(e -> userFormView.dispose());
    }

    // Áp dụng kiểm tra realtime cho từng field
    private void applyRealtimeValidation() {
        FormUtilities.validateOnFocusLost(
                userFormView.getNameField(),
                Validator::isValidName,
                "Full name must not contain digits or special characters, < 50 characters."
        );

        FormUtilities.validateOnFocusLost(
                userFormView.getUsernameField(),
                Validator::isValidUsername,
                "Username must be at least 4 characters and contain no special characters, < 50 characters."
        );

        FormUtilities.validateOnFocusLost(
                userFormView.getEmailField(),
                Validator::isValidEmail,
                "Invalid email format."
        );

        FormUtilities.validateOnFocusLost(
                userFormView.getPhoneNumberField(),
                Validator::isValidPhone,
                "Phone number must start with 0 and be 10 digits."
        );

        FormUtilities.validateOnFocusLost(
                userFormView.getCitizenIdField(),
                Validator::isValidCitizenId,
                "Citizen ID must be 9 or 12 digits."
        );
    }

    // Hàm lưu User
    private void handleSaveUser() {
        User existingUser = userFormView.getUser();
        boolean isUpdate = existingUser != null && userService.isExistingUser(existingUser.getCode());

        User user = collectUserData(existingUser, isUpdate);
        String validationErrors = validateUser(user, isUpdate);

        if (!validationErrors.isEmpty()) {
            userFormView.showWarning("Please fix the following errors:\n\n" + validationErrors);
            return;
        }

        saveUser(user);
        afterSave(isUpdate);
    }

    // Lấy dữ liệu từ Form
    private User collectUserData(User existingUser, boolean isUpdate) {
        User user = isUpdate ? existingUser : new User();

        if (!isUpdate) {
            user.setCode(userService.generateNextUserCode());
            user.setProfileImage("/images/for_avatar/avt_default.png");
        }

        user.setName(userFormView.getNameField().getText().trim());
        user.setUsername(userFormView.getUsernameField().getText().trim());
        user.setEmail(userFormView.getEmailField().getText().trim());
        user.setPhoneNumber(userFormView.getPhoneNumberField().getText().trim());
        user.setAddress(userFormView.getAddressField().getText().trim());
        user.setCitizenId(userFormView.getCitizenIdField().getText().trim());
        user.setRole((String) userFormView.getRoleComboBox().getSelectedItem());
        user.setGender((String) userFormView.getGenderComboBox().getSelectedItem());

        Date selected = userFormView.getDobChooser().getDate();
        if (selected != null) {
            user.setDateOfBirth(new java.sql.Date(selected.getTime()).toLocalDate());
        }

        String rawPassword = new String(userFormView.getPasswordField().getPassword()).trim();
        if (!rawPassword.isEmpty()) {
            user.setPasswordHash(userService.hashPassword(rawPassword));
        } else if (!isUpdate) {
            user.setPasswordHash(userService.hashPassword("123456"));
        }

        return user;
    }

    // Validate dữ liệu
    private String validateUser(User user, boolean isUpdate) {
        StringBuilder errors = new StringBuilder();

        String name = user.getName();
        String username = user.getUsername();
        String email = user.getEmail();
        String phoneNumber = user.getPhoneNumber();
        String address = user.getAddress();
        String citizenId = user.getCitizenId();
        LocalDate date = user.getDateOfBirth();

        if (FormUtilities.isEmpty(name, username, email,
                phoneNumber, address, citizenId)
                || date == null) {
            errors.append("- Please fill in all required fields and select a valid date of birth.\n");
        }

        if (!Validator.isValidName(name)) errors.append("- Invalid full name.\n");
        if (!Validator.isValidUsername(username)) errors.append("- Invalid username.\n");
        if (!Validator.isValidEmail(email)) errors.append("- Invalid email format.\n");
        if (!Validator.isValidPhone(phoneNumber)) errors.append("- Invalid phone number.\n");
        if (!Validator.isValidCitizenId(citizenId)) errors.append("- Invalid citizen ID.\n");
        if (date != null && Validator.isValidDob(date))
            errors.append("- Date of birth cannot be in the future.\n");

        String currentCode = isUpdate ? user.getCode() : null;
        if (userService.isUsernameTaken(name, currentCode)) errors.append("- Username is already taken.\n");
        if (userService.isEmailTaken(email, currentCode)) errors.append("- Email is already registered.\n");
        if (userService.isPhoneNumberTaken(phoneNumber, currentCode)) errors.append("- Phone number is already registered.\n");
        if (userService.isCitizenIdTaken(citizenId, currentCode)) errors.append("- Citizen ID is already registered.\n");

        return errors.toString();
    }

    // Lưu người dùng
    private void saveUser(User user) {
        userService.saveOrUpdateUser(user);
    }

    // Cập nhật dữ liệu
    private void afterSave(boolean isUpdate) {
        userFormView.setSaved(true);
        userFormView.dispose();

        // Luôn load lại total
        totalUsers = userService.countUsersByRole("ALL");
        recalculatePagination();

        if (!isUpdate) currentPage = totalPages; // nhảy về trang cuối khi thêm mới

        updateTable();
        userManagementView.showInfo("User " + (isUpdate ? "updated" : "created") + " successfully.");
    }

    // Code làm việc với người dùng trong bảng
    private boolean isRowSelected(int rowIndex) {
        // Thông báo nếu không có dữ liệu
        if (currentPageUsers == null || currentPageUsers.isEmpty()) {
            userManagementView.showWarning("No users available.");
            return true;
        }

        // Nếu chưa chọn hoặc chọn chưa hợp lệ
        if (rowIndex < 0 || rowIndex >= currentPageUsers.size()) {
            userManagementView.showWarning("Please select a valid user.");
            return true;
        }
        return false;
    }

    // Hàm lấy User từ trang
    private User getSelectedUser(int rowIndex) {
        return currentPageUsers.get(rowIndex);
    }

    // Chỉnh sửa người dùng
    public void editSelectedUser(int rowIndex) {
        if (isRowSelected(rowIndex))
            return;

        User selectedUser = getSelectedUser(rowIndex);
        User fullUser = userService.getByUserCode(selectedUser.getCode());

        if (fullUser == null) {
            userManagementView.showError("User not found.");
            return;
        }

        showUserForm(fullUser);
    }

    // Xóa người dùng
    public void deleteSelectedUser(int rowIndex) {
        if (isRowSelected(rowIndex))
            return;

        User selectedUser = getSelectedUser(rowIndex);

        if (!userManagementView.confirmDeleteUser(selectedUser))
            return;

        String result = userService.deleteUser(selectedUser.getCode());

        if (result == null) {
            adjustPaginationAfterDelete();
            updateTable();
            userManagementView.showInfo("User deleted successfully.");
        } else {
            userManagementView.showError(result);
        }
    }

    // Hàm căn chỉnh lại trang khi xóa
    private void adjustPaginationAfterDelete() {
        int totalUsers = userService.countUsersByRole("ALL");
        int totalPages = Math.max(1, (int) Math.ceil((double) totalUsers / rowsPerPage));
        if (currentPage > totalPages)
            currentPage = totalPages;
    }

    // Reset password
    public void resetPassword(int rowIndex) {
        if (isRowSelected(rowIndex))
            return;

        User selectedUser = getSelectedUser(rowIndex);
        if (!userManagementView.confirmResetUserPassword(selectedUser))
            return;

        boolean success = userService.resetPassword(selectedUser);
        String message = "Password for user " + selectedUser.getUsername()
                + (success ? " has been reset." : " could not be reset.");
        if (success)
            userManagementView.showInfo(message);
        else
            userManagementView.showError(message);
    }

    private void showUserDetail(int rowIndex) {
        if (isRowSelected(rowIndex))
            return;

        User selectedUser = getSelectedUser(rowIndex);
        User user = userService.getByUserCode(selectedUser.getCode());

        if (user == null) {
            userManagementView.showError("User not found.");
            return;
        }

        UserProfileView profileView = new UserProfileView((JFrame) SwingUtilities.getWindowAncestor(userManagementView),
                user);
        new UserProfileController(profileView);

        profileView.getChangePasswordButton().setVisible(false);
        profileView.setVisible(true);
    }

    public void viewActivityLog(int rowIndex) {
        if (isRowSelected(rowIndex))
            return;

        User user = getSelectedUser(rowIndex);
        List<String> logs = userService.getActivityLogs(user.getCode());
        userManagementView.showActivityLog(user, logs);
    }

    public void initPagingActions() {
        // ----- Gắn sự kiện phần phân trang ------
        userManagementView.getPrevPageButton().addActionListener(e -> previousPage());
        userManagementView.getNextPageButton().addActionListener(e -> nextPage());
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
