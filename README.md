# 拾光 · 校园活动报名管理系统

校园活动管理与报名系统。支持活动发布、组合筛选、名单分页、报名与取消，提供 11 个 HTTP 接口和中文管理页面。后端使用 Java 17、Spring Boot 3.5.10 和 MyBatis-Plus 3.5.12，支持 MySQL 8.4 与 H2。页面随应用一起启动。

报名时先通过带余量条件的 SQL 更新扣减名额，再写入报名表。活动 ID 与学生 ID 的联合唯一约束拦截重复报名。两步在同一个事务中执行，插入失败时退回名额。[并发集成测试](src/test/java/cn/campus/CampusTest.java)覆盖同一学生重复提交和多名学生争抢最后一席两种场景。

## 同一批名额会不会被扣两次

企业内部培训和限额活动都需要处理最后一席被多人申请、单个用户重复提交和取消报名三类问题。项目采用校园数据模拟这些流程。先扣减名额，再写入报名记录。如果唯一约束拒绝写入，事务必须回滚前一次扣减。取消操作删除成功后才释放名额。

**MySQL 8.4.9 本地回归**　两种场景各 50 轮，每轮 16 个线程通过屏障同时发出报名请求，合计 1,600 次。100 轮均满足响应码、报名记录数与剩余名额断言。

| 场景 | 初始容量 | 提交数 | 成功 | 预期冲突 | 每轮最终余量 |
|---|---:|---:|---:|---:|---:|
| 16 个不同学生抢最后 1 席 | 1 | 800 | 50 | 750 次已满 | 0 |
| 同一学生提交 16 次 | 16 | 800 | 50 | 750 次重复 | 15 |

[逐轮原始数据](docs/quota-mysql.csv) · [并发测试代码](src/test/java/cn/campus/QuotaConsistencyIT.java) · [复现与指标说明](docs/verification.md)

![演示界面](docs/preview.png)

## 先用三分钟体验

安装 JDK 17。首次构建需要联网下载 Maven 和依赖，无需预先安装 MySQL。Windows PowerShell 下执行以下命令。若使用 GitHub 的 Download ZIP，解压后在含 pom.xml 的目录打开终端，从第三行开始执行。

```powershell
git clone https://github.com/GJBIN/campus-signup.git
cd campus-signup
.\mvnw.cmd package
.\start-demo.cmd
```

macOS 或 Linux 下在项目目录运行 `./mvnw package`，再运行 `java -jar target/campus-signup.jar`。

