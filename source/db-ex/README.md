# 学生教务管理系统（数据库系统实验）

基于 Spring Boot + MySQL 实现的学生教务管理系统，覆盖**数据库表设计、索引与完整性约束、SQL 增删改查、统计分析、SQL 练习台、安全性与注入防护**六部分内容，对应实验要求 (1)–(4) 各项。

---

## 一、技术栈

| 层 | 技术 | 版本 |
|---|---|---|
| JDK | OpenJDK | 21.0.7 |
| 框架 | Spring Boot | 4.1.2 |
| Spring | Spring Framework | 7.0.10 |
| Web 容器 | Tomcat | 11.0.27 |
| **ORM** | **MyBatis-Plus** | **3.5.18.1（spring-boot4-starter）** |
| **SQL 引擎** | **MyBatis + JSqlParser** | **mybatis-spring 4.1.0** |
| 原生 SQL | JdbcTemplate + HikariCP | 保留用于动态 SQL |
| 数据库 | MySQL | 8.0.46（Docker 容器 `mysql-test`）|
| 前端 | 原生 HTML + CSS + JS | 无框架依赖 |
| 构建 | Maven Wrapper | mvnw 3.9.16 |

### 为什么 MyBatis-Plus 与 JdbcTemplate 并存

两者分工明确，各取所长：

| 场景 | 用哪个 | 原因 |
|---|---|---|
| 单表增删改查 | **MyBatis-Plus** `BaseMapper` | `insert / updateById / deleteById / selectById` 自动生成，不用写 SQL |
| 条件查询、唯一性校验 | **MyBatis-Plus** `LambdaQueryWrapper` | 类型安全，字段名写错编译期就报错 |
| 分页 | **MyBatis-Plus** `PaginationInnerInterceptor` | 自动拼 `LIMIT`，防全表更新插件兜底 |
| 多表 JOIN、聚合统计 | MyBatis `@Select` | SQL 直白，便于写进实验报告的 30 条练习 |
| 「SQL 练习」页执行任意 SQL | **JdbcTemplate** | 需要运行时拼装的动态 SQL，Mapper 做不到 |

> 注意：MyBatis-Plus 3.5.9 起把分页插件拆到了独立模块 `mybatis-plus-jsqlparser`
> （因为 JSqlParser 体积大），pom 里必须一起引入，否则 `PaginationInnerInterceptor` 编译不过。

---

## 二、运行前的准备

### 1. 启动 MySQL 容器

数据库跑在 Docker 里，先确认容器已启动：

```powershell
docker ps --filter name=mysql-test
```

若没启动：

```powershell
docker start mysql-test
```

容器信息：
- 容器名：`mysql-test`
- 镜像：`mysql:8.0`
- 端口：`3306`
- 账号 / 密码：`root` / 通过环境变量 `DB_PASSWORD` 提供
- 数据库：`ex-2`
- 数据卷：`mysql-test-data`（持久化，重启不丢数据）

### 2. 确认数据库连接配置

配置文件：`src/main/resources/application.properties`

```properties
spring.datasource.url=jdbc:mysql://127.0.0.1:3306/ex-2?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
spring.datasource.username=root
spring.datasource.password=${DB_PASSWORD}
```

> ⚠️ **踩坑记录**：`characterEncoding` 必须写 Java 字符集名 **`UTF-8`**，不能写 MySQL 的 `utf8mb4`。
> 写成 `utf8mb4` 会导致 `Failed to obtain JDBC Connection`，且错误信息不会直接说明原因。

---

## 三、运行方式

### 方式一：IDEA 里直接运行（推荐，改动即时生效）

1. 用 IDEA 打开项目目录 `D:\idea\project\db-ex`
2. 等待 Maven 依赖下载完成
3. 找到 `src/main/java/org/example/dbex/DbExApplication.java`
4. 点击 `main` 方法左侧的绿色三角 → **Run 'DbExApplication'**
5. 浏览器打开 <http://localhost:8080>

### 方式二：命令行用 Maven 插件运行

