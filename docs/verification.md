# 名额一致性验证

## 为什么把两种情况分开

仅剩一席时，超额报名可能被余量条件挡住，但这无法说明同一人连续提交时会不会多扣名额。第二组故意设置 16 个空位，让 16 个线程使用同一学员 ID 提交。只有 1 个请求应成功，剩余 15 个名额必须保留。

## 怎样复现

JDK 17。在根目录执行 `./mvnw -B -ntp "-Dtest=CampusTest,QuotaConsistencyIT" test`，Windows 运行 `.\mvnw.cmd -B -ntp "-Dtest=CampusTest,QuotaConsistencyIT" test`。默认使用 H2。在 MySQL 上复测须按 README 配置专用的空测试库，库名以 _test 结尾。本次运行使用独立 MySQL 8.4.9、本机随机 HTTP 端口、Spring Boot、HikariCP 和真实 HTTP 请求。脚本会向测试库写入虚构数据。

- 7 个原有测试覆盖报名、取消、查询及回滚，新增 1 个测试包含 100 轮。只有新增测试计入下表。
- 每轮建一个新活动。16 个任务用 CyclicBarrier 同步起跑，等待全部返回后直接用 JDBC 查报名表行数和活动剩余量。下一轮使用新活动。
- `target/quota-check.csv` 记录每轮结果。发布的 [MySQL 实测快照](quota-mysql.csv) 保留测试版本、场景、轮次、请求总数、成功数、符合预期的冲突数、容量、报名行数、余量及断言结果。
- last_seat 要求 1 个 201 和 15 个 FULL 冲突，one_student 要求 1 个 201 和 15 个 ALREADY_REGISTERED 冲突。两组冲突都必须是 HTTP 409。
- 两组均要求最终只有一行报名记录且剩余量等于容量减一。100 轮中 100 轮通过。1,600 为累计报名请求数，排除建活动和建学员请求。并发度为每轮 16 个客户端线程，单机样本不能反映线上吞吐量或故障率。
