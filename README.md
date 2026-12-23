# 校易帮桌面版

校园闲置流转与代取协同系统。最终版本是 **Swing 桌面客户端 + 本地 MySQL 8**，不使用 B/S、不启动 Web 服务、不监听网络端口，也不调用互联网 API。

## 一键运行

1. 确认本机 MySQL 8 服务已启动，且已执行 `database/00_create_database.sql` 创建 `xiaoyibang` 库并授权。
2. 双击根目录的 `启动校易帮.bat`，或在终端执行：

   ```powershell
   javaw -jar "dist\校易帮-桌面版-1.0.0.jar"
   ```

3. 首次运行自动建表并写入演示数据。数据库连接默认是本机 `127.0.0.1:3306/xiaoyibang`，可用 `xiaoyibang.properties` 或环境变量 `XIAOYIBANG_DB_URL`、`XIAOYIBANG_DB_USER`、`XIAOYIBANG_DB_PASSWORD` 覆盖。

## 演示账号

| 角色 | 账号 | 密码 | 说明 |
|---|---|---|---|
| 普通学生 | `20250001` | `User@123` | 张三，含发布与担保流水 |
| 普通学生 | `20250002` | `User@123` | 李四 |
| 普通学生 | `20250003` | `User@123` | 王五 |
| 管理员 | `admin` | `Admin@123` | 看板、用户、审核、仲裁、日志 |

密码使用 PBKDF2-HMAC-SHA256 加盐存储。注册新用户赠送 200 元本地虚拟体验金，仅用于担保记账演示，不涉及真实支付。

## 已实现功能

- 用户端：注册登录、资料维护与消费仪表盘、闲置发布（本地图片 + 文字）、筛选浏览、担保下单、确认收货、取消、任务发布、防重复接单、取件/送达状态推进、确认完成、取消、留言沟通、投诉、钱包三态流水、信任分流水。
- 管理端：实时统计看板、用户启用/禁用、信任流水查看、违规闲置下架、违规待接任务下架并退款、投诉仲裁、资金/信任/审计日志查询。
- 核心规则：任务 `version` 乐观锁接单；`balance`、`frozen` 与“冻结额合计=托管池”；放款/退款条件互斥且唯一键幂等；信任分初始 60，按时履约 +2、及时确认 +1、已接单后取消 -5、有效投诉 -10，低于 40 服务层限制发布。

## 工程结构

```text
src/main/java/com/xiaoyibang/
  App.java              Swing 启动入口
  config/               数据库配置、建表初始化、演示数据
  ui/                   登录与用户端/管理端 Swing 面板
  service/              Auth、Item、Task、Wallet、Trust、Complaint、Admin 等业务层
  dao/                  JDBC 连接、事务与各表 DAO
  entity/ domain/       实体、状态与枚举
  common/               业务异常、金额校验、PBKDF2
src/main/resources/sql/schema.sql
src/test/java/           JUnit 单元与真实 MySQL 集成测试
database/               建库授权、建表脚本、Navicat Premium 导出的结构与数据备份
dist/                   可运行 fat jar
docs/                   报告、类设计、数据库设计、测试报告、PPT、演示视频
```

## 构建与测试

本机已验证环境为 Maven 3.9.11、JDK 11+（源码按 Java 11 兼容级别编译、可在更高 JDK 运行）、MySQL 8.0.46。执行 `mvn test` 会连接真实 MySQL 8，共 10 个测试。

## Navicat Premium

本机 Navicat Premium 已新建连接 **校易帮 MySQL8**（`127.0.0.1:3306`，用户 `campus`），打开 `xiaoyibang` 可看到 10 张业务表。`database/xiaoyibang_navicat_backup.sql` 是 Navicat“转储 SQL 文件 → 结构和数据”实际导出的备份，文件头 Source Server 为“校易帮 MySQL8”、Source Database 为 `xiaoyibang`。

## IntelliJ IDEA

工程已作为 Maven 项目在 IntelliJ IDEA 中打开，模块名为 `OS [xiaoyibang-desktop]`，源代码、测试、资源、发布包和文档均已建立索引。IDEA 的 **Database** 工具窗口中已配置并测试连接 **校易帮 MySQL8 (IDEA)**：`127.0.0.1:3306 / xiaoyibang`，用户 `campus`，MySQL Connector/J 9.7.0；驱动测试显示 MySQL 8.0.46、Ping 30 ms。同步后的连接树显示 `xiaoyibang → 表 10`，展开可见 `audit_log、complaint、delegate_task、item、message、purchase_order、trust_log、user、wallet、wallet_log`。较旧的本机 IDEA 授权对数据编辑网格有 Ultimate 订阅提示，因此行级数据核对与备份由 Navicat Premium 完成，但 IDEA 项目索引、数据源连接和数据库结构同步均已生效。

## 品牌与消费仪表盘

- 登录页、侧栏和窗口图标使用“校易帮”黄色形象 Logo，并裁切为透明圆角矩形。`src/main/resources/brand/` 保存多尺寸 PNG 与 `xiaoyibang.ico`，`dist/xiaoyibang.ico` 可直接用于 Windows 快捷方式或后续打包。
- 登录后的侧栏左上品牌区整块可点击、无可见按钮边框，点击后调用系统默认浏览器打开 `https://cnsendyun.com/`；应用自身仍仅在本机运行，只在该显式点击时调用浏览器。
- 个人资料右侧的消费仪表盘根据当前用户 `wallet_log` 实时统计近30天支出、退款与净消费，绘制近7天消费趋势、闲置购物/任务赏金构成以及最近消费记录。
- 界面主题为黄橙绿搭配：奶油黄背景与金黄色模块占主体，橙色用于价格和重点提示，橄榄绿/草绿用于侧栏、成长状态与完成反馈。

## 本地运行与费用说明

运行链路只有本机 JVM、Swing 事件线程、JDBC 与本机 MySQL 8。未集成 Maven 之外的网络服务，未调用 DeepSeek 或其他在线模型/支付/邮件 API。本次开发过程没有可登记的在线 API key 消耗，费用为 0 元；Navicat Premium 使用本机已有授权，不新增采购或订阅。