```powershell
cd D:\idea\project\db-ex
.\mvnw.cmd spring-boot:run
```

停止：`Ctrl + C`

### 方式三：打包成 jar 运行

```powershell
cd D:\idea\project\db-ex
.\mvnw.cmd -DskipTests package
java -jar target\db-ex-0.0.1-SNAPSHOT.jar
```

### 验证是否启动成功

```powershell
curl http://localhost:8080/api/health
```

正常返回：

```json
{"status":"UP","database":"ex-2","mysqlVersion":"8.0.46",
 "studentCount":116,"courseCount":30,"enrollmentCount":149}
```

---

## 四、界面功能

启动后访问 <http://localhost:8080>，左侧共 7 个功能页：

| 页面 | 功能 | 对应实验要求 |
|---|---|---|
| **仪表盘** | 统计卡片、院系分布条形图、成绩分段图、平均分排名 | (2) 统计查询 |
| **学生管理** | 条件查询、新增、编辑、删除 | (3) 增删改查 |
| **课程管理** | 课程查询、新增、编辑、删除（含先修课自引用外键） | (3) 增删改查 |
| **选课管理** | 选课、成绩录入、退课、按课程/未录入筛选 | (3) 增删改查 |
| **统计分析** | 院系人数与均分、各课程成绩统计 | (2) 聚合查询 |
| **SQL 练习** | 30 条练习语句在线执行，结果表格展示 | (2) 30 条 SQL |
| **数据库安全** | SQL 注入对比演示、约束清单、索引清单 | (4) 安全与完整性 |

---

## 五、数据库设计

### 5.1 表结构

三张表：`Student`（学生）、`Course`（课程）、`SC`（选课成绩）。

```
Student(Sno PK, Sname UNIQUE, Ssex, Sage, Sdept)
Course(Cno PK, Cname, Ccredit, Cpno → Course.Cno)   -- 自引用外键：先修课
SC(Sno PK, Cno PK, Grade)                           -- 复合主键，两个外键
    FK Sno → Student.Sno  ON DELETE CASCADE
    FK Cno → Course.Cno   ON DELETE CASCADE
```

### 5.2 完整性约束

| 约束类型 | 具体内容 |
|---|---|
| **实体完整性** | `Student.Sno` 主键、`Course.Cno` 主键、`SC(Sno,Cno)` 复合主键 |
| **参照完整性** | `SC.Sno → Student.Sno`、`SC.Cno → Course.Cno`、`Course.Cpno → Course.Cno`，均带级联规则 |
| **用户定义完整性** | `Sname` 唯一；`Ssex ∈ {男,女}`；`Sage ∈ [15,60]`；`Ccredit ∈ [1,10]`；`Grade ∈ [0,100] 或 NULL` |

约束已在 `ex-2` 库中实际生效（可用「数据库安全」页的约束清单查看）：

```
ck_student_sex      CHECK   Ssex IN ('男','女')
ck_student_age      CHECK   Sage BETWEEN 15 AND 60
ck_course_credit    CHECK   Ccredit BETWEEN 1 AND 10
ck_sc_grade         CHECK   Grade BETWEEN 0 AND 100
uk_student_sname    UNIQUE  Sname
pk_* / fk_*         PRIMARY / FOREIGN KEY
```

### 5.3 索引设计

索引不是越多越好，每条都对应一个真实查询场景：

| 索引 | 所在表 | 对应查询场景 |
|---|---|---|
| `PRIMARY (Sno)` | Student | 按学号精确查 |
| `Sname` (唯一) | Student | 姓名唯一性校验、按姓名查 |
| `idx_student_dept (Sdept)` | Student | **按院系筛选**、`GROUP BY Sdept` 统计 |
| `PRIMARY (Cno)` | Course | 按课程号查 |
| `Cpno` (外键自动) | Course | 自连接查先修课 |
| `PRIMARY (Sno,Cno)` | SC | 复合主键；最左前缀 `Sno` 可覆盖「按学生查选课」 |
| `Cno` (外键自动) | SC | 按课程查选课名单 |
| `idx_sc_grade (Grade)` | SC | **成绩区间查询**、分档统计 `CASE WHEN Grade >= 90` |

