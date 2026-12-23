from __future__ import annotations

from pathlib import Path
from typing import Iterable
import math
import time

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_ALIGN_VERTICAL, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt, RGBColor
from pptx import Presentation
from pptx.dml.color import RGBColor as PptColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import PP_ALIGN, MSO_ANCHOR
from pptx.util import Inches as PIn, Pt as PPt

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"
SHOTS = DOCS / "screenshots"
DOCS.mkdir(exist_ok=True)

TEAL = "0F766E"
DARK = "102A33"
SLATE = "475569"
AMBER = "D97706"
RED = "B91C1C"
LIGHT = "EAF7F5"
BORDER = "D9E2E8"


def rgb(hex_color: str) -> RGBColor:
    return RGBColor.from_string(hex_color)


def set_cell_shading(cell, fill: str):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:fill"), fill)
    tc_pr.append(shd)


def set_cell_text_color(cell, color: str):
    for p in cell.paragraphs:
        for r in p.runs:
            r.font.color.rgb = rgb(color)


def setup_document(title: str, subtitle: str) -> Document:
    doc = Document()
    sec = doc.sections[0]
    sec.top_margin = Inches(0.8)
    sec.bottom_margin = Inches(0.75)
    sec.left_margin = Inches(0.85)
    sec.right_margin = Inches(0.8)
    styles = doc.styles
    normal = styles["Normal"]
    normal.font.name = "Microsoft YaHei"
    normal._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")
    normal.font.size = Pt(10.5)
    normal.paragraph_format.space_after = Pt(5)
    normal.paragraph_format.line_spacing = 1.25
    for name, size, before, after in [("Title", 26, 0, 12), ("Heading 1", 16, 14, 7), ("Heading 2", 13, 10, 5), ("Heading 3", 11, 8, 4)]:
        st = styles[name]
        st.font.name = "Microsoft YaHei"
        st._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")
        st.font.size = Pt(size)
        st.font.bold = True
        st.font.color.rgb = rgb(DARK if name == "Title" else "000000")
        st.paragraph_format.space_before = Pt(before)
        st.paragraph_format.space_after = Pt(after)
    # Cover
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(95)
    r = p.add_run("校易帮")
    r.bold = True
    r.font.name = "Microsoft YaHei"
    r._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")
    r.font.size = Pt(34)
    r.font.color.rgb = rgb(TEAL)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run(title)
    r.bold = True
    r.font.size = Pt(24)
    r.font.color.rgb = rgb(DARK)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run(subtitle)
    r.font.size = Pt(14)
    r.font.color.rgb = rgb(SLATE)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(50)
    r = p.add_run("面向对象程序设计（Java）课程设计\n软件学院 · 计科2501 · 5人小组\n2026 年 12 月")
    r.font.size = Pt(12)
    r.font.color.rgb = rgb(SLATE)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(46)
    r = p.add_run("单机桌面应用  ·  Swing + MySQL 8  ·  本机运行")
    r.font.size = Pt(11)
    r.bold = True
    r.font.color.rgb = rgb(TEAL)
    doc.add_page_break()
    return doc


def add_heading(doc: Document, text: str, level: int = 1):
    return doc.add_heading(text, level=level)


def add_p(doc: Document, text: str, bold_lead: str | None = None):
    p = doc.add_paragraph()
    if bold_lead and text.startswith(bold_lead):
        r = p.add_run(bold_lead)
        r.bold = True
        p.add_run(text[len(bold_lead):])
    else:
        p.add_run(text)
    return p


def add_bullets(doc: Document, items: Iterable[str]):
    for item in items:
        p = doc.add_paragraph(style="List Bullet")
        p.add_run(item)


def add_table(doc: Document, headers: list[str], rows: list[list[str]], widths: list[float] | None = None, font_size=9):
    table = doc.add_table(rows=1, cols=len(headers))
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = widths is None
    tbl_pr = table._tbl.tblPr
    borders = OxmlElement("w:tblBorders")
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        el = OxmlElement(f"w:{edge}")
        el.set(qn("w:val"), "single")
        el.set(qn("w:sz"), "4")
        el.set(qn("w:color"), BORDER)
        borders.append(el)
    tbl_pr.append(borders)
    hdr = table.rows[0].cells
    for i, h in enumerate(headers):
        hdr[i].text = h
        set_cell_shading(hdr[i], DARK)
        set_cell_text_color(hdr[i], "FFFFFF")
        hdr[i].vertical_alignment = WD_ALIGN_VERTICAL.CENTER
    tr_pr = table.rows[0]._tr.get_or_add_trPr()
    th = OxmlElement("w:tblHeader")
    th.set(qn("w:val"), "true")
    tr_pr.append(th)
    for ri, row in enumerate(rows):
        cells = table.add_row().cells
        for i, value in enumerate(row):
            cells[i].text = str(value)
            cells[i].vertical_alignment = WD_ALIGN_VERTICAL.CENTER
            if ri % 2 == 1:
                set_cell_shading(cells[i], "F4F8F8")
    for row in table.rows:
        for i, cell in enumerate(row.cells):
            if widths:
                cell.width = Inches(widths[i])
            for p in cell.paragraphs:
                p.paragraph_format.space_after = Pt(1)
                for r in p.runs:
                    r.font.size = Pt(font_size)
                    r.font.name = "Microsoft YaHei"
                    r._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")
    doc.add_paragraph().paragraph_format.space_after = Pt(2)
    return table


def add_shot(doc: Document, path: Path, caption: str, width=6.35):
    if path.exists():
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.add_run().add_picture(str(path), width=Inches(width))
        c = doc.add_paragraph(caption)
        c.alignment = WD_ALIGN_PARAGRAPH.CENTER
        for r in c.runs:
            r.font.size = Pt(9)
            r.font.color.rgb = rgb(SLATE)


