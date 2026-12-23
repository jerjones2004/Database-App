package edu.course;

import javafx.application.Application;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DatabaseTutorialApp extends Application {

    private static final String DB_URL = "jdbc:sqlite:database/project_db.db";

    // Main Records tab controls
    private TableView<String[]> mainTable;
    private TextField searchField;
    private TextField studentIdField;
    private TextField courseIdField;
    private TextField semesterField;
    private TextField gradeField;
    private Label mainStatusLabel;
    private String selectedOldSemester = null;

    // JOIN Queries tab controls
    private TableView<String[]> joinTable;
    private Label joinStatusLabel;

    // Summary/Analysis tab controls
    private TableView<String[]> summaryTable;
    private TextField summarySemesterField;
    private Label summaryStatusLabel;

    // =========================================================================
    // PROVIDED / CONNECTION METHOD
    // =========================================================================

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(DB_URL);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    // =========================================================================
    // REQUIRED DATABASE METHODS
    // =========================================================================

    /**
     * 1. Retrieve all enrollment records
     */
    public static List<String[]> getAllEnrollments() throws SQLException {
        List<String[]> results = new ArrayList<>();
        String sql = "SELECT student_id, course_id, semester, grade FROM Enrollment ORDER BY student_id, course_id";

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                results.add(new String[]{
                        String.valueOf(rs.getInt("student_id")),
                        String.valueOf(rs.getInt("course_id")),
                        rs.getString("semester"),
                        rs.getString("grade") == null ? "" : rs.getString("grade")
                });
            }
        }
        return results;
    }

    /**
     * 2. Search enrollment records by Student ID (integer) or Course Name (LIKE)
     */
    public static List<String[]> searchEnrollments(String searchText) throws SQLException {
        if (searchText == null || searchText.trim().isEmpty()) {
            return getAllEnrollments();
        }

        String trimmed = searchText.trim();
        List<String[]> results = new ArrayList<>();

        boolean isStudentId = false;
        int parsedStudentId = -1;
        try {
            parsedStudentId = Integer.parseInt(trimmed);
            isStudentId = true;
        } catch (NumberFormatException ignored) {
            isStudentId = false;
        }

        if (isStudentId) {
            String sql = "SELECT student_id, course_id, semester, grade " +
                         "FROM Enrollment " +
                         "WHERE student_id = ? " +
                         "ORDER BY course_id, semester";

            try (Connection conn = getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setInt(1, parsedStudentId);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new String[]{
                                String.valueOf(rs.getInt("student_id")),
                                String.valueOf(rs.getInt("course_id")),
                                rs.getString("semester"),
                                rs.getString("grade") == null ? "" : rs.getString("grade")
                        });
                    }
                }
            }
        } else {
            String sql = "SELECT e.student_id, e.course_id, e.semester, e.grade " +
                         "FROM Enrollment e " +
                         "JOIN Course c ON e.course_id = c.course_id " +
                         "WHERE c.course_name LIKE ? " +
                         "ORDER BY e.student_id, e.semester";

            try (Connection conn = getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, "%" + trimmed + "%");
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new String[]{
                                String.valueOf(rs.getInt("student_id")),
                                String.valueOf(rs.getInt("course_id")),
                                rs.getString("semester"),
                                rs.getString("grade") == null ? "" : rs.getString("grade")
                        });
                    }
                }
            }
        }
        return results;
    }

    /**
     * 3. Add an enrollment record
     */
    public static int addEnrollment(int studentId, int courseId, String semester, String grade) throws SQLException {
        String sql = "INSERT INTO Enrollment (student_id, course_id, semester, grade) VALUES (?, ?, ?, ?)";

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, studentId);
            pstmt.setInt(2, courseId);
            pstmt.setString(3, semester.trim());
            pstmt.setString(4, grade.trim().toUpperCase());
            return pstmt.executeUpdate();
        }
    }

    /**
     * 4. Update an enrollment record
     */
    public static int updateEnrollment(int studentId, int courseId, String oldSemester,
                                       String newSemester, String newGrade) throws SQLException {
        String sql = "UPDATE Enrollment " +
                     "SET semester = ?, grade = ? " +
                     "WHERE student_id = ? AND course_id = ? AND semester = ?";

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newSemester.trim());
            pstmt.setString(2, newGrade.trim().toUpperCase());
            pstmt.setInt(3, studentId);
            pstmt.setInt(4, courseId);
            pstmt.setString(5, oldSemester.trim());
            return pstmt.executeUpdate();
        }
    }

    /**
     * 5. Delete an enrollment record
     */
    public static int deleteEnrollment(int studentId, int courseId, String semester) throws SQLException {
        String sql = "DELETE FROM Enrollment WHERE student_id = ? AND course_id = ? AND semester = ?";

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, studentId);
            pstmt.setInt(2, courseId);
            pstmt.setString(3, semester.trim());
            return pstmt.executeUpdate();
        }
    }

    /**
     * 6. Validate enrollment information
     */
    public static boolean validateEnrollmentInput(int studentId, int courseId, String semester, String grade) {
        if (studentId <= 0 || courseId <= 0) {
            return false;
        }
        if (semester == null || semester.trim().isEmpty()) {
            return false;
        }
        if (grade == null || grade.trim().isEmpty()) {
            return false;
        }
        // Allows A, B, C, D, F (and standard +/- modifiers present in the database such as A-, B+, C+)
        String normalizedGrade = grade.trim().toUpperCase();
        return normalizedGrade.matches("^(A[+-]?|B[+-]?|C[+-]?|D[+-]?|F)$");
    }

    /**
     * 7. JOIN query 1 – Retrieve Enrollment Details (Student Name, Course Name, Semester, Grade)
     */
    public static List<String[]> getEnrollmentDetails() throws SQLException {
        List<String[]> results = new ArrayList<>();
        String sql = "SELECT s.name AS student_name, c.course_name, e.semester, e.grade " +
                     "FROM Enrollment e " +
                     "JOIN Student s ON e.student_id = s.student_id " +
                     "JOIN Course c ON e.course_id = c.course_id " +
                     "ORDER BY s.name, e.semester, c.course_name";

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                results.add(new String[]{
                        rs.getString("student_name"),
                        rs.getString("course_name"),
                        rs.getString("semester"),
                        rs.getString("grade") == null ? "" : rs.getString("grade")
                });
            }
        }
        return results;
    }

    /**
     * 8. JOIN query 2 – Retrieve Course Roster (Student ID, Student Name, Course ID, Course Name, Semester, Grade)
     */
    public static List<String[]> getCourseRosterJoinResult() throws SQLException {
        List<String[]> results = new ArrayList<>();
        String sql = "SELECT s.student_id, s.name AS student_name, c.course_id, c.course_name, e.semester, e.grade " +
                     "FROM Student s " +
                     "INNER JOIN Enrollment e ON s.student_id = e.student_id " +
                     "INNER JOIN Course c ON e.course_id = c.course_id " +
                     "ORDER BY c.course_id, e.semester, s.student_id";

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                results.add(new String[]{
                        String.valueOf(rs.getInt("student_id")),
                        rs.getString("student_name"),
                        String.valueOf(rs.getInt("course_id")),
                        rs.getString("course_name"),
                        rs.getString("semester"),
                        rs.getString("grade") == null ? "" : rs.getString("grade")
                });
            }
        }
        return results;
    }

    /**
     * 9. Aggregate query: Enrollment counts by course
     */
    public static List<String[]> getEnrollmentCountsByCourse(String semester) throws SQLException {
        List<String[]> results = new ArrayList<>();
        boolean hasSemesterFilter = (semester != null && !semester.trim().isEmpty());

        if (hasSemesterFilter) {
            String trimmedSemester = semester.trim();
            String sql = "SELECT c.course_name, COUNT(e.student_id) AS enrollment_count " +
                         "FROM Course c " +
                         "LEFT JOIN Enrollment e ON c.course_id = e.course_id AND e.semester = ? " +
                         "GROUP BY c.course_id, c.course_name " +
                         "ORDER BY c.course_name";

            try (Connection conn = getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, trimmedSemester);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new String[]{
                                rs.getString("course_name"),
                                trimmedSemester,
                                String.valueOf(rs.getInt("enrollment_count"))
                        });
                    }
                }
            }
        } else {
            String sql = "SELECT c.course_name, COUNT(e.student_id) AS enrollment_count " +
                         "FROM Course c " +
                         "LEFT JOIN Enrollment e ON c.course_id = e.course_id " +
                         "GROUP BY c.course_id, c.course_name " +
                         "ORDER BY c.course_name";

            try (Connection conn = getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql);
                 ResultSet rs = pstmt.executeQuery()) {

                while (rs.next()) {
                    results.add(new String[]{
                            rs.getString("course_name"),
                            "All semesters",
                            String.valueOf(rs.getInt("enrollment_count"))
                    });
                }
            }
        }
        return results;
    }

    // =========================================================================
    // JAVAFX GUI & EVENT HANDLERS
    // =========================================================================

    @Override
    public void start(Stage stage) {
        TabPane tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Tab mainTab = new Tab("Main Records", buildMainRecordsTab());
        Tab joinTab = new Tab("JOIN Queries", buildJoinQueriesTab());
        Tab summaryTab = new Tab("Summary/Analysis", buildSummaryTab());

        tabPane.getTabs().addAll(mainTab, joinTab, summaryTab);

        Scene scene = new Scene(tabPane, 860, 560);
        stage.setTitle("Course Registration");
        stage.setScene(scene);
        stage.show();

        refreshTable();
    }

    private VBox buildMainRecordsTab() {
        VBox root = new VBox(10);
        root.setPadding(new Insets(12));

        // Search bar row
        Label searchLabel = new Label("Search:");
        searchField = new TextField();
        searchField.setPromptText("Search records");
        HBox.setHgrow(searchField, Priority.ALWAYS);

        Button searchBtn = new Button("Search");
        Button clearSearchBtn = new Button("Clear Search");
        Button refreshBtn = new Button("Refresh");

        searchBtn.setOnAction(e -> handleSearch());
        clearSearchBtn.setOnAction(e -> {
            searchField.clear();
            refreshTable();
        });
        refreshBtn.setOnAction(e -> refreshTable());

        HBox searchBox = new HBox(8, searchLabel, searchField, searchBtn, clearSearchBtn, refreshBtn);
        searchBox.setAlignment(Pos.CENTER_LEFT);

        // TableView
        mainTable = new TableView<>();
        configureTableColumns(mainTable, new String[]{"Student ID", "Course ID", "Semester", "Grade"});
        VBox.setVgrow(mainTable, Priority.ALWAYS);

        // Populate input fields when clicking a row
        mainTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal.length >= 4) {
                studentIdField.setText(newVal[0]);
                courseIdField.setText(newVal[1]);
                semesterField.setText(newVal[2]);
                gradeField.setText(newVal[3]);
                selectedOldSemester = newVal[2];
            }
        });

        // Input form
        Label formHeader = new Label("Selected record / input form");
        studentIdField = new TextField();
        courseIdField = new TextField();
        semesterField = new TextField();
        gradeField = new TextField();

        GridPane formGrid = new GridPane();
        formGrid.setHgap(10);
        formGrid.setVgap(8);

        ColumnConstraints colLabel1 = new ColumnConstraints();
        ColumnConstraints colInput1 = new ColumnConstraints();
        colInput1.setHgrow(Priority.ALWAYS);
        ColumnConstraints colLabel2 = new ColumnConstraints();
        ColumnConstraints colInput2 = new ColumnConstraints();
        colInput2.setHgrow(Priority.ALWAYS);
        formGrid.getColumnConstraints().addAll(colLabel1, colInput1, colLabel2, colInput2);

        formGrid.add(new Label("Student ID"), 0, 0);
        formGrid.add(studentIdField, 1, 0);
        formGrid.add(new Label("Course ID"), 2, 0);
        formGrid.add(courseIdField, 3, 0);
        formGrid.add(new Label("Semester"), 0, 1);
        formGrid.add(semesterField, 1, 1);
        formGrid.add(new Label("Grade"), 2, 1);
        formGrid.add(gradeField, 3, 1);

        // Action buttons
        Button addBtn = new Button("Add");
        Button updateBtn = new Button("Update");
        Button deleteBtn = new Button("Delete");

        addBtn.setOnAction(e -> handleAdd());
        updateBtn.setOnAction(e -> handleUpdate());
        deleteBtn.setOnAction(e -> handleDelete());

        HBox buttonBox = new HBox(8, addBtn, updateBtn, deleteBtn);

        mainStatusLabel = new Label("Enrollment records loaded. Rows: 0");

        root.getChildren().addAll(searchBox, mainTable, formHeader, formGrid, buttonBox, mainStatusLabel);
        return root;
    }

    private VBox buildJoinQueriesTab() {
        VBox root = new VBox(10);
        root.setPadding(new Insets(12));

        Label instructionLabel = new Label("Run either JOIN query to display its results. Neither query requires input.");
        Button joinOneBtn = new Button("Enrollment Details JOIN");
        Button joinTwoBtn = new Button("Course Roster JOIN");

        joinOneBtn.setOnAction(e -> handleJoinOne());
        joinTwoBtn.setOnAction(e -> handleJoinTwo());

        HBox btnRow = new HBox(8, joinOneBtn, joinTwoBtn);

        joinTable = new TableView<>();
        configureTableColumns(joinTable, new String[]{"Student Name", "Course Name", "Semester", "Grade"});
        VBox.setVgrow(joinTable, Priority.ALWAYS);

        joinStatusLabel = new Label("Enrollment Details JOIN results loaded. Rows: 0");

        root.getChildren().addAll(instructionLabel, btnRow, joinTable, joinStatusLabel);
        return root;
    }

    private VBox buildSummaryTab() {
        VBox root = new VBox(10);
        root.setPadding(new Insets(12));

        Label headerLabel = new Label("Enrollment Counts by Course");
        Label semLabel = new Label("Semester:");
        summarySemesterField = new TextField();
        summarySemesterField.setPromptText("Optional semester filter (e.g., Fall 2025)");
        summarySemesterField.setPrefWidth(220);

        Button runAggregateBtn = new Button("Run Aggregate Query");
        runAggregateBtn.setOnAction(e -> handleAggregate());

        HBox filterBox = new HBox(8, semLabel, summarySemesterField, runAggregateBtn);
        filterBox.setAlignment(Pos.CENTER_LEFT);

        summaryTable = new TableView<>();
        configureTableColumns(summaryTable, new String[]{"Course Name", "Semester", "Enrollment Count"});
        VBox.setVgrow(summaryTable, Priority.ALWAYS);

        summaryStatusLabel = new Label("Ready to run aggregate query.");

        root.getChildren().addAll(headerLabel, filterBox, summaryTable, summaryStatusLabel);
        return root;
    }

    private void configureTableColumns(TableView<String[]> table, String[] headers) {
        table.getColumns().clear();
        for (int i = 0; i < headers.length; i++) {
            final int colIndex = i;
            TableColumn<String[], String> col = new TableColumn<>(headers[i]);
            col.setCellValueFactory(cellData -> {
                String[] row = cellData.getValue();
                return new SimpleStringProperty(colIndex < row.length ? row[colIndex] : "");
            });
            col.setPrefWidth(140);
            table.getColumns().add(col);
        }
    }

    private void populateTable(TableView<String[]> table, List<String[]> rows) {
        ObservableList<String[]> data = FXCollections.observableArrayList(rows);
        table.setItems(data);
    }

    private void refreshTable() {
        try {
            List<String[]> records = getAllEnrollments();
            populateTable(mainTable, records);
            mainStatusLabel.setText("Enrollment records loaded. Rows: " + records.size());
        } catch (SQLException ex) {
            showError("Database Error", "Failed to load enrollment records: " + ex.getMessage());
        }
    }

    private void handleSearch() {
        try {
            List<String[]> records = searchEnrollments(searchField.getText());
            populateTable(mainTable, records);
            mainStatusLabel.setText("Search results loaded. Rows: " + records.size());
        } catch (SQLException ex) {
            showError("Search Error", "Failed to search enrollments: " + ex.getMessage());
        }
    }

    private void handleAdd() {
        try {
            int studentId = Integer.parseInt(studentIdField.getText().trim());
            int courseId = Integer.parseInt(courseIdField.getText().trim());
            String semester = semesterField.getText();
            String grade = gradeField.getText();

            if (!validateEnrollmentInput(studentId, courseId, semester, grade)) {
                showError("Validation Error", "Enter valid positive Student/Course IDs, a non-empty Semester, and a valid Grade (A-F).");
                return;
            }

            int inserted = addEnrollment(studentId, courseId, semester, grade);
            if (inserted > 0) {
                clearForm();
                refreshTable();
                mainStatusLabel.setText("Enrollment added successfully.");
            }
        } catch (NumberFormatException ex) {
            showError("Input Error", "Student ID and Course ID must be valid integers.");
        } catch (SQLException ex) {
            showError("Insert Error", "Could not add enrollment (check foreign keys / duplicates): " + ex.getMessage());
        }
    }

    private void handleUpdate() {
        String[] selectedRow = mainTable.getSelectionModel().getSelectedItem();
        if (selectedRow == null) {
            showError("Selection Error", "Select an enrollment record from the table before updating.");
            return;
        }

        try {
            int studentId = Integer.parseInt(selectedRow[0]);
            int courseId = Integer.parseInt(selectedRow[1]);
            String oldSemester = (selectedOldSemester != null) ? selectedOldSemester : selectedRow[2];
            String newSemester = semesterField.getText();
            String newGrade = gradeField.getText();

            if (!validateEnrollmentInput(studentId, courseId, newSemester, newGrade)) {
                showError("Validation Error", "Enter a valid non-empty Semester and Grade (A-F).");
                return;
            }

            int updated = updateEnrollment(studentId, courseId, oldSemester, newSemester, newGrade);
            if (updated > 0) {
                clearForm();
                refreshTable();
                mainStatusLabel.setText("Enrollment updated successfully.");
            } else {
                showError("Update Error", "No matching record found to update.");
            }
        } catch (NumberFormatException ex) {
            showError("Input Error", "Invalid Student ID or Course ID.");
        } catch (SQLException ex) {
            showError("Update Error", "Database update failed: " + ex.getMessage());
        }
    }

    private void handleDelete() {
        String[] selectedRow = mainTable.getSelectionModel().getSelectedItem();
        if (selectedRow == null) {
            showError("Selection Error", "Select an enrollment record from the table before deleting.");
            return;
        }

        try {
            int studentId = Integer.parseInt(selectedRow[0]);
            int courseId = Integer.parseInt(selectedRow[1]);
            String semester = selectedRow[2];

            int deleted = deleteEnrollment(studentId, courseId, semester);
            if (deleted > 0) {
                clearForm();
                refreshTable();
                mainStatusLabel.setText("Enrollment deleted successfully.");
            }
        } catch (NumberFormatException ex) {
            showError("Input Error", "Invalid Student ID or Course ID.");
        } catch (SQLException ex) {
            showError("Delete Error", "Database delete failed: " + ex.getMessage());
        }
    }

    private void handleJoinOne() {
        try {
            configureTableColumns(joinTable, new String[]{"Student Name", "Course Name", "Semester", "Grade"});
            List<String[]> rows = getEnrollmentDetails();
            populateTable(joinTable, rows);
            joinStatusLabel.setText("Enrollment Details JOIN results loaded. Rows: " + rows.size());
        } catch (SQLException ex) {
            showError("JOIN Query Error", "Failed to execute Enrollment Details JOIN: " + ex.getMessage());
        }
    }

    private void handleJoinTwo() {
        try {
            configureTableColumns(joinTable, new String[]{
                    "Student ID", "Student Name", "Course ID", "Course Name", "Semester", "Grade"
            });
            List<String[]> rows = getCourseRosterJoinResult();
            populateTable(joinTable, rows);
            joinStatusLabel.setText("Course Roster JOIN results loaded. Rows: " + rows.size());
        } catch (SQLException ex) {
            showError("JOIN Query Error", "Failed to execute Course Roster JOIN: " + ex.getMessage());
        }
    }

    private void handleAggregate() {
        try {
            List<String[]> rows = getEnrollmentCountsByCourse(summarySemesterField.getText());
            populateTable(summaryTable, rows);
            summaryStatusLabel.setText("Aggregate results loaded. Rows: " + rows.size());
        } catch (SQLException ex) {
            showError("Aggregate Query Error", "Failed to run aggregate query: " + ex.getMessage());
        }
    }

    private void clearForm() {
        studentIdField.clear();
        courseIdField.clear();
        semesterField.clear();
        gradeField.clear();
        selectedOldSemester = null;
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}