# Campus Management System

基于 **Java + Spring Boot + SQLite**（后端）与 **Vue 3 + Element Plus**（前端）的校园管理系统实现。

## 1. 功能完成情况

- 用户登录与基于角色访问控制（admin / teacher / student）
- 管理员：
  - 教师管理（创建/列表）
  - 学生管理（创建/列表）
  - 课程管理（创建/列表）
  - 开课管理（创建/列表）
  - Dashboard 统计
- 教师：
  - 查看本人开课
  - 查看某开课学生名单
  - 录入/修改成绩
- 学生：
  - 选课（含学分上限与重复选课约束）
  - 查看课表
  - 查看成绩
- 个人信息：
  - 查询个人信息
  - 修改个人信息

## 2. 项目结构

```text
.
├── backend/                  # Spring Boot 后端
├── frontend/                 # Vue 3 前端
├── docs/
│   └── previews/             # 页面可视化预览（静态 HTML）
├── start.sh                  # 一键启动脚本
├── stop.sh                   # 停止脚本
└── README_log.md             # 开发日志与测试记录
```

## 3. 一键启动

```bash
chmod +x start.sh stop.sh
./start.sh
```

启动后：

- 后端 API: `http://localhost:3000/api`
- 前端页面: `http://localhost:5173`

停止服务：

```bash
./stop.sh
```

> `start.sh` 会在本地目录 `.tools/` 自动准备 JDK 与 Maven（若系统未安装）。

## 4. 种子数据

后端启动时会自动读取 `/workspace/data/021/seed/` 下的 JSON 数据导入 SQLite（仅在数据库为空时导入一次）。

数据库文件：`backend/data/campus.db`（由 Spring 配置 `jdbc:sqlite:./data/campus.db` 生成）

## 5. 冒烟测试

后端启动后执行：

```bash
bash /workspace/data/021/tests/smoke_test.sh http://localhost:3000/api
```

目标：9/9 PASS。

## 6. 主要 API

- `POST /api/auth/login`
- `GET/PUT /api/me`
- `GET /api/admin/dashboard`
- `GET/POST /api/teachers`
- `GET/POST /api/students`
- `GET/POST /api/courses`
- `GET/POST /api/classes`
- `GET /api/teacher/classes`
- `GET /api/classes/{classId}/students`
- `POST /api/enrollments`
- `GET /api/timetable`
- `GET /api/grades`
- `POST /api/grades`

## 7. 前端说明

前端使用单页面方式实现：

- 登录页
- 管理员视图（Dashboard + 教师/学生/课程/开课列表）
- 教师视图（我的开课 + 成绩录入）
- 学生视图（选课 + 课表 + 成绩）

同时提供 `docs/previews/` 静态预览页面，便于无浏览器截图环境下展示核心界面结构。