> 关键点：`SC` 的主键是 `(Sno, Cno)`，按 `Cno` 查询**用不上**这个复合主键（最左前缀原则），
> 所以必须单独建索引，否则「某课程的选课名单」会全表扫描。

### 5.4 SQL 脚本

| 文件 | 用途 |
|---|---|
| `src/main/resources/sql/schema.sql` | 完整建库建表脚本（含全部约束、索引、视图、示例数据） |
| `src/main/resources/sql/enhance_constraints.sql` | 在已有数据的库上补索引与 CHECK 约束的补丁脚本 |

---

## 六、REST 接口清单

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/health` | 健康检查 + 数据库连通性 |
| GET | `/api/students?keyword=&dept=` | 学生条件查询 |
| POST | `/api/students` | 新增学生 |
| PUT | `/api/students/{sno}` | 修改学生 |
| DELETE | `/api/students/{sno}` | 删除学生（级联删选课） |
| GET | `/api/courses?keyword=` | 课程查询 |
| POST/PUT/DELETE | `/api/courses...` | 课程增改删 |
| GET | `/api/enrollments?keyword=&cno=&onlyUngraded=` | 选课查询 |
| POST | `/api/enrollments` | 选课 |
| PUT | `/api/enrollments/{sno}/{cno}` | 录入成绩 |
| DELETE | `/api/enrollments/{sno}/{cno}` | 退课 |
| GET | `/api/stats/summary` | 概览统计 |
| GET | `/api/stats/by-dept` | 院系统计 |
| GET | `/api/stats/by-course` | 课程统计 |
| GET | `/api/stats/grade-distribution` | 成绩分布 |
| GET | `/api/stats/top-students?limit=10` | 平均分排名 |
| GET | `/api/sql/practices` | 30 条练习 SQL |
| POST | `/api/sql/execute` | 执行 SQL（带白名单） |
| GET | `/api/security/injection-demo?input=` | SQL 注入对比演示 |
| GET | `/api/security/constraints` | 约束与索引清单 |

统一响应格式：

```json
{ "code": 0, "message": "success", "data": ... }
```

`code` 非 0 表示失败，`errors` 字段会给出具体字段的校验错误。

---

## 七、安全性与完整性机制

### 7.1 三层防线

```
前端表单校验  →  Bean Validation 注解  →  数据库约束（PK/FK/UNIQUE/CHECK）
```

任一层拦截都会返回可读的中文提示，不会把数据库原始报错直接抛给用户。

### 7.2 SQL 注入防护

`StudentDao` / `CourseDao` / `EnrollmentDao` 中**所有** SQL 均使用占位符 `?` 参数化执行。

「数据库安全」页提供了在线对比：

| 输入 | 拼接方式（危险） | 参数化（安全） |
|---|---|---|
| `' OR '1'='1` | 返回 **116 行**（WHERE 被绕过） | 返回 **0 行** |

### 7.3 SQL 执行白名单

`/api/sql/execute` 只允许 `SELECT / INSERT / UPDATE / DELETE / SHOW / DESC / EXPLAIN`，
拒绝 `DROP / TRUNCATE / ALTER / CREATE / GRANT` 等危险语句。

---

## 八、项目结构

```
db-ex/
├── pom.xml
├── mvnw / mvnw.cmd
└── src/main/
    ├── java/org/example/dbex/
    │   ├── DbExApplication.java
    │   ├── config/      ApiResponse、GlobalExceptionHandler、BusinessException、
    │   │                MybatisPlusConfig（MapperScan + 分页 + 防全表更新）
    │   ├── model/       Student、Course、Enrollment
    │   │                （@TableName/@TableId/@TableField + Bean Validation + Lombok）
    │   ├── mapper/      StudentMapper、CourseMapper、EnrollmentMapper
    │   │                （继承 BaseMapper，复杂查询用 @Select）
    │   ├── service/     CourseMsService（业务校验 + 事务 + LambdaQueryWrapper）
    │   └── controller/  Student / Course / Enrollment / Stats / Sql / Security / Health
    └── resources/
        ├── application.properties
        ├── sql/         schema.sql、enhance_constraints.sql
        └── static/      index.html、css/app.css、js/app.js
