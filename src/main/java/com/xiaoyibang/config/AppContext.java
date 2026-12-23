package com.xiaoyibang.config;

import com.xiaoyibang.dao.Database;
import com.xiaoyibang.domain.Role;
import com.xiaoyibang.service.AdminService;
import com.xiaoyibang.service.AuthService;
import com.xiaoyibang.service.ComplaintService;
import com.xiaoyibang.service.ItemService;
import com.xiaoyibang.service.MessageService;
import com.xiaoyibang.service.TaskService;
import com.xiaoyibang.service.TrustService;
import com.xiaoyibang.service.WalletService;

import java.math.BigDecimal;

/** 组合根：在一个本地 JVM 内装配 DAO、Service 与配置，不启动任何 Web 服务。 */
public final class AppContext {
    public final Database db;
    public final AuthService authService;
    public final ItemService itemService;
    public final TaskService taskService;
    public final WalletService walletService;
    public final TrustService trustService;
    public final MessageService messageService;
    public final ComplaintService complaintService;
    public final AdminService adminService;

    public AppContext(Database db) {
        this.db = db;
        this.authService = new AuthService(db);
        this.itemService = new ItemService(db);
        this.taskService = new TaskService(db);
        this.walletService = new WalletService(db);
        this.trustService = new TrustService(db);
        this.messageService = new MessageService(db);
        this.complaintService = new ComplaintService(db);
        this.adminService = new AdminService(db);
    }

    public static AppContext create() {
        Database db = new Database(DatabaseConfig.load());
        db.ping();
        SchemaInitializer.initialize(db);
        AppContext context = new AppContext(db);
        context.seedAccounts();
        DemoDataSeeder.seedIfEmpty(context);
        return context;
    }

    private void seedAccounts() {
        authService.ensureSeedAccount("admin", "Admin@123", "系统管理员", "校易帮管家", Role.ADMIN,
                "哈东校区", "信息中心", new BigDecimal("0.00"));
        authService.ensureSeedAccount("20250001", "User@123", "张三", "小易同学", Role.USER,
                "哈东校区", "明德楼 3 栋", new BigDecimal("300.00"));
        authService.ensureSeedAccount("20250002", "User@123", "李四", "阿助", Role.USER,
                "哈东校区", "博学楼 5 栋", new BigDecimal("300.00"));
        authService.ensureSeedAccount("20250003", "User@123", "王五", "江北小跑", Role.USER,
                "江北校区", "知行楼 2 栋", new BigDecimal("300.00"));
    }
}
