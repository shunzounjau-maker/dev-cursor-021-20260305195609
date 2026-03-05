<template>
  <el-container style="min-height: 100vh; padding: 16px">
    <el-main>
      <el-card v-if="!token" style="max-width: 460px; margin: 0 auto">
        <template #header>校园管理系统登录</template>
        <el-form :model="loginForm" label-width="90px">
          <el-form-item label="用户名">
            <el-input v-model="loginForm.username" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="loginForm.password" type="password" show-password />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="login">登录</el-button>
          </el-form-item>
        </el-form>
      </el-card>

      <div v-else>
        <el-space direction="vertical" style="width: 100%">
          <el-card>
            <el-space>
              <el-tag type="success">{{ user.username }}</el-tag>
              <el-tag>{{ user.role }}</el-tag>
              <span>{{ user.name }}</span>
              <el-button @click="logout">退出</el-button>
            </el-space>
          </el-card>

          <el-tabs v-if="user.role === 'admin'" type="border-card">
            <el-tab-pane label="Dashboard">
              <el-button type="primary" @click="loadAdminDashboard">刷新统计</el-button>
              <pre>{{ dashboard }}</pre>
            </el-tab-pane>
            <el-tab-pane label="教师管理">
              <el-button type="primary" @click="loadTeachers">刷新教师列表</el-button>
              <pre>{{ teachers }}</pre>
            </el-tab-pane>
            <el-tab-pane label="学生管理">
              <el-button type="primary" @click="loadStudents">刷新学生列表</el-button>
              <pre>{{ students }}</pre>
            </el-tab-pane>
            <el-tab-pane label="课程管理">
              <el-button type="primary" @click="loadCourses">刷新课程列表</el-button>
              <pre>{{ courses }}</pre>
            </el-tab-pane>
            <el-tab-pane label="开课管理">
              <el-button type="primary" @click="loadClasses">刷新开课列表</el-button>
              <pre>{{ classes }}</pre>
            </el-tab-pane>
          </el-tabs>

          <el-tabs v-else-if="user.role === 'teacher'" type="border-card">
            <el-tab-pane label="我的开课">
              <el-button type="primary" @click="loadTeacherClasses">刷新</el-button>
              <pre>{{ teacherClasses }}</pre>
            </el-tab-pane>
            <el-tab-pane label="成绩录入">
              <el-form :model="gradeForm" inline>
                <el-form-item label="选课ID">
                  <el-input-number v-model="gradeForm.enrollment_id" :min="1" />
                </el-form-item>
                <el-form-item label="分数">
                  <el-input-number v-model="gradeForm.score" :min="0" :max="100" />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" @click="recordGrade">提交</el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>
          </el-tabs>

          <el-tabs v-else type="border-card">
            <el-tab-pane label="选课">
              <el-form :model="enrollForm" inline>
                <el-form-item label="开课ID">
                  <el-input-number v-model="enrollForm.class_id" :min="1" />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" @click="enroll">选课</el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>
            <el-tab-pane label="我的课表">
              <el-button type="primary" @click="loadTimetable">刷新课表</el-button>
              <pre>{{ timetable }}</pre>
            </el-tab-pane>
            <el-tab-pane label="我的成绩">
              <el-button type="primary" @click="loadGrades">刷新成绩</el-button>
              <pre>{{ grades }}</pre>
            </el-tab-pane>
          </el-tabs>
        </el-space>
      </div>
    </el-main>
  </el-container>
</template>

<script setup>
import { reactive, ref } from "vue";
import axios from "axios";
import { ElMessage } from "element-plus";

const api = axios.create({ baseURL: "http://localhost:3000/api" });

const token = ref(localStorage.getItem("token") || "");
const user = ref(JSON.parse(localStorage.getItem("user") || "null"));
if (token.value) {
  api.defaults.headers.common.Authorization = `Bearer ${token.value}`;
}

const loginForm = reactive({ username: "admin", password: "admin123" });
const dashboard = ref({});
const teachers = ref([]);
const students = ref([]);
const courses = ref([]);
const classes = ref([]);
const teacherClasses = ref([]);
const timetable = ref([]);
const grades = ref([]);
const enrollForm = reactive({ class_id: 1 });
const gradeForm = reactive({ enrollment_id: 1, score: 90 });

async function login() {
  try {
    const { data } = await api.post("/auth/login", loginForm);
    token.value = data.token;
    user.value = data.user;
    api.defaults.headers.common.Authorization = `Bearer ${token.value}`;
    localStorage.setItem("token", token.value);
    localStorage.setItem("user", JSON.stringify(user.value));
    ElMessage.success("登录成功");
  } catch (err) {
    ElMessage.error(err?.response?.data?.message || "登录失败");
  }
}

function logout() {
  token.value = "";
  user.value = null;
  localStorage.removeItem("token");
  localStorage.removeItem("user");
  delete api.defaults.headers.common.Authorization;
}

async function loadAdminDashboard() {
  dashboard.value = (await api.get("/admin/dashboard")).data;
}
async function loadTeachers() {
  teachers.value = (await api.get("/teachers")).data;
}
async function loadStudents() {
  students.value = (await api.get("/students")).data;
}
async function loadCourses() {
  courses.value = (await api.get("/courses")).data;
}
async function loadClasses() {
  classes.value = (await api.get("/classes")).data;
}
async function loadTeacherClasses() {
  teacherClasses.value = (await api.get("/teacher/classes")).data;
}
async function recordGrade() {
  try {
    await api.post("/grades", gradeForm);
    ElMessage.success("成绩录入成功");
  } catch (err) {
    ElMessage.error(err?.response?.data?.message || "成绩录入失败");
  }
}
async function enroll() {
  try {
    await api.post("/enrollments", enrollForm);
    ElMessage.success("选课成功");
  } catch (err) {
    ElMessage.error(err?.response?.data?.message || "选课失败");
  }
}
async function loadTimetable() {
  timetable.value = (await api.get("/timetable")).data;
}
async function loadGrades() {
  grades.value = (await api.get("/grades")).data;
}
</script>
