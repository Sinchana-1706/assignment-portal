package com.ecommerce;

import static spark.Spark.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import com.google.gson.Gson;
import org.apache.commons.fileupload.*;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;

class Assignment {
    public String id, title, dueDate;
    public String questionFilePath;
    public Assignment(String id, String title, String dueDate, String questionFilePath) {
        this.id = id; this.title = title; this.dueDate = dueDate; this.questionFilePath = questionFilePath;
    }
}
class Submission {
    public String assignmentId, studentName, rollNo, filePath, marks, remarks;
    public Submission(String assignmentId, String studentName, String rollNo, String filePath) {
        this.assignmentId = assignmentId; this.studentName = studentName; this.rollNo = rollNo;
        this.filePath = filePath; this.marks = ""; this.remarks = "";
    }
}

public class App {
    public static Map<String, Assignment> assignments = new HashMap<>();
    public static List<Submission> submissions = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        port(8081);
        staticFiles.location("/public");

        // Teacher adds new assignment with question file upload
        post("/add-assignment", (req, res) -> {
            if (!ServletFileUpload.isMultipartContent(req.raw())) {
                res.status(400); return "Form must have enctype=multipart/form-data.";
            }
            DiskFileItemFactory factory = new DiskFileItemFactory();
            ServletFileUpload upload = new ServletFileUpload(factory);
            List<FileItem> items = upload.parseRequest(req.raw());

            String title = null, dueDate = null; FileItem fileItem = null;
            for (FileItem item : items) {
                if (item.isFormField()) {
                    if (item.getFieldName().equals("title")) title = item.getString();
                    else if (item.getFieldName().equals("dueDate")) dueDate = item.getString();
                } else fileItem = item;
            }
            if (title == null || dueDate == null || fileItem == null) {
                res.status(400); return "Missing fields.";
            }
            Path dir = Paths.get("question_uploads");
            Files.createDirectories(dir);
            String filePath = "question_uploads/" + fileItem.getName();
            fileItem.write(new File(filePath));
            String id = "A" + (assignments.size() + 1);
            assignments.put(id, new Assignment(id, title, dueDate, filePath));
            res.type("application/json");
            return new Gson().toJson(assignments.values());
        });

        // Get all assignments
        get("/assignments", (req, res) -> {
            res.type("application/json");
            return new Gson().toJson(assignments.values());
        });

        // Student uploads assignment
        post("/upload", (req, res) -> {
            if (!ServletFileUpload.isMultipartContent(req.raw())) {
                res.status(400); return "Invalid upload";
            }
            DiskFileItemFactory factory = new DiskFileItemFactory();
            ServletFileUpload upload = new ServletFileUpload(factory);
            List<FileItem> items = upload.parseRequest(req.raw());
            String studentName = null, rollNo = null, assignmentId = null;
            FileItem fileItem = null;
            for (FileItem item : items) {
                if (item.isFormField()) {
                    if (item.getFieldName().equals("studentName")) studentName = item.getString();
                    else if (item.getFieldName().equals("rollNo")) rollNo = item.getString();
                    else if (item.getFieldName().equals("assignmentId")) assignmentId = item.getString();
                } else fileItem = item;
            }
            if (fileItem == null) return "No file selected!";
            Path dir = Paths.get("uploads");
            Files.createDirectories(dir);
            String filePath = "uploads/" + fileItem.getName();
            fileItem.write(new File(filePath));
            submissions.add(new Submission(assignmentId, studentName, rollNo, filePath));
            Map<String, String> data = new HashMap<>();
            data.put("studentName", studentName);
            data.put("rollNo", rollNo);
            data.put("filePath", filePath);
            data.put("message", "Upload successful!");
            res.type("application/json");
            return new Gson().toJson(data);
        });

        // View submissions for teacher
        get("/submissions", (req, res) -> {
            res.type("application/json");
            return new Gson().toJson(submissions);
        });

        // Teacher evaluates submission
        post("/evaluate", (req, res) -> {
            String studentName = req.queryParams("studentName");
            String assignmentId = req.queryParams("assignmentId");
            String marks = req.queryParams("marks");
            String remarks = req.queryParams("remarks");
            for (Submission s : submissions) {
                if (s.studentName.equals(studentName) && s.assignmentId.equals(assignmentId)) {
                    s.marks = marks;
                    s.remarks = remarks;
                }
            }
            res.type("application/json");
            return "{\"msg\":\"Evaluation saved!\"}";
        });

        // Deadline reminder
        get("/reminders", (req, res) -> {
            List<Map<String, String>> reminders = new ArrayList<>();
            String today = java.time.LocalDate.now().toString();
            for (Assignment a : assignments.values()) {
                if (a.dueDate.compareTo(today) >= 0) {
                    Map<String, String> map = new HashMap<>();
                    map.put("assignment", a.title);
                    map.put("dueDate", a.dueDate);
                    reminders.add(map);
                }
            }
            res.type("application/json");
            return new Gson().toJson(reminders);
        });

        // Student view for their submitted assignments and marks
        get("/my-submissions", (req, res) -> {
            String rollNo = req.queryParams("rollNo");
            List<Map<String, String>> studentSubs = new ArrayList<>();
            for (Submission s : submissions) {
                if (s.rollNo != null && rollNo != null && s.rollNo.equalsIgnoreCase(rollNo.trim())) {
                    Map<String, String> data = new HashMap<>();
                    Assignment a = assignments.get(s.assignmentId);
                    data.put("title", a != null ? a.title : s.assignmentId);
                    data.put("marks", s.marks == null ? "" : s.marks);
                    data.put("remarks", s.remarks == null ? "" : s.remarks);
                    data.put("dueDate", a != null ? a.dueDate : "");
                    studentSubs.add(data);
                }
            }
            res.type("application/json");
            return new Gson().toJson(studentSubs);
        });
    }
}