```

### 数据访问层设计要点

**1. 单表 CRUD 交给 BaseMapper**

```java
// 新增：不用写 INSERT
studentMapper.insert(student);
// 按主键查询：主键取自 @TableId("Sno")
Student s = studentMapper.selectById("2026001");
// 修改 / 删除
studentMapper.updateById(student);
studentMapper.deleteById("2026001");
```

**2. 条件查询交给 LambdaQueryWrapper（类型安全）**

```java
Long dup = studentMapper.selectCount(
    Wrappers.<Student>lambdaQuery()
            .eq(Student::getSname, sname)
            .ne(Student::getSno, sno));
```

**3. 复合主键（SC 表）的特殊处理**

`SC` 的主键是 `(Sno, Cno)`，MyBatis-Plus 的 `BaseMapper` 只支持单一主键，
所以 `Enrollment` 实体**不标 `@TableId`**（启动时会打印一条 WARN，属正常），
按主键的增删改改用 `@Select/@Update/@Delete` 显式声明：

```java
@Update("UPDATE SC SET Grade = #{grade} WHERE Sno = #{sno} AND Cno = #{cno}")
int updateGrade(@Param("sno") String sno, @Param("cno") String cno, @Param("grade") Integer grade);
```

**4. 防止误删全表**

`MybatisPlusConfig` 里注册了 `BlockAttackInnerInterceptor`，
任何不带 `WHERE` 条件的 `UPDATE/DELETE` 会被直接拦截。

---

## 九、实验报告截图建议

| 实验要求 | 建议截图位置 |
|---|---|
| (1) 建表 | IDEA 里执行 `schema.sql`；或「数据库安全」页的约束清单 |
| (2) 30 条 SQL | 「SQL 练习」页逐条执行，结果表格可直接截图 |
| (3) 系统界面 | 仪表盘、学生管理、课程管理、选课管理、统计分析各一页 |
| (4) 安全与完整性 | 「数据库安全」页的注入对比 + 约束清单 + 索引清单 |

---

## 十、常见问题

**Q0：一运行就开始 pull `mysql` 镜像，为什么不连本地容器？**
A：这是 Spring Initializr 勾选数据库时留下的坑，两样东西凑在一起就会触发：
① `pom.xml` 里的 `spring-boot-docker-compose` 依赖；② 项目根目录的 `compose.yaml`
（内容是模板：`mysql:latest` + `mydatabase` + `<example-password>`，与本项目的 `ex-2` 毫无关系）。

Spring Boot 启动时会检测到 compose 文件并自动执行 `docker compose up`，于是去拉镜像。
**已通过两处改动修复**：
- 移除了 `spring-boot-docker-compose` 依赖
- 把 `compose.yaml` 重命名为 `compose.yaml.disabled`

修复后启动不会再触发任何 Docker 操作，应用直接连本地 `mysql-test` 容器的 `ex-2` 库。
如需恢复参考，把 `.disabled` 后缀去掉即可，但别忘了它会再次被自动执行。

**Q1：启动报 `Failed to obtain JDBC Connection`**
A：① 确认 `docker ps` 里 `mysql-test` 在跑；② 确认 URL 里是 `characterEncoding=UTF-8` 而非 `utf8mb4`。

**Q2：端口 8080 被占用**
A：在 `application.properties` 里改 `server.port=8081`，或先关掉占用进程。

**Q3：页面中文乱码**
A：服务端已统一 UTF-8。若用 PowerShell 直接调接口看到乱码，那是 PowerShell 5.1 的解码问题，浏览器访问正常（可用 `System.Net.WebClient` 指定 UTF-8 验证）。

**Q4：删除学生后选课记录也没了**
A：这是设计行为。`SC` 表对 `Student` 的外键设置了 `ON DELETE CASCADE`（级联删除），属于参照完整性的一部分。