def class_doc():
    doc = setup_document("类设计文档", "分层职责、核心类与业务状态对象说明")
    add_heading(doc, "1 设计原则")
    add_p(doc, "系统采用 UI → Service → DAO → MySQL 的单机四层结构。UI 只收集输入与展示结果；Service 负责权限、校验、状态机和事务；DAO 只使用 Service 传入的 JDBC Connection；数据库负责唯一键、外键、检查约束与原子条件更新。")
    add_heading(doc, "2 分层与主要类")
    add_table(doc, ["层次", "主要类", "职责"], [
        ["启动装配", "App、AppContext、DatabaseConfig、SchemaInitializer", "读取本机配置、初始化连接与各 Service，启动 Swing 登录窗口"],
        ["界面层", "LoginFrame、MainFrame、AppIcons、DashboardPanel、MarketPanel、TaskHallPanel、MyCenterPanel、WalletPanel、TrustPanel、ProfilePanel、ConsumptionDashboard", "登录注册、圆角品牌与窗口图标、侧栏官网入口、浏览发布、订单/任务、钱包与信用、个人资料和消费仪表盘"],
        ["管理界面", "AdminDashboardPanel、AdminUsersPanel、AdminModerationPanel、AdminArbitrationPanel、AdminLogsPanel", "统计看板、用户禁用、内容下架、投诉仲裁、日志查询"],
        ["业务层", "AuthService、ItemService、TaskService、MessageService、ComplaintService、AdminService", "学号登录、发布限制、担保记账、状态推进、权限拦截、审计"],
        ["账本协作", "EscrowLedger、WalletService、TrustService", "冻结、退款、放款最小原子操作；托管池与信任流水查询"],
        ["数据访问", "Database、Jdbc、UserDao、ItemDao、OrderDao、TaskDao、WalletDao、TrustDao、MessageDao、ComplaintDao、AuditDao、StatsDao", "预编译 SQL、结果映射、条件更新、事务提交回滚"],
        ["领域对象", "User、Item、PurchaseOrder、DelegateTask、Wallet、WalletLog、TrustLog、Message、Complaint、AuditLog", "承载数据库记录与页面展示数据"],
        ["枚举/工具", "TaskStatus、ItemStatus、OrderStatus、EscrowStatus、Role、PasswordHasher、Money", "类型安全状态、合法迁移、PBKDF2、金额两位小数校验"],
    ], [0.9, 2.05, 3.35], 8.5)

    add_heading(doc, "3 核心业务类方法")
    add_table(doc, ["类与方法", "输入/返回", "关键约束"], [
        ["AuthService.register", "学号、姓名、校区、宿舍、密码/User", "学号格式与唯一、密码至少8位、PBKDF2加盐、创建钱包和体验金流水"],
        ["AuthService.login", "学号、密码/User", "校验哈希；禁用账号拒绝登录"],
        ["ItemService.publish", "标题、描述、价格、分类、校区、图片/任务ID", "启用且信任分≥40；图片≤3MB；价格>0"],
        ["ItemService.buy", "买家、物品ID/订单ID", "同一事务：锁物品→改交易中→建订单→冻结买家余额→写流水"],
        ["ItemService.confirmReceipt", "买家、订单ID/void", "仅买家；订单托管中；放款、物品售出、双方计分同一事务"],
        ["ItemService.cancelOrder", "参与方、订单ID、原因/void", "全额退款、重新上架、取消方扣5分"],
        ["TaskService.publish", "任务信息与赏金/任务ID", "信任分≥40；赏金>0时发布即冻结"],
        ["TaskService.accept", "接单人、任务ID、expectedVersion/void", "UPDATE 同时匹配 status=0、version；影响行数必须为1"],
        ["TaskService.markPicked / markDelivered", "接单人、任务ID、版本/void", "仅对应接单人按 已接单→已取件→已送达 推进"],
        ["TaskService.confirm", "发布者、任务ID/void", "仅已送达可确认；放款或零赏金完成；双方计分"],
        ["TaskService.cancel", "参与方、任务ID、原因/void", "退冻结款；已接单后取消方扣5分"],
        ["EscrowLedger.freeze / refund / release", "Connection、用户、金额、业务类型与ID/void", "校验余额或冻结额；条件更新；写流水；全部处于外层事务"],
        ["AdminService.arbitrate", "管理员、投诉ID、REFUND/RELEASE/NONE、有效标志、说明/void", "先鉴权；仅待处理可裁定；担保与信任、审计原子提交"],
    ], [1.75, 1.55, 3.0], 8.5)
    add_heading(doc, "4 状态与不变量")
    add_bullets(doc, [
        "TaskStatus：WAITING→ACCEPTED→PICKED_UP→DELIVERED→COMPLETED；任一未结束态在规则允许时转 CANCELLED，不允许回退或越级。",
        "ItemStatus：ON_SALE→LOCKED→SOLD；交易取消时 LOCKED→ON_SALE；管理员可直接 ON_SALE→OFF_SHELF，违规争议退款后 LOCKED→OFF_SHELF。",
        "EscrowStatus：NONE/FROZEN→RELEASED 或 REFUNDED；只有 FROZEN 能放款或退款，二者条件更新互斥。",
        "资金不变量：balance≥0、frozen≥0；任一时刻系统托管池=SUM(wallet.frozen)=所有仍冻结担保款；每次变动都有 wallet_log，唯一键 (user_id,biz_type,biz_id) 防重。",
        "信用不变量：每次计分写 trust_log；唯一键 (user_id,biz_type,biz_id) 防重复；分值限定在 0～100；发布入口统一检查 <40。",
    ])
    add_heading(doc, "5 异常处理")
    add_p(doc, "BusinessException 表达可直接展示的余额不足、状态冲突、重复操作与权限外行为；DataAccessException 包装 JDBC 根因；事务中任何运行时异常都会 rollback，确保订单、钱包、流水和信任分不会半成功。")
    doc.save(DOCS / "校易帮_类设计文档.docx")


