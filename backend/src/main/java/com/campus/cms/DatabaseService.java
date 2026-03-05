package com.campus.cms;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DatabaseService {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final JdbcTemplate jdbcTemplate;
    private final AuthUtil authUtil;

    public DatabaseService(JdbcTemplate jdbcTemplate, AuthUtil authUtil) {
        this.jdbcTemplate = jdbcTemplate;
        this.authUtil = authUtil;
    }

    @PostConstruct
    public void init() throws Exception {
        Files.createDirectories(Path.of("data"));
        createTables();
        seedIfNeeded();
    }

    private void createTables() {
        jdbcTemplate.execute("PRAGMA foreign_keys = ON");
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS users (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  username TEXT NOT NULL UNIQUE,
                  password_hash TEXT NOT NULL,
                  role TEXT NOT NULL,
                  name TEXT NOT NULL,
                  email TEXT
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS teachers (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  user_id INTEGER NOT NULL UNIQUE,
                  staff_no TEXT NOT NULL UNIQUE,
                  department TEXT,
                  FOREIGN KEY(user_id) REFERENCES users(id)
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS students (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  user_id INTEGER NOT NULL UNIQUE,
                  student_no TEXT NOT NULL UNIQUE,
                  grade TEXT,
                  class_name TEXT,
                  FOREIGN KEY(user_id) REFERENCES users(id)
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS courses (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  code TEXT NOT NULL UNIQUE,
                  name TEXT NOT NULL,
                  credits INTEGER NOT NULL,
                  description TEXT
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS classes (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  course_id INTEGER NOT NULL,
                  teacher_id INTEGER NOT NULL,
                  semester TEXT NOT NULL,
                  schedule TEXT NOT NULL,
                  capacity INTEGER NOT NULL,
                  FOREIGN KEY(course_id) REFERENCES courses(id),
                  FOREIGN KEY(teacher_id) REFERENCES teachers(id)
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS enrollments (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  class_id INTEGER NOT NULL,
                  student_id INTEGER NOT NULL,
                  enrolled_at TEXT NOT NULL,
                  UNIQUE(class_id, student_id),
                  FOREIGN KEY(class_id) REFERENCES classes(id),
                  FOREIGN KEY(student_id) REFERENCES students(id)
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS grades (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  enrollment_id INTEGER NOT NULL UNIQUE,
                  score INTEGER NOT NULL,
                  updated_at TEXT NOT NULL,
                  FOREIGN KEY(enrollment_id) REFERENCES enrollments(id)
                )
                """);
    }

    private void seedIfNeeded() throws Exception {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        if (count != null && count > 0) {
            return;
        }
        Path seedDir = Path.of("/workspace/data/021/seed");
        if (!Files.exists(seedDir)) {
            return;
        }

        List<Map<String, Object>> users = MAPPER.readValue(new File(seedDir.resolve("users.json").toString()), new TypeReference<>() {});
        for (Map<String, Object> u : users) {
            String username = (String) u.get("username");
            String salt = authUtil.randomSalt(username);
            String hash = authUtil.hashPassword((String) u.get("password"), salt);
            jdbcTemplate.update(
                    "INSERT INTO users (username, password_hash, role, name, email) VALUES (?,?,?,?,?)",
                    username, hash, u.get("role"), u.get("name"), u.get("email")
            );
        }

        List<Map<String, Object>> teachers = MAPPER.readValue(new File(seedDir.resolve("teachers.json").toString()), new TypeReference<>() {});
        for (Map<String, Object> t : teachers) {
            Long uid = findUserIdByUsername((String) t.get("username"));
            jdbcTemplate.update(
                    "INSERT INTO teachers (user_id, staff_no, department) VALUES (?,?,?)",
                    uid, t.get("staff_no"), t.get("department")
            );
        }

        List<Map<String, Object>> students = MAPPER.readValue(new File(seedDir.resolve("students.json").toString()), new TypeReference<>() {});
        for (Map<String, Object> s : students) {
            Long uid = findUserIdByUsername((String) s.get("username"));
            jdbcTemplate.update(
                    "INSERT INTO students (user_id, student_no, grade, class_name) VALUES (?,?,?,?)",
                    uid, s.get("student_no"), s.get("grade"), s.get("class_name")
            );
        }

        List<Map<String, Object>> courses = MAPPER.readValue(new File(seedDir.resolve("courses.json").toString()), new TypeReference<>() {});
        for (Map<String, Object> c : courses) {
            jdbcTemplate.update(
                    "INSERT INTO courses (code, name, credits, description) VALUES (?,?,?,?)",
                    c.get("code"), c.get("name"), ((Number) c.get("credits")).intValue(), c.get("description")
            );
        }

        List<Map<String, Object>> classes = MAPPER.readValue(new File(seedDir.resolve("classes.json").toString()), new TypeReference<>() {});
        for (Map<String, Object> cl : classes) {
            Long courseId = findCourseIdByCode((String) cl.get("course_code"));
            Long teacherId = findTeacherIdByStaffNo((String) cl.get("teacher_staff_no"));
            jdbcTemplate.update(
                    "INSERT INTO classes (course_id, teacher_id, semester, schedule, capacity) VALUES (?,?,?,?,?)",
                    courseId, teacherId, cl.get("semester"), cl.get("schedule"), ((Number) cl.get("capacity")).intValue()
            );
        }
    }

    public Map<String, Object> login(String username, String password) {
        List<Map<String, Object>> users = jdbcTemplate.queryForList(
                "SELECT id, username, role, name, password_hash FROM users WHERE username = ?",
                username
        );
        if (users.isEmpty()) {
            return null;
        }
        Map<String, Object> user = users.get(0);
        if (!authUtil.verifyPassword(password, (String) user.get("password_hash"))) {
            return null;
        }
        long id = ((Number) user.get("id")).longValue();
        String token = authUtil.issueToken(id, (String) user.get("username"), (String) user.get("role"));
        return Map.of(
                "token", token,
                "user", Map.of(
                        "id", id,
                        "username", user.get("username"),
                        "role", user.get("role"),
                        "name", user.get("name")
                )
        );
    }

    public Map<String, Object> createTeacher(Map<String, Object> body) {
        String username = required(body, "username");
        String password = required(body, "password");
        String name = required(body, "name");
        String staffNo = required(body, "staff_no");
        String dept = required(body, "department");
        String email = required(body, "email");
        try {
            String salt = authUtil.randomSalt(username);
            String hash = authUtil.hashPassword(password, salt);
            jdbcTemplate.update("INSERT INTO users (username,password_hash,role,name,email) VALUES (?,?,?,?,?)",
                    username, hash, "teacher", name, email);
            Long uid = findUserIdByUsername(username);
            jdbcTemplate.update("INSERT INTO teachers (user_id,staff_no,department) VALUES (?,?,?)",
                    uid, staffNo, dept);
            Long tid = findTeacherIdByStaffNo(staffNo);
            return Map.of("id", tid, "username", username, "name", name, "staff_no", staffNo, "department", dept, "email", email);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("教师用户名或工号已存在");
        }
    }

    public Map<String, Object> createStudent(Map<String, Object> body) {
        String username = required(body, "username");
        String password = required(body, "password");
        String name = required(body, "name");
        String studentNo = required(body, "student_no");
        String grade = required(body, "grade");
        String className = required(body, "class_name");
        String email = required(body, "email");
        try {
            String salt = authUtil.randomSalt(username);
            String hash = authUtil.hashPassword(password, salt);
            jdbcTemplate.update("INSERT INTO users (username,password_hash,role,name,email) VALUES (?,?,?,?,?)",
                    username, hash, "student", name, email);
            Long uid = findUserIdByUsername(username);
            jdbcTemplate.update("INSERT INTO students (user_id,student_no,grade,class_name) VALUES (?,?,?,?)",
                    uid, studentNo, grade, className);
            Long sid = findStudentIdByStudentNo(studentNo);
            return Map.of("id", sid, "username", username, "name", name, "student_no", studentNo,
                    "grade", grade, "class_name", className, "email", email);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("学生用户名或学号已存在");
        }
    }

    public Map<String, Object> createCourse(Map<String, Object> body) {
        String code = required(body, "code");
        String name = required(body, "name");
        int credits = ((Number) body.get("credits")).intValue();
        String description = (String) body.getOrDefault("description", "");
        jdbcTemplate.update("INSERT INTO courses (code,name,credits,description) VALUES (?,?,?,?)",
                code, name, credits, description);
        Long id = findCourseIdByCode(code);
        return Map.of("id", id, "code", code, "name", name, "credits", credits, "description", description);
    }

    public Map<String, Object> createClass(Map<String, Object> body) {
        long courseId = ((Number) body.get("course_id")).longValue();
        long teacherId = ((Number) body.get("teacher_id")).longValue();
        String semester = required(body, "semester");
        String schedule = required(body, "schedule");
        int capacity = ((Number) body.get("capacity")).intValue();
        jdbcTemplate.update("INSERT INTO classes (course_id,teacher_id,semester,schedule,capacity) VALUES (?,?,?,?,?)",
                courseId, teacherId, semester, schedule, capacity);
        Long id = jdbcTemplate.queryForObject("SELECT last_insert_rowid()", Long.class);
        return Map.of("id", id, "course_id", courseId, "teacher_id", teacherId, "semester", semester, "schedule", schedule, "capacity", capacity);
    }

    public Map<String, Object> enrollStudent(long userId, long classId) {
        Long studentId = findStudentIdByUserId(userId);
        if (studentId == null) {
            throw new IllegalArgumentException("学生信息不存在");
        }
        Integer capacity = jdbcTemplate.queryForObject("SELECT capacity FROM classes WHERE id = ?", Integer.class, classId);
        if (capacity == null) {
            throw new IllegalArgumentException("开课不存在");
        }
        Integer current = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM enrollments WHERE class_id = ?", Integer.class, classId);
        if (current != null && current >= capacity) {
            throw new IllegalArgumentException("课程容量已满");
        }
        int totalCredits = currentSemesterCredits(studentId);
        int addCredits = jdbcTemplate.queryForObject(
                "SELECT c.credits FROM classes cl JOIN courses c ON c.id = cl.course_id WHERE cl.id = ?",
                Integer.class, classId);
        if (totalCredits + addCredits > 30) {
            throw new IllegalArgumentException("超过学期学分上限");
        }
        try {
            jdbcTemplate.update("INSERT INTO enrollments (class_id,student_id,enrolled_at) VALUES (?,?,?)",
                    classId, studentId, Instant.now().toString());
            Long id = jdbcTemplate.queryForObject("SELECT last_insert_rowid()", Long.class);
            return Map.of("id", id, "class_id", classId, "message", "选课成功");
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("请勿重复选课");
        }
    }

    public Map<String, Object> upsertGrade(long teacherUserId, long enrollmentId, int score) {
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("成绩必须在 0-100 之间");
        }
        Integer allowed = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM enrollments e
                JOIN classes cl ON cl.id = e.class_id
                JOIN teachers t ON t.id = cl.teacher_id
                WHERE e.id = ? AND t.user_id = ?
                """, Integer.class, enrollmentId, teacherUserId);
        if (allowed == null || allowed == 0) {
            throw new IllegalArgumentException("无权录入该成绩");
        }
        Integer exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM grades WHERE enrollment_id = ?", Integer.class, enrollmentId);
        if (exists != null && exists > 0) {
            jdbcTemplate.update("UPDATE grades SET score = ?, updated_at = ? WHERE enrollment_id = ?",
                    score, Instant.now().toString(), enrollmentId);
            Long gid = jdbcTemplate.queryForObject("SELECT id FROM grades WHERE enrollment_id = ?", Long.class, enrollmentId);
            return Map.of("id", gid, "enrollment_id", enrollmentId, "score", score, "message", "成绩录入成功");
        } else {
            jdbcTemplate.update("INSERT INTO grades (enrollment_id,score,updated_at) VALUES (?,?,?)",
                    enrollmentId, score, Instant.now().toString());
            Long gid = jdbcTemplate.queryForObject("SELECT last_insert_rowid()", Long.class);
            return Map.of("id", gid, "enrollment_id", enrollmentId, "score", score, "message", "成绩录入成功");
        }
    }

    public List<Map<String, Object>> listTeachers() {
        return jdbcTemplate.query("""
                SELECT t.id, u.username, u.name, t.staff_no, t.department, u.email
                FROM teachers t JOIN users u ON u.id = t.user_id
                ORDER BY t.id
                """, mapRow());
    }

    public List<Map<String, Object>> listStudents() {
        return jdbcTemplate.query("""
                SELECT s.id, u.username, u.name, s.student_no, s.grade, s.class_name, u.email
                FROM students s JOIN users u ON u.id = s.user_id
                ORDER BY s.id
                """, mapRow());
    }

    public List<Map<String, Object>> listCourses() {
        return jdbcTemplate.query("SELECT id, code, name, credits, description FROM courses ORDER BY id", mapRow());
    }

    public List<Map<String, Object>> listClasses() {
        return jdbcTemplate.query("SELECT id, course_id, teacher_id, semester, schedule, capacity FROM classes ORDER BY id", mapRow());
    }

    public List<Map<String, Object>> timetable(long userId) {
        return jdbcTemplate.query("""
                SELECT c.name AS course_name, u.name AS teacher_name, cl.schedule, cl.semester
                FROM enrollments e
                JOIN students s ON s.id = e.student_id
                JOIN classes cl ON cl.id = e.class_id
                JOIN courses c ON c.id = cl.course_id
                JOIN teachers t ON t.id = cl.teacher_id
                JOIN users u ON u.id = t.user_id
                WHERE s.user_id = ?
                ORDER BY cl.id
                """, mapRow(), userId);
    }

    public List<Map<String, Object>> studentGrades(long userId) {
        return jdbcTemplate.query("""
                SELECT c.name AS course_name, g.score
                FROM grades g
                JOIN enrollments e ON e.id = g.enrollment_id
                JOIN students s ON s.id = e.student_id
                JOIN classes cl ON cl.id = e.class_id
                JOIN courses c ON c.id = cl.course_id
                WHERE s.user_id = ?
                ORDER BY g.id
                """, mapRow(), userId);
    }

    public List<Map<String, Object>> teacherClasses(long userId) {
        return jdbcTemplate.query("""
                SELECT cl.id, c.code AS course_code, c.name AS course_name, cl.semester, cl.schedule, cl.capacity
                FROM classes cl
                JOIN courses c ON c.id = cl.course_id
                JOIN teachers t ON t.id = cl.teacher_id
                WHERE t.user_id = ?
                ORDER BY cl.id
                """, mapRow(), userId);
    }

    public List<Map<String, Object>> classStudentsForTeacher(long userId, long classId) {
        Integer allowed = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM classes cl
                JOIN teachers t ON t.id = cl.teacher_id
                WHERE cl.id = ? AND t.user_id = ?
                """, Integer.class, classId, userId);
        if (allowed == null || allowed == 0) {
            throw new IllegalArgumentException("无权查看该开课学生名单");
        }
        return jdbcTemplate.query("""
                SELECT e.id AS enrollment_id, u.name AS student_name, s.student_no, s.grade, s.class_name
                FROM enrollments e
                JOIN students s ON s.id = e.student_id
                JOIN users u ON u.id = s.user_id
                WHERE e.class_id = ?
                ORDER BY e.id
                """, mapRow(), classId);
    }

    public Map<String, Object> dashboard() {
        int studentCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM students", Integer.class);
        int teacherCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM teachers", Integer.class);
        int courseCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM courses", Integer.class);
        int classCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM classes", Integer.class);
        return Map.of(
                "students", studentCount,
                "teachers", teacherCount,
                "courses", courseCount,
                "classes", classCount
        );
    }

    public Map<String, Object> me(long userId) {
        List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT id, username, role, name, email FROM users WHERE id = ?", userId
        );
        if (list.isEmpty()) {
            throw new IllegalArgumentException("用户不存在");
        }
        return list.get(0);
    }

    public Map<String, Object> updateMe(long userId, Map<String, Object> body) {
        String name = (String) body.get("name");
        String email = (String) body.get("email");
        jdbcTemplate.update("UPDATE users SET name = COALESCE(?,name), email = COALESCE(?,email) WHERE id = ?",
                name, email, userId);
        return me(userId);
    }

    private String required(Map<String, Object> body, String key) {
        Object v = body.get(key);
        if (v == null) {
            throw new IllegalArgumentException("缺少字段: " + key);
        }
        return String.valueOf(v);
    }

    private Long findUserIdByUsername(String username) {
        List<Long> ids = jdbcTemplate.query("SELECT id FROM users WHERE username = ?", (rs, rn) -> rs.getLong("id"), username);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Long findTeacherIdByStaffNo(String staffNo) {
        List<Long> ids = jdbcTemplate.query("SELECT id FROM teachers WHERE staff_no = ?", (rs, rn) -> rs.getLong("id"), staffNo);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Long findStudentIdByStudentNo(String studentNo) {
        List<Long> ids = jdbcTemplate.query("SELECT id FROM students WHERE student_no = ?", (rs, rn) -> rs.getLong("id"), studentNo);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Long findStudentIdByUserId(long userId) {
        List<Long> ids = jdbcTemplate.query("SELECT id FROM students WHERE user_id = ?", (rs, rn) -> rs.getLong("id"), userId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Long findCourseIdByCode(String code) {
        List<Long> ids = jdbcTemplate.query("SELECT id FROM courses WHERE code = ?", (rs, rn) -> rs.getLong("id"), code);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private int currentSemesterCredits(long studentId) {
        Integer credits = jdbcTemplate.queryForObject("""
                SELECT COALESCE(SUM(c.credits), 0)
                FROM enrollments e
                JOIN classes cl ON cl.id = e.class_id
                JOIN courses c ON c.id = cl.course_id
                WHERE e.student_id = ? AND cl.semester = '2024-2025-2'
                """, Integer.class, studentId);
        return credits == null ? 0 : credits;
    }

    private RowMapper<Map<String, Object>> mapRow() {
        return (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            int count = rs.getMetaData().getColumnCount();
            for (int i = 1; i <= count; i++) {
                map.put(rs.getMetaData().getColumnLabel(i), rs.getObject(i));
            }
            return map;
        };
    }
}
