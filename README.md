# 理发预约系统（Hair Appointment System）

一个不依赖任何第三方库、基于 JDK 11 内置 `com.sun.net.httpserver` 的理发预约系统。
数据保存在内存中，重启后清空，适合演示与学习。

## 功能

- 服务项目查询（精剪造型 / 洗剪吹 / 儿童理发 / 烫染护理）
- 理发师查询
- 可预约时间段查询（按日期 + 理发师 + 服务，自动过滤已占用时段）
- 预约创建（含幂等、时间冲突校验、输入校验）
- 按手机号查询预约
- 取消预约（取消后释放时间段）

## 关键业务规则

- **同一理发师时间冲突**：同一理发师在同一时间段重叠时拒绝（HTTP 409）。
- **同一顾客时间冲突**：同一手机号在不同理发师处时间重叠时同样拒绝（HTTP 409）。
- **重复提交幂等**：相同 `requestId`（或 `Idempotency-Key` 请求头）重复提交时返回同一预约，不重复创建。
- **取消后释放时间段**：取消的预约不再占用时间，可被再次预约。
- **输入校验**：姓名、手机号（`1[3-9]` 开头的 11 位）、服务/理发师是否存在、日期范围（今天起 60 天内）、
  时间必须在 09:00–18:00 营业时间内且落在 30 分钟时间格上，过去时间不可预约。

## 目录结构

```
src/main/java/com/example/hair/   主程序源码
src/test/java/com/example/hair/   主流程测试源码（无第三方依赖）
web/index.html                    前端页面
run.ps1 / run.bat                 Windows 下编译并启动
test.ps1                          编译并运行测试
```

## 环境要求

- JDK 11（`javac` 与 `java` 均在 PATH 中）

## 运行

Windows PowerShell：

```powershell
.\run.ps1            # 默认端口 8080
.\run.ps1 9090       # 指定端口
```

Windows CMD：

```bat
run.bat
```

或手动编译运行：

```bash
javac -encoding UTF-8 -d build/classes $(find src/main/java -name '*.java')
java -cp build/classes com.example.hair.HairAppointmentApplication 8080
```

启动后访问：<http://localhost:8080>（前端页面）与 <http://localhost:8080/health>（健康检查）。

## 测试

```powershell
.\test.ps1
```

等价的手动命令：

```bash
mkdir -p build/test-classes
javac -encoding UTF-8 -d build/test-classes \
  $(find src/main/java src/test/java -name '*.java')
java -cp build/test-classes com.example.hair.service.AppointmentServiceMainTest
```

测试覆盖：成功预约、重复 `requestId` 幂等、同一理发师时间冲突、同一顾客时间冲突、
取消后释放时间段并可再次预约、输入校验。

## API 说明

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/services` | 服务项目列表 |
| GET | `/api/stylists` | 理发师列表 |
| GET | `/api/slots?date=YYYY-MM-DD&stylistId=1&serviceId=1` | 可预约时间段 |
| POST | `/api/appointments` | 创建预约（`requestId`/`Idempotency-Key` 保证幂等） |
| GET | `/api/appointments?phone=13800000001` | 按手机号查询 |
| POST | `/api/appointments/{id}/cancel` | 取消预约 |
| GET | `/api/appointments/{id}` | 按 id 查询预约 |
| GET | `/health` | 健康检查 |

创建预约请求示例：

```json
{
  "requestId": "r-001",
  "customerName": "张三",
  "phone": "13800000001",
  "serviceId": 1,
  "stylistId": 1,
  "date": "2027-01-05",
  "startTime": "10:00"
}
```

错误响应统一为 `{"error": "错误信息"}`，状态码含义：400 参数错误、404 资源不存在、409 冲突。

## 设计说明

- `AppointmentService` 是核心领域服务，使用 `ConcurrentHashMap` + `ReentrantLock` 保证并发下
  的预约原子性；生产环境可将其内存存储替换为 MySQL 仓库，保持相同的校验与事务边界。
- `HttpRouter` 基于 JDK 内置 HTTP 服务器路由请求，`JsonUtil` 提供轻量 JSON 解析与序列化，
  全程无第三方依赖。