def database_doc():
    doc = setup_document("数据库设计文档", "MySQL 8 数据库 xiaoyibang · 10 张业务表 · Navicat Premium 管理")
    add_heading(doc, "1 数据库环境")
    add_p(doc, "数据库为独立 xiaoyibang，字符集 utf8mb4、排序规则 utf8mb4_0900_ai_ci，存储引擎 InnoDB。应用通过 Connector/J 8.0.33 访问 127.0.0.1:3306；Navicat Premium 新建连接“校易帮 MySQL8”用于表数据核对与 SQL 备份。")
    add_heading(doc, "2 逻辑关系")
    add_p(doc, "user 1∶1 wallet，user 1∶N item/发布任务/接取任务/钱包流水/信任流水；item 1∶N purchase_order；purchase_order 与 delegate_task 通过 biz_type+biz_id 关联 message 和 complaint（投诉限定为这两类担保业务）；audit_log 记录管理员行为。")
    add_heading(doc, "3 表结构")
    tables = [
        ["user", "id BIGINT PK；student_no 唯一；password_hash；name；campus；dorm_building；trust_score 默认60；role；enabled；created_at/updated_at", "角色与启用状态索引；PBKDF2 哈希不存明文"],
        ["item", "id PK；seller_id FK→user；title；description；price DECIMAL(12,2)；category；campus；image_name；image_data MEDIUMBLOB；status；version；时间", "CHECK price>0；按状态/校区/分类与卖家索引"],
        ["purchase_order", "id PK；order_no 唯一；item_id FK；buyer_id/seller_id FK；amount；status；escrow_status；pay_version；cancel_reason；paid_at/settled_at", "CHECK amount>0；买家/卖家/物品索引"],
        ["delegate_task", "id PK；task_no 唯一；publisher_id FK；runner_id FK可空；标题/描述/取送地点/校区/分类；reward；status；version；escrow_status；pay_version；deadline/各状态时间", "CHECK reward≥0；大厅索引(status,campus,category,created_at)"],
        ["wallet", "user_id PK,FK；balance DECIMAL(14,2)；frozen DECIMAL(14,2)；version；updated_at", "CHECK balance≥0 AND frozen≥0；冻结合计为托管池"],
        ["wallet_log", "id PK；user_id FK；biz_type；biz_id；balance_change；frozen_change；balance_after；frozen_after；remark；created_at", "UNIQUE(user_id,biz_type,biz_id) 幂等；用户流水索引"],
        ["trust_log", "id PK；user_id FK；delta；score_after；reason；biz_type；biz_id；created_at", "UNIQUE(user_id,biz_type,biz_id) 防止同一业务重复计分"],
        ["message", "id PK；biz_type；biz_id；sender_id FK；content；created_at", "按业务类型+业务ID+ID查询；仅订单/任务参与方可读写"],
        ["complaint", "id PK；complainant_id/target_user_id FK；biz_type；biz_id；reason；evidence；status；decision；valid；handle_note；handled_by/handled_at", "待处理与参与方索引；管理员裁定写入结果"],
        ["audit_log", "id PK；operator_id FK；action；target_type；target_id；detail；created_at", "管理员下架、启用禁用、仲裁等操作留痕"],
    ]
    add_table(doc, ["表", "主要字段", "约束与索引"], tables, [1.15, 3.25, 1.9], 8.2)
    add_heading(doc, "4 事务与并发设计")
    add_bullets(doc, [
        "Database.tx 统一设置 autoCommit=false；正常提交，任何异常 rollback。DAO 不自行提交。",
        "接单：TaskDao.tryAccept 使用 UPDATE delegate_task SET runner_id=?, status=1, version=version+1, accepted_at=NOW() WHERE id=? AND status=0 AND version=? AND publisher_id<>?；影响行数≠1 抛业务异常。",
        "冻结：WalletDao.freeze 条件为 user_id、version、balance≥amount；冻结额与可用额同时变化并写一条 wallet_log。",
        "放款：先条件更新订单/任务 escrow_status 与 pay_version，再在事务内减少付款方 frozen、增加收款方 balance，分别写 OUT/IN 流水。退款走另一条件分支。",
        "钱包与订单先做 SELECT … FOR UPDATE，随后用 version/pay_version 条件更新；即使两个请求同时到达，唯一键或影响行数也会阻止重复结算。",
    ])
    add_heading(doc, "5 Navicat 与 IDEA 使用记录")
    add_p(doc, "在 Navicat Premium 中新建并连通“校易帮 MySQL8”，打开 xiaoyibang 后底部状态显示“10 表”，表数据页实际查看了 wallet_log@xiaoyibang 的 12 条冻结、放款与退款流水。最终备份 database/xiaoyibang_navicat_backup.sql 由 Navicat 菜单“转储 SQL 文件→结构和数据”导出，文件头 Source Server Version=80046、Source Database=xiaoyibang，含 10 个 CREATE TABLE 与数据 INSERT。")
    add_p(doc, "IntelliJ IDEA 中已把 OS 作为 Maven 项目打开并完成索引；Database 配置“校易帮 MySQL8 (IDEA)”并测试成功，MySQL 8.0.46、Ping 30 ms，同步树显示 xiaoyibang 的10张表。旧授权数据网格需付费，因此行数据查看和备份由 Navicat 完成，二者连接同一库。")
    doc.save(DOCS / "校易帮_数据库设计文档.docx")


