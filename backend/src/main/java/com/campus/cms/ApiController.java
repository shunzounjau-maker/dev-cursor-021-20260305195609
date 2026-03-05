package com.campus.cms;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final DatabaseService databaseService;

    public ApiController(DatabaseService databaseService) {
        this.databaseService = databaseService;
    }

    @PostMapping("/auth/login")
    public Object login(@RequestBody Map<String, Object> body) {
        String username = (String) body.get("username");
        String password = (String) body.get("password");
        Map<String, Object> result = databaseService.login(username, password);
        if (result == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        return result;
    }

    @GetMapping("/me")
    public Object me(HttpServletRequest request) {
        AuthUser user = requireLogin(request);
        return databaseService.me(user.id());
    }

    @PutMapping("/me")
    public Object updateMe(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        AuthUser user = requireLogin(request);
        return databaseService.updateMe(user.id(), body);
    }

    @GetMapping("/admin/dashboard")
    public Object dashboard(HttpServletRequest request) {
        requireRole(request, "admin");
        return databaseService.dashboard();
    }

    @GetMapping("/teachers")
    public List<Map<String, Object>> listTeachers(HttpServletRequest request) {
        requireRole(request, "admin");
        return databaseService.listTeachers();
    }

    @PostMapping("/teachers")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createTeacher(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        requireRole(request, "admin");
        return databaseService.createTeacher(body);
    }

    @GetMapping("/students")
    public List<Map<String, Object>> listStudents(HttpServletRequest request) {
        requireRole(request, "admin");
        return databaseService.listStudents();
    }

    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createStudent(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        requireRole(request, "admin");
        return databaseService.createStudent(body);
    }

    @GetMapping("/courses")
    public List<Map<String, Object>> listCourses(HttpServletRequest request) {
        requireRole(request, "admin");
        return databaseService.listCourses();
    }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createCourse(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        requireRole(request, "admin");
        return databaseService.createCourse(body);
    }

    @GetMapping("/classes")
    public List<Map<String, Object>> listClasses(HttpServletRequest request) {
        requireRole(request, "admin");
        return databaseService.listClasses();
    }

    @PostMapping("/classes")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createClass(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        requireRole(request, "admin");
        return databaseService.createClass(body);
    }

    @GetMapping("/teacher/classes")
    public List<Map<String, Object>> teacherClasses(HttpServletRequest request) {
        AuthUser user = requireRole(request, "teacher");
        return databaseService.teacherClasses(user.id());
    }

    @GetMapping("/classes/{classId}/students")
    public List<Map<String, Object>> classStudents(HttpServletRequest request, @PathVariable long classId) {
        AuthUser user = requireRole(request, "teacher");
        return databaseService.classStudentsForTeacher(user.id(), classId);
    }

    @PostMapping("/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> enroll(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        AuthUser user = requireRole(request, "student");
        long classId = ((Number) body.get("class_id")).longValue();
        return databaseService.enrollStudent(user.id(), classId);
    }

    @GetMapping("/timetable")
    public List<Map<String, Object>> timetable(HttpServletRequest request) {
        AuthUser user = requireRole(request, "student");
        return databaseService.timetable(user.id());
    }

    @GetMapping("/grades")
    public List<Map<String, Object>> myGrades(HttpServletRequest request) {
        AuthUser user = requireRole(request, "student");
        return databaseService.studentGrades(user.id());
    }

    @PostMapping("/grades")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> recordGrade(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        AuthUser user = requireRole(request, "teacher");
        long enrollmentId = ((Number) body.get("enrollment_id")).longValue();
        int score = ((Number) body.get("score")).intValue();
        return databaseService.upsertGrade(user.id(), enrollmentId, score);
    }

    private AuthUser requireLogin(HttpServletRequest request) {
        Object raw = request.getAttribute(AuthFilter.ATTR_USER);
        if (!(raw instanceof Map<?, ?> map)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        Number uid = (Number) map.get("uid");
        String username = (String) map.get("username");
        String role = (String) map.get("role");
        return new AuthUser(uid.longValue(), username, role);
    }

    private AuthUser requireRole(HttpServletRequest request, String role) {
        AuthUser user = requireLogin(request);
        if (!role.equals(user.role())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "无权访问该资源");
        }
        return user;
    }

    private record AuthUser(long id, String username, String role) {}
}