1. 打开 [本机演示页](http://127.0.0.1:18080/)。Windows 启动脚本会自动打开浏览器。完成首次构建后可双击 **start-demo.cmd** 再次启动。
2. 默认第一项为「Java 后端实战沙龙」，已占 5/6 席。先选择名单内的陈一禾，再点确认报名。页面提示已经报名，右下角显示 409，余量仍为 1。
3. 选择名单外的余乐并报名，人数变为 6/6，按钮禁用。翻到名单第一页取消余乐的报名，名额恢复。
4. 新建容量 2 的活动，添加两名学生并报名。尝试把容量改为 1，观察 409。编辑为关闭报名，验证不可新增、仍可取消。全部取消后才能删除。
5. 搜索框支持标题模糊查询，分类填「技术」，状态选「开放」。在浏览器按 F12 打开网络面板，筛选 Fetch/XHR 可查看请求、响应和状态码。

演示使用 H2 内存数据库，预置 8 名虚构学生、8 场活动。关闭启动窗口或按 Ctrl+C 后数据消失，重启恢复初始状态。端口已占用时可执行 `java -jar target/campus-signup.jar --server.port=18082` 并访问新端口。

**使用范围**　本地教学用的管理端，默认只监听本机。没有登录、角色权限或审批流，选择学生即代表该学生操作。请使用虚构数据，不要开放公网。取消会删除报名记录，统计只计算当前有效报名。每个活动的 OPEN / CLOSED 状态由管理端手动设置。

## 从代码开始

用 IDEA 打开 pom.xml，项目 SDK 设为 17，等待 Maven 导入，运行 cn.campus.CampusApplication。项目已带 Maven Wrapper，首次从源码构建需联网。Windows PowerShell 在本目录运行下列命令。macOS 或 Linux 可用 `sh mvnw`。

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
java -jar target/campus-signup.jar
```

| 文件 | 阅读重点 |
|---|---|
| [schema.sql](src/main/resources/schema.sql) | 约束、外键、索引和名额范围 |
| [Models.java](src/main/java/cn/campus/Models.java) | 请求参数、校验注解、实体、分页响应 |
| [CampusController.java](src/main/java/cn/campus/CampusController.java) | 请求路径、请求体和返回状态 |
| [CampusService.java](src/main/java/cn/campus/CampusService.java) | 搜索、报名事务、取消、容量修改 |
| [ActivityMapper.java](src/main/java/cn/campus/ActivityMapper.java) | 条件扣减、行锁、统计 SQL |
| [RegistrationMapper.java](src/main/java/cn/campus/RegistrationMapper.java) | 名单关联查询、取消报名 |
| [ApiErrors.java](src/main/java/cn/campus/ApiErrors.java) | 参数错误和业务异常的 HTTP 映射 |
| [CampusTest.java](src/test/java/cn/campus/CampusTest.java) | 真实 HTTP 请求、并发测试、数据库断言 |
| [app.js](src/main/resources/static/app.js) | 浏览器如何发请求并刷新名单 |

## MySQL 持久化运行

单独准备 MySQL 8.4 的空数据库 campus，字符集 utf8mb4，使用仅限该库的本地账号。首次运行需要建表、索引、外键和读写权限，默认使用 InnoDB。启动时执行 schema.sql 的 CREATE TABLE IF NOT EXISTS，不会删除已有表，也不会迁移旧表。请勿连接真实业务库。

```powershell
$env:SPRING_PROFILES_ACTIVE='mysql'
$env:DB_URL='jdbc:mysql://127.0.0.1:3306/campus?characterEncoding=UTF-8&connectionTimeZone=Asia/Shanghai'
$env:DB_USER='campus'
$env:DB_PASSWORD=[System.Net.NetworkCredential]::new('',(Read-Host 'MySQL password' -AsSecureString)).Password
$env:SEED_DEMO='true'
java -jar target/campus-signup.jar
```

仅当学生表、活动表都为空且 SEED_DEMO=true 时插入演示数据。MySQL 模式默认不填充。关闭此终端清除本次设置。若要复跑集成测试，在**专用测试库**中设置上述环境变量，把 DB_URL 的库名改成已建的 campus_test，执行 `.\mvnw.cmd test`。测试会留下虚构记录。用普通新终端运行测试则默认使用内存库。

## Docker Compose 部署

需要已运行的 Docker 引擎和 Compose v2。配置包含应用、MySQL 8.4、数据库健康检查和独立命名卷。只发布本机 18081 端口，数据库不映射到宿主机。第一次启动在容器内构建并运行 H2 集成测试，应用启动后连接 MySQL。

1. 将 .env.example 复制为 .env，设置不同的 DB_PASSWORD、DB_ROOT_PASSWORD，建议使用独立随机字母数字密码。保留 .env 在本机，勿提交。
2. 在项目目录执行下列命令。

```powershell
docker compose config --quiet
docker compose up -d --build
docker compose ps
docker compose logs --tail 80 app
Invoke-RestMethod 'http://127.0.0.1:18081/api/activities?size=1'
```

打开 [Docker 演示页](http://127.0.0.1:18081/)。创建活动后执行 `docker compose restart app`，等待启动完成，再验证数据仍在。用 `docker compose down` 停止，命名卷保留。已有数据库卷的口令不会随 .env 自动修改。Docker 配置通过 Compose 规范校验，本机没有 Docker 引擎，尚未做容器启动实测。

## 接口与测试

[OpenAPI 3.0.3](src/main/resources/static/openapi.json) 可通过 Apifox 的「导入数据 → OpenAPI/Swagger」导入，也可访问 [在线 JSON](http://127.0.0.1:18080/openapi.json)。本地基础地址为 http://127.0.0.1:18080，Docker 环境请改为 18081。请求体使用 application/json。

| 方法 | 路径 | 作用 |
|---|---|---|
| POST | /api/students | 创建学生，学号唯一 |
| GET | /api/students | 按 ID 升序分页 |
| POST | /api/activities | 创建活动 |
| GET | /api/activities | 按 keyword、category、status 组合查询，按 ID 倒序 |
| GET | /api/activities/{id} | 活动详情 |
| PUT | /api/activities/{id} | 全量修改，容量下限为已报名人数且至少为 1 |
| DELETE | /api/activities/{id} | 仅删除没有报名的活动 |
| POST | /api/activities/{id}/registrations | 提交 studentId |
| DELETE | /api/activities/{id}/registrations/{studentId} | 取消并归还名额，路径末尾是学生 ID |
| GET | /api/activities/{id}/registrations | 名单分页，按报名时间、主键倒序 |
| GET | /api/activities/{id}/stats | 总容量、剩余名额、实际报名数 |

列表使用 page、size，默认 1、20，size 最大 100。响应包含 page、size、total 和 records。创建成功 201，查询或修改成功 200，删除成功 204。参数错误 400，资源不存在 404，重复、满员、关闭等冲突 409。业务失败示例为 `{"code":"ALREADY_REGISTERED","message":"该同学已经报名"}`。

### PowerShell 实际操作

```powershell
$base='http://127.0.0.1:18080/api'
$s=Invoke-RestMethod -Method Post -Uri "$base/students" -ContentType 'application/json' -Body (@{studentNo=('A'+[DateTime]::Now.Ticks);name='Demo'} | ConvertTo-Json)
$a=Invoke-RestMethod -Method Post -Uri "$base/activities" -ContentType 'application/json' -Body '{"title":"Java Lab","category":"Tech","location":"A201","capacity":2,"status":"OPEN"}'
$url="$base/activities/$($a.id)"
Invoke-RestMethod -Method Post -Uri "$url/registrations" -ContentType 'application/json' -Body (@{studentId=$s.id} | ConvertTo-Json)
Invoke-RestMethod "$url/stats"
Invoke-RestMethod -Method Delete -Uri "$url/registrations/$($s.id)"
Invoke-RestMethod "$url/stats"
```

### Apifox 离线场景

在本机 18080 启动服务后，使用 Node.js 和 Apifox CLI 2.2.12 执行以下命令。用例自建活动和学生，完成后删除该活动，保留一条测试学生记录。学号使用秒级时间戳，两次运行至少间隔一秒。

```powershell
npx.cmd --yes --package=apifox-cli@2.2.12 apifox run docs/signup.apifox-cli.json --color off
```

[Apifox 实测日志](docs/apifox-result.txt) 包含 9 个请求与 12 个断言。[Postman 2.1 集合](docs/signup.postman_collection.json) 供其他客户端导入，和 Apifox CLI 用例为两种格式。默认都指向 18080。另见 [集成测试结果](docs/tests.txt)。

## 验证范围

同一套 7 项 HTTP 集成测试分别在 H2 和 MySQL 8.4.9 跑通。两个并发场景各用 8 个线程，分别验证同一学生重复提交与不同学生争最后一席。成功数、错误码、统计接口和报名表行数均有断言。另用 Edge 测试页面创建、报名、重复提示、取消、删除，核对了 390 像素窄屏布局。这些测试不能推导出生产环境吞吐量。