def test_doc():
    doc = setup_document("测试报告", "JUnit 5 + 真实 MySQL 8.0.46 集成测试")
    add_heading(doc, "1 测试结论")
    add_p(doc, "测试命令 mvn test 于 2026-12-23 执行成功：共 10 个测试，失败 0、错误 0、跳过 0，总耗时约 6 秒。集成测试连接独立 xiaoyibang 库，覆盖真实 SQL、事务、并发与权限，不使用内存替代数据库。")
    add_table(doc, ["测试类", "数量", "结果", "覆盖范围"], [
        ["PasswordHasherTest", "1", "通过", "PBKDF2 随机盐、正确密码验证、错误密码与坏哈希拒绝"],
        ["TaskStatusTest", "1", "通过", "任务相邻状态迁移、越级/回退/终态拒绝"],
        ["CampusLifecycleTest", "8", "通过", "注册登录、担保生命周期、发布限制、并发接单、取消退款、角色权限、仲裁、内容审核"],
    ], [1.75, 0.6, 0.65, 3.3])
    add_heading(doc, "2 核心测试用例")
    cases = [
        ["T01", "注册登录与钱包", "注册新学号；登录；再以错误密码登录", "初始信任60、余额200、WELCOME_BONUS流水；错误密码拒绝", "通过"],
        ["T02", "担保放款与幂等", "买家购买50元教材并确认收货；重复确认", "买家150/0、卖家250/0；订单COMPLETED/RELEASED、物品SOLD；重复操作失败且余额不变", "通过"],
        ["T03", "取消退款", "购买30元耳机后买家取消；重复取消", "买家余额恢复150、冻结0；订单CANCELLED/REFUNDED；物品重新在售；买家扣5分", "通过"],
        ["T04", "余额不足回滚", "买家尝试购买300元物品", "余额不足异常；物品仍在售；无订单；买家余额与冻结不变", "通过"],
        ["T05", "低信任分限制", "将测试用户信任分置39后发布闲置和任务", "两类发布均被 Service 层拒绝", "通过"],
        ["T06", "并发防重复接单", "两名接单人用同一version在CountDownLatch下同时抢单", "仅1个成功、1个业务异常；任务runner为赢家且version=1", "通过"],
        ["T07", "任务状态机与放款", "赢家越级标记送达；按已取件→已送达推进；发布者确认", "越级失败；顺序推进成功；托管20元放给接单人；双方+2/+1；重复确认失败", "通过"],
        ["T08", "取消任务退款", "接单后发布者取消15元任务", "赏金全额退回、冻结0、任务CANCELLED/REFUNDED、发布者55分；重复取消失败", "通过"],
        ["T09", "权限与禁用", "普通用户调用管理接口；管理员禁用该用户后尝试登录和发布", "普通用户SecurityException；禁用后登录和发布被拒绝；审计日志≥2", "通过"],
        ["T10", "投诉仲裁退款", "40元订单买家投诉；管理员裁REFUND且有效", "买家200/0、订单取消退款、物品下架、卖家50分；重复仲裁失败", "通过"],
        ["T11", "投诉仲裁放款", "25元订单卖家投诉；管理员裁RELEASE且有效", "卖家225、买家175/0、订单完成放款、物品售出、买家50分；重复仲裁失败", "通过"],
        ["T12", "内容审核", "下架在售物品；下架18元待接任务；重复操作", "物品OFF_SHELF；任务退款后CANCELLED/REFUNDED；重复下架失败；审计存在", "通过"],
    ]
    add_table(doc, ["编号", "场景", "步骤", "预期/实际", "结果"], cases, [0.45, 1.05, 1.55, 2.95, 0.45], 8.0)
    add_heading(doc, "3 界面与数据走查")
    add_bullets(doc, [
        "Swing 登录页→学生工作台→闲置集市→个人资料均在本机实际打开并截图；新圆角品牌标识、消费趋势图、消费构成与最近记录显示完整。点击侧栏品牌区已实际唤起 Edge 并打开校易帮官网。",
        "演示库完成一笔32元闲置交易和一笔10元代取任务；另保留一笔45元托管争议订单、三条留言和一条待仲裁投诉用于展示管理端。",
        "Navicat Premium 新连接打开 xiaoyibang，底部显示10表；wallet_log 数据页显示12条流水，覆盖注册赠送、冻结、放款、退款类型。",
    ])
    add_heading(doc, "4 残余风险")
    add_p(doc, "系统定位为单机课程设计：虚拟余额无真实充值或第三方支付；Swing 事件线程直接调用本地服务，适合单机低并发演示；跨机器协同、网络攻击防护与真实资金清算不在范围。测试数据随后已清理，最终交付库仅保留首次启动生成的演示数据。")
    doc.save(DOCS / "校易帮_测试报告.docx")


