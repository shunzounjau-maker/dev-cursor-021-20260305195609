# README_log

## 1. 环境与版本信息

- OS: Linux 6.12.72-linuxkit
- Node.js: `v20.19.4`
- npm: `10.8.2`
- JDK: 本项目使用 `.tools/` 内本地 JDK 21（`start.sh` 自动下载）
- Maven: 本项目使用 `.tools/` 内本地 Maven 3.9.9（`start.sh` 自动下载）
- 后端框架: Spring Boot 3.3.4
- 前端框架: Vue 3 + Element Plus
- 数据库: SQLite（`backend/data/campus.db`）
- 初始化方式: 后端启动时执行建表与 seed 导入（当 `users` 为空时导入）

## 2. 启动与部署过程

按顺序执行：

1. `chmod +x start.sh stop.sh`
2. `./start.sh`
3. 前端访问 `http://localhost:5173`
4. 后端 API `http://localhost:3000/api`

若停止服务：

- `./stop.sh`

## 3. 测试过程与结果

### 3.1 冒烟测试

- 脚本：`/workspace/data/021/tests/smoke_test.sh`
- 命令：`bash /workspace/data/021/tests/smoke_test.sh http://localhost:3000/api`
- 结果：`9 / 9 PASS`
- 分步结果：
  - Step 1 Admin Login: PASS
  - Step 2 Create Teacher: PASS
  - Step 3 Create Student: PASS
  - Step 4 Create Course: PASS
  - Step 5 Create Class: PASS
  - Step 6 Enroll Student: PASS
  - Step 7 Record Grade: PASS
  - Step 8 Student Timetable: PASS
  - Step 9 Student Grades: PASS

### 3.2 手动验收要点

- 管理员：创建教师/学生/课程/开课，查看 Dashboard
- 教师：查看自己开课，录入成绩
- 学生：选课、查看课表、查看成绩
- 权限：已验证学生访问 `GET /api/teachers` 返回 `403`

## 4. 界面与交互可视化

由于当前环境无浏览器截图采集流程，提供等价静态预览：

- `docs/previews/login.html`
- `docs/previews/admin-dashboard.html`

并在前端 `frontend/src/App.vue` 中实现可运行版页面。

## 5. 性能与稳定性观察（进阶）

执行了 100 次串行请求观察（单进程、无网络代理）：

- 登录：`POST /api/auth/login`，平均约 `6.53 ms`
- 成绩查询：`GET /api/grades`，平均约 `5.14 ms`
- Dashboard：`GET /api/admin/dashboard`，平均约 `4.67 ms`
- 样本内错误率：`0%`

## 6. 总结与后续改进方向

当前完成了核心业务闭环（登录、角色权限、管理员维护、选课、录分、课表/成绩查询），并接入 seed 数据与一键启动脚本。

后续可继续优化：

1. 增强前端 CRUD 表单与数据表格交互
2. 补充后端单元测试与集成测试
3. 增加分页、筛选、按学期查询与 GPA 汇总
4. 引入审计日志表和操作追踪
5. 增加 Docker Compose 一键部署