def course_report():
    doc = setup_document("课程设计报告", "校园闲置流转与代取协同系统 · 定题说明与项目总结")
    add_heading(doc, "摘要")
    add_p(doc, "校易帮面向校园内的闲置物品流转与顺路代取。系统以学号实名账号和信任分为信用底座，将闲置交易、代取任务、担保记账、投诉仲裁与日志审计放入同一套 Java 单机桌面应用。实现采用 Swing 与本地 MySQL 8，不依赖 Web 服务器或互联网服务。核心亮点是数据库乐观锁防重复接单，以及用可用余额、冻结余额和汇总托管池表达的担保状态机。")
    add_p(doc, "关键词：校易帮；Swing；MySQL 8；JDBC；乐观锁；担保交易；信任分")
    add_heading(doc, "1 定题说明")
    add_p(doc, "课程考查面向对象程序设计、GUI 编程、数据库访问与分层设计。若引入前后端分离、令牌、邮件和在线支付，复杂度会转向网络与运维，偏离单机课程目标。因此最终选题明确为 Java 单机桌面应用：客户端直接通过 JDBC 连接本机 MySQL，多角色协同通过退出切换账号在同一数据库上完成。")
    add_bullets(doc, ["不采用 B/S，不运行 Spring Boot、Web 容器、浏览器或网络端口。", "数据库使用 MySQL 8；Navicat Premium 作为开发期管理与备份工具，不是运行时依赖。", "不接入微信/支付宝、DeepSeek 或其他在线 API；全过程费用登记为 0 元。"])
    add_heading(doc, "2 需求与范围")
    add_table(doc, ["角色", "功能范围"], [
        ["普通学生", "注册/登录、资料与消费仪表盘、闲置图文发布与筛选、担保购买、确认/取消、任务发布与接单、取件/送达推进、确认完成/取消、留言、投诉、钱包流水、信任分流水"],
        ["管理员", "统计看板、用户启用/禁用、信任流水查看、违规闲置下架、待接违规任务下架退款、投诉仲裁（退款/放款/不调整担保与信用）、三类日志查询"],
        ["明确不做", "网络通信、多机协同、真实支付、微信登录、邮箱验证、视频上传、Spring Boot/Web、互联网 AI API"],
    ], [1.2, 5.1])
    add_heading(doc, "3 架构与技术栈")
    add_p(doc, "开发语言 Java（源码兼容级别 11，可在 17/21 等更高版本运行），界面 Swing，数据库 MySQL 8，JDBC 使用 Connector/J 8.0.33，构建 Maven，管理与备份 Navicat Premium。采用 UI→Service→DAO→MySQL 四层：界面不写 SQL，业务服务控制事务，DAO 只执行预编译 SQL 与映射。")
    add_heading(doc, "4 核心机制")
    add_heading(doc, "4.1 防重复接单", 2)
    add_p(doc, "delegate_task 同时保存 status 与 version。接单 UPDATE 匹配 task_id、status=0、version=expected 且非发布者本人，影响行数必须为1。InnoDB 行锁与乐观版本共同工作：并发时第二个事务更新影响0行，Service 抛业务异常，界面提示已被其他同学接单。")
    add_heading(doc, "4.2 担保三本账与互斥结算", 2)
    add_p(doc, "用户钱包维护 balance 可用余额与 frozen 冻结余额；系统托管池是全体用户 frozen 的实时合计。付款把 balance 转入 frozen；确认完成把付款方 frozen 减少、收款方 balance 增加；退款把付款方 frozen 还原为 balance。每次变动写 wallet_log，唯一键防同业务重复记账；order/task 的 escrow_status 与 pay_version 条件更新使放款和退款互斥且最多成功一次。")
    add_table(doc, ["动作", "付款方可用", "付款方冻结", "收款方可用", "业务条件"], [
        ["冻结", "−金额", "+金额", "不变", "订单/任务未冻结；可用足够"],
        ["放款", "不变", "−金额", "+金额", "仅冻结中；放款条件更新成功"],
        ["退款", "+金额", "−金额", "不变", "仅冻结中；退款条件更新成功"],
    ], [0.9, 1.0, 1.0, 1.0, 2.4])
    add_heading(doc, "4.3 信任分", 2)
    add_p(doc, "新用户60分，范围0～100。正常完成交易或任务：履约方按时完成+2，确认方及时确认+1；取消订单或在任务已接单后取消，取消方−5；管理员认定有效投诉，被投诉人−10。所有变化写 trust_log，低于40时 ItemService 与 TaskService 的发布入口均拒绝。")
    add_heading(doc, "5 界面与演示数据")
    add_shot(doc, SHOTS / "01-login.jpg", "图1 登录注册页：左侧品牌说明，右侧登录与演示账号快捷填入")
    add_shot(doc, SHOTS / "02-dashboard.jpg", "图2 学生工作台：钱包、冻结、信任分、待办与大厅概要")
    add_shot(doc, SHOTS / "03-market.jpg", "图3 闲置集市：筛选表格、数据库图片预览与担保购买入口")
    add_shot(doc, SHOTS / "04-profile-dashboard.jpg", "图4 个人资料：圆角品牌标识与实时消费仪表盘")
    add_heading(doc, "6 数据库与 Navicat")
    add_p(doc, "数据库独立为 xiaoyibang，含 user、item、purchase_order、delegate_task、wallet、wallet_log、trust_log、message、complaint、audit_log 共10表。Navicat Premium 已新建本机连接“校易帮 MySQL8”，使用项目账号 campus 连通 MySQL 8.0.46；实际打开 wallet_log 的12条流水，并导出 database/xiaoyibang_navicat_backup.sql。备份文件头显示的源服务器版本为80046，源数据库为 xiaoyibang。IntelliJ IDEA 也已作为 Maven 项目打开并完成索引，Database 工具窗口中的“校易帮 MySQL8 (IDEA)”测试连接成功，同步树显示 xiaoyibang 的10张表。")
    add_heading(doc, "7 测试与结果")
    add_p(doc, "JUnit 5 共10个测试全部通过，其中8个真实 MySQL 集成场景覆盖并发抢单、任务状态、担保放款/退款互斥、重复结算、余额不足回滚、低信任分、角色越权、用户禁用、投诉仲裁退款与放款、违规内容下架。真实 Navicat 数据页与 Swing 界面亦完成人工走查，详见《校易帮_测试报告》。")
    add_heading(doc, "8 团队分工与进度")
    add_table(doc, ["角色", "职责与产出"], [
        ["组长兼业务层", "需求边界、Service 分层、担保/信任/状态机整合、联调与答辩"],
        ["数据库", "xiaoyibang 建库建表、约束索引、DAO/JDBC、Navicat 核对与备份"],
        ["用户端界面", "Swing 登录、工作台、集市、任务、个人中心与钱包信用面板"],
        ["管理端界面", "看板、用户管理、内容审核、投诉仲裁、日志查询"],
        ["测试与交付", "JUnit 测试、类/库文档、报告、PPT、视频与 jar 打包"],
    ], [1.5, 4.8])
    add_p(doc, "项目按准备与数据库设计→业务层→用户端→管理端→联调→打包→测试→文档答辩的14天任务分解推进；最终在 OS 目录集中交付源码、发布包、数据库备份与全部过程文档。")
    add_heading(doc, "9 总结")
    add_p(doc, "系统完成了从账号、发布、交易/接单到担保清算、信任评价和行政仲裁的完整闭环。实现重点放在对象职责、事务边界、并发正确性与可验证数据不变量，而非网络架构。后续若扩展为联网平台，可保持 Service/DAO 业务规则不变，再独立增加服务端接口与客户端通信层。")
    doc.save(DOCS / "校易帮_课程设计报告.docx")


def ppt_generation():
    prs = Presentation()
    prs.slide_width = PIn(13.333)
    prs.slide_height = PIn(7.5)
    blank = prs.slide_layouts[6]
    W, H = prs.slide_width, prs.slide_height

    def fill(shape, color):
        shape.fill.solid()
        shape.fill.fore_color.rgb = PptColor.from_string(color)

    def textbox(slide, x, y, w, h, text, size=22, color="0F172A", bold=False, align=PP_ALIGN.LEFT):
        box = slide.shapes.add_textbox(PIn(x), PIn(y), PIn(w), PIn(h))
        tf = box.text_frame
        tf.clear()
        tf.word_wrap = True
        tf.margin_left = tf.margin_right = PIn(0.04)
        for i, line in enumerate(text.split("\n")):
            p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
            p.alignment = align
            run = p.add_run()
            run.text = line
            run.font.name = "Microsoft YaHei"
            run.font.size = PPt(size)
            run.font.bold = bold
            run.font.color.rgb = PptColor.from_string(color)
        return box

    def bg(slide, color="F6F8FB"):
        b = slide.shapes.add_shape(MSO_SHAPE.RECTANGLE, 0, 0, W, H)
        fill(b, color)
        b.line.fill.background()
        slide.shapes._spTree.remove(b._element)
        slide.shapes._spTree.insert(2, b._element)

    def title(slide, main, sub=""):
        bg(slide)
        textbox(slide, 0.65, 0.38, 11.9, 0.6, main, 28, DARK, True)
        if sub:
            textbox(slide, 0.67, 1.02, 11.8, 0.42, sub, 13, "64748B")
        line = slide.shapes.add_shape(MSO_SHAPE.RECTANGLE, PIn(0.68), PIn(1.45), PIn(1.0), PIn(0.06))
        fill(line, TEAL); line.line.fill.background()

    def card(slide, x, y, w, h, head, body, accent=TEAL):
        shape = slide.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, PIn(x), PIn(y), PIn(w), PIn(h))
        fill(shape, "FFFFFF"); shape.line.color.rgb = PptColor.from_string("DCE5EA")
        bar = slide.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, PIn(x), PIn(y), PIn(0.08), PIn(h))
        fill(bar, accent); bar.line.fill.background()
        textbox(slide, x+0.23, y+0.18, w-0.4, 0.38, head, 18, accent, True)
        textbox(slide, x+0.23, y+0.72, w-0.42, h-0.82, body, 14, "334155")

    # 1 cover
    s = prs.slides.add_slide(blank); bg(s, DARK)
    shape = s.shapes.add_shape(MSO_SHAPE.RECTANGLE, PIn(0), PIn(0), PIn(0.28), H); fill(shape, "F59E0B"); shape.line.fill.background()
    textbox(s, 0.9, 1.3, 11.6, 0.6, "面向对象程序设计（Java）课程设计", 18, "99F6E4", True)
    textbox(s, 0.88, 2.05, 11.5, 1.05, "校易帮", 50, "FFFFFF", True)
    textbox(s, 0.93, 3.25, 11.3, 0.75, "校园闲置流转与代取协同系统", 28, "D5F5EE", True)
    textbox(s, 0.95, 4.3, 10.5, 0.8, "Swing 桌面端  ·  MySQL 8  ·  Navicat Premium\n纯本机运行  ·  无 B/S  ·  无互联网 API", 18, "CBD5E1")
    textbox(s, 0.95, 6.45, 11.0, 0.45, "软件学院 · 计科2501 · 5人小组 · 2026.12", 14, "94A3B8")

    # 2 background
    s = prs.slides.add_slide(blank); title(s, "选题与目标", "把校园闲置与顺路互助放进同一套可信桌面系统")
    card(s, 0.75, 1.9, 3.7, 3.9, "真实痛点", "闲置教材、数码与生活用品信息分散\n顺路代取缺少可信撮合\n口头约定缺少履约记录\n纠纷后资金与信用难追溯", "0F766E")
    card(s, 4.82, 1.9, 3.7, 3.9, "最终边界", "Java 单机桌面应用\nSwing + 本地 MySQL 8\n多账号切换模拟多人协同\nJDBC 直连，不启动 Web 服务", "2563EB")
    card(s, 8.89, 1.9, 3.7, 3.9, "交付目标", "可运行 fat jar\n10 张业务表与 Navicat 备份\n关键规则自动化测试\n类设计、数据库、测试、报告、PPT、视频", "D97706")
    textbox(s, 0.9, 6.32, 11.6, 0.45, "核心：学号实名 + 信任分信用底座 + 冻结/放款/退款担保状态机", 19, TEAL, True, PP_ALIGN.CENTER)

    # 3 architecture
    s = prs.slides.add_slide(blank); title(s, "单机四层架构", "每个请求都在本机 JVM 内完成，DAO 只使用 Service 传入的事务连接")
    layers = [("UI 界面层", "Swing 登录/用户端/管理端\n只收集输入、展示结果", "0F766E"), ("Service 业务层", "权限、校验、状态机\n事务边界、审计", "2563EB"), ("DAO 数据访问层", "预编译 SQL、条件更新\nResultSet 映射", "7C3AED"), ("MySQL 8 · xiaoyibang", "10 表 · InnoDB · 约束/索引/唯一键\nNavicat Premium 管理备份", "D97706")]
    for i, (h, b, c) in enumerate(layers):
        y = 1.8 + i * 1.18
        card(s, 1.55, y, 10.2, 0.92, h, "", c)
        textbox(s, 4.0, y+0.2, 7.3, 0.5, b.replace("\n", "  ·  "), 14, "334155")
        if i < 3:
            textbox(s, 6.45, y+0.86, 1.0, 0.3, "▼", 13, "94A3B8", False, PP_ALIGN.CENTER)

    # 4 features
    s = prs.slides.add_slide(blank); title(s, "功能全景", "用户端完成交易与协同，管理端负责治理与留痕")
    card(s, 0.75, 1.9, 5.85, 4.55, "普通学生", "注册 / 登录 / 个人资料 / 消费仪表盘\n闲置图文发布、校区与分类筛选、担保下单\n确认收货、取消、留言、投诉\n发布任务、抢单、标记取件/送达、确认完成\n钱包可用/冻结/托管池、资金流水\n信任分与变动流水", "0F766E")
    card(s, 6.86, 1.9, 5.85, 4.55, "系统管理员", "实时数据看板与状态分布\n用户启用/禁用、查看信任流水\n违规物品下架\n未接单违规任务下架并退回赏金\n投诉仲裁：REFUND / RELEASE / NONE\n资金、信任、管理审计三类日志", "7C3AED")

    # 5 escrow
    s = prs.slides.add_slide(blank); title(s, "核心机制一：担保三本账", "balance 可用余额 + frozen 冻结余额 + 汇总托管池")
    card(s, 0.75, 1.85, 3.65, 2.05, "① 付款冻结", "买家 balance −金额\n买家 frozen +金额\n写 ESCROW_FREEZE 流水", "D97706")
    card(s, 4.84, 1.85, 3.65, 2.05, "② 确认放款", "买家 frozen −金额\n卖家 balance +金额\n写 OUT / IN 两笔流水", "0F766E")
    card(s, 8.93, 1.85, 3.65, 2.05, "③ 取消/仲裁退款", "买家 frozen −金额\n买家 balance +金额\n写 REFUND 流水", "2563EB")
    textbox(s, 0.85, 4.35, 11.65, 1.55,
            "互斥与幂等：\n订单/任务 escrow_status + pay_version 条件更新；只有 FROZEN 能进入 RELEASED 或 REFUNDED，二者互斥。\nwallet_log 唯一键 (user_id, biz_type, biz_id) 阻止同业务重复记账；所有余额、流水、信任分同一事务提交或回滚。",
            16, "334155")

    # 6 concurrency & trust
    s = prs.slides.add_slide(blank); title(s, "核心机制二：并发正确性与校园信用", "数据库乐观锁 + 严格状态机 + 可追溯信任分")
    card(s, 0.75, 1.9, 5.85, 2.1, "防重复接单", "UPDATE delegate_task\nSET runner_id=?, status=1, version=version+1\nWHERE id=? AND status=0 AND version=?\n影响行数 ≠ 1 → 抛业务异常", "2563EB")
    card(s, 6.86, 1.9, 5.85, 2.1, "任务状态机", "待接单 → 已接单 → 已取件 → 已送达 → 完成\n仅接单人推进，仅发布者确认，禁止越级/回退\n待接单/接单中/取件中/送达后可由规则允许转取消", "0F766E")
    textbox(s, 0.9, 4.45, 11.65, 1.55,
            "信任分：初始 60  ·  按时履约 +2  ·  及时确认 +1  ·  无故/接单后取消 −5  ·  有效投诉 −10\n"
            "分值范围 0～100；每次变动写 trust_log；低于 40 时 Service 层拒绝发布。\n"
            "并发测试：两名接单人同 version 同时抢单，恰好 1 人成功，另一人收到业务异常。",
            17, "334155")

    # 7 login screenshot
    s = prs.slides.add_slide(blank); title(s, "界面一：登录与演示入口", "本地账号密码校验，学生与管理员角色分流")
    s.shapes.add_picture(str(SHOTS/"01-login.jpg"), PIn(1.35), PIn(1.68), width=PIn(10.6))

    # 8 dashboard screenshot
    s = prs.slides.add_slide(blank); title(s, "界面二：学生工作台", "钱包、信用、待办与任务大厅实时汇总")
    s.shapes.add_picture(str(SHOTS/"02-dashboard.jpg"), PIn(1.15), PIn(1.65), width=PIn(11.0))

    # 9 market screenshot
    s = prs.slides.add_slide(blank); title(s, "界面三：闲置集市", "筛选 + 数据库图片预览 + 担保购买")
    s.shapes.add_picture(str(SHOTS/"03-market.jpg"), PIn(1.15), PIn(1.65), width=PIn(11.0))

    # 10 DB & Navicat
    s = prs.slides.add_slide(blank); title(s, "数据库与 Navicat Premium", "独立 xiaoyibang 库，避免与其他课程项目混用")
    dbs = [("user", "用户/角色/信任分"), ("item", "闲置物品/图片"), ("purchase_order", "购买订单/担保"), ("delegate_task", "代取任务/乐观锁"), ("wallet / wallet_log", "两本账/幂等流水"), ("trust_log / message", "信用流水/沟通"), ("complaint / audit_log", "仲裁/审计")]
    for i, (a,b) in enumerate(dbs):
        y = 1.78 + i*0.57
        shape = s.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, PIn(0.9), PIn(y), PIn(5.0), PIn(0.44)); fill(shape,"EAF7F5"); shape.line.fill.background()
        textbox(s, 1.08, y+0.07, 1.9, 0.28, a, 13, TEAL, True)
        textbox(s, 3.05, y+0.07, 2.6, 0.28, b, 12, "334155")
    card(s, 6.35, 1.78, 6.1, 4.3, "实际使用记录", "新建连接：校易帮 MySQL8\n地址：127.0.0.1:3306 · 用户 campus\n打开数据库：xiaoyibang（底部显示 10 表）\n打开表：wallet_log，共 12 条担保流水\nNavicat 转储：结构和数据 → SQL\n文件头：Source Server Version 80046", "D97706")

    # 11 tests
    s = prs.slides.add_slide(blank); title(s, "测试结果", "JUnit 5 + 真实 MySQL 8.0.46，不使用内存数据库替代")
    nums = [("10", "测试总数"), ("0", "失败/错误"), ("8", "MySQL 集成场景"), ("59.00", "演示托管池 / 元")]
    for i,(n,l) in enumerate(nums):
        x=0.8+i*3.12
        card(s,x,1.9,2.75,1.65,l,"", [TEAL,BLUE if False else "2563EB", "7C3AED", "D97706"][i])
        textbox(s,x+0.25,2.18,2.3,0.65,n,31,[TEAL,"2563EB","7C3AED","D97706"][i],True)
        textbox(s,x+0.25,2.86,2.3,0.35,l,13,"64748B")
    add_txt = "并发抢单：仅 1 人成功，另一人失败且任务 version 正确  ·  重复放款/退款/仲裁被状态与幂等约束拒绝\n余额不足：订单、物品状态、钱包全部回滚  ·  低信任分：发布入口拦截  ·  普通用户调用管理接口：SecurityException\n仲裁覆盖 REFUND 与 RELEASE 两分支及有效投诉 −10  ·  内容审核下架物品与任务并退款  ·  实际打开登录、工作台、集市与 Navicat 数据页"
    textbox(s,0.9,4.05,11.55,2.0,add_txt,16,"334155")

    # 12 local/cost
    s = prs.slides.add_slide(blank); title(s, "纯本机运行与费用登记", "最终链路与历史探索明确区分")
    card(s, 0.78, 1.9, 5.85, 3.85, "最终运行链路", "java / javaw\n  → Swing 事件线程与 Service\n  → JDBC Connector/J 8.0.33\n  → 127.0.0.1:3306 / xiaoyibang\n  → 本机 InnoDB 数据文件\n无 Servlet 容器、无页面、无外网 socket", "0F766E")
    card(s, 6.86, 1.9, 5.85, 3.85, "过程资料与费用", "旧 Spring Boot/Vue 目录仅保留为历史探索，不进入最终包。\nDeepSeek 等在线 API：未调用、无 key、无费用。\n支付/邮件/短信：未接入、无费用。\nNavicat Premium：使用本机已有授权。\n本次新增在线服务费用：0 元。", "D97706")

    # 13 finish
    s = prs.slides.add_slide(blank); bg(s, DARK)
    textbox(s, 0.95, 1.55, 11.5, 0.8, "谢谢 · 请老师和同学体验", 34, "FFFFFF", True)
    textbox(s, 0.98, 2.62, 11.4, 1.9,
            "启动：双击 启动校易帮.bat\n学生：20250001 / User@123     管理员：admin / Admin@123\n数据库：xiaoyibang @ 本机 MySQL 8.0.46\nNavicat：校易帮 MySQL8 · 10 表 · 已导出结构与数据备份",
            20, "D5F5EE")
    textbox(s, 0.98, 5.65, 11.3, 0.5, "校易帮——让每一次闲置流转与顺路互助都有信用、有担保、有记录。", 18, "FBBF24", True)
    prs.save(DOCS / "校易帮_答辩演示.pptx")


def video_generation():
    import cv2
    from PIL import Image, ImageDraw, ImageFont
    W, H = 1280, 720
    fps = 12
    font_path = r"C:\Windows\Fonts\msyh.ttc"
    bold_path = r"C:\Windows\Fonts\msyhbd.ttc"
    title_font = ImageFont.truetype(bold_path, 54)
    sub_font = ImageFont.truetype(font_path, 28)
    body_font = ImageFont.truetype(font_path, 30)
    small_font = ImageFont.truetype(font_path, 22)
    TEALC = (15, 118, 110); DARKC = (16, 42, 51); AMBERC = (245, 158, 11); MUTED = (100, 116, 139)

    def base_slide(kicker, heading, lines, color=TEALC, bg=(246, 248, 251)):
        im = Image.new("RGB", (W, H), bg)
        d = ImageDraw.Draw(im)
        d.rectangle((0, 0, 16, H), fill=color)
        if bg == DARKC:
            d.text((72, 110), kicker, font=sub_font, fill=(153, 246, 228))
            d.text((68, 180), heading, font=title_font, fill=(255,255,255))
            y = 300
            for line in lines:
                d.text((74, y), line, font=body_font, fill=(213, 245, 238)); y += 58
        else:
            d.text((72, 54), kicker, font=small_font, fill=color)
            d.text((68, 100), heading, font=title_font, fill=DARKC)
            d.rectangle((72, 184, 160, 190), fill=color)
            y = 236
            for line in lines:
                d.text((74, y), line, font=body_font, fill=(51,65,85)); y += 58
        return im

    def screenshot_slide(title_text, subtitle, image_path, caption):
        im = Image.new("RGB", (W, H), (246, 248, 251)); d = ImageDraw.Draw(im)
        d.text((70, 40), subtitle, font=small_font, fill=TEALC)
        d.text((66, 78), title_text, font=title_font, fill=DARKC)
        src = Image.open(image_path).convert("RGB")
        max_w, max_h = 1090, 470
        scale = min(max_w/src.width, max_h/src.height)
        src = src.resize((int(src.width*scale), int(src.height*scale)), Image.Resampling.LANCZOS)
        x=(W-src.width)//2; y=174+(max_h-src.height)//2
        d.rounded_rectangle((x-8,y-8,x+src.width+8,y+src.height+8), radius=12, fill=(255,255,255), outline=(203,213,225), width=2)
        im.paste(src,(x,y))
        d.rectangle((0,H-56,W,H), fill=DARKC)
        d.text((72,H-42), caption, font=small_font, fill=(213,245,238))
        return im

    scenes = []
    scenes.append((base_slide("面向对象程序设计（Java）课程设计", "校易帮", [
        "校园闲置流转与代取协同系统",
        "Swing + 本地 MySQL 8 + Navicat Premium",
        "纯本机 C/S 桌面应用 · 无 B/S · 无互联网 API",
        "软件学院 · 计科2501 · 5人小组"], AMBERC, DARKC), 3.4))
    scenes.append((base_slide("01  选题与范围", "把闲置流转与顺路互助放进同一套可信系统", [
        "• 学号实名账号 + 信任分信用底座",
        "• 闲置交易与代取任务完整闭环",
        "• 担保冻结、互斥放款/退款、资金流水",
        "• 明确不做 Web、多机协同、真实支付与在线 AI API"]), 4.0))
    scenes.append((base_slide("02  单机四层架构", "UI → Service → DAO → MySQL", [
        "Swing 界面只负责输入与展示",
        "Service 统一控制权限、状态机与事务",
        "DAO 预编译 SQL，不自建事务",
        "xiaoyibang：10 张业务表，Navicat 管理备份"]), 4.0))
    scenes.append((screenshot_slide("登录注册与角色分流", "03  实机界面", SHOTS/"01-login.jpg",
                                    "学生与管理员账号本地鉴权；界面提供演示账号快捷填入。"), 4.0))
    scenes.append((screenshot_slide("学生工作台", "04  实机界面", SHOTS/"02-dashboard.jpg",
                                    "钱包、冻结担保、信任分、待办与大厅任务由本机 MySQL 实时汇总。"), 4.5))
    scenes.append((screenshot_slide("闲置集市", "05  实机界面", SHOTS/"03-market.jpg",
                                    "支持关键词、校区、分类筛选；图片保存在数据库；下单立即进入担保冻结。"), 4.5))
    scenes.append((base_slide("06  核心机制", "并发正确性、担保互斥与信用可追溯", [
        "接单 UPDATE 匹配 status=0 + version，影响行数必须为 1",
        "冻结：balance → frozen；确认：frozen → 卖方 balance",
        "退款与放款条件互斥，wallet_log 唯一键防重复记账",
        "信任分：初始60，履约+2，确认+1，取消−5，有效投诉−10"]), 4.5))
    scenes.append((base_slide("07  真实数据库与测试", "MySQL 8.0.46 · Navicat“校易帮 MySQL8” · 10项测试全通过", [
        "Navicat 打开 xiaoyibang：底部显示 10 表",
        "wallet_log 数据页：12 条注册赠送/冻结/放款流水",
        "并发抢单仅 1 人成功；重复放款、退款、仲裁均被拒绝",
        "最终备份文件头：Source Database=xiaoyibang"]), 4.5))
    scenes.append((base_slide("08  交付说明", "所有运行依赖都在本机", [
        "启动：双击“启动校易帮.bat”",
        "学生：20250001 / User@123",
        "管理员：admin / Admin@123",
        "本次新增在线 API 与云服务费用：0 元"], AMBERC, DARKC), 4.0))

    out = DOCS / "校易帮_系统演示视频.mp4"
    writer = cv2.VideoWriter(str(out), cv2.VideoWriter_fourcc(*"mp4v"), fps, (W, H))
    if not writer.isOpened():
        raise RuntimeError("OpenCV MP4 writer unavailable")
    import numpy as np
    for pil, seconds in scenes:
        arr = cv2.cvtColor(np.array(pil), cv2.COLOR_RGB2BGR)
        for _ in range(int(seconds * fps)):
            writer.write(arr)
    writer.release()


if __name__ == "__main__":
    class_doc()
    database_doc()
    test_doc()
    course_report()
    ppt_generation()
    video_generation()
    print("delivery artifacts generated")
