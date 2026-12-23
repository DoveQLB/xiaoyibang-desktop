package com.xiaoyibang.config;

import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.User;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 首次运行写入一批可演示的本地数据；已有任何闲置物品时不再重复写入。 */
public final class DemoDataSeeder {
    private DemoDataSeeder() {
    }

    public static void seedIfEmpty(AppContext ctx) {
        if (!ctx.itemService.search(null, null, "", false).isEmpty()) return;
        User zhang = ctx.authService.login("20250001", "User@123");
        User li = ctx.authService.login("20250002", "User@123");
        User wang = ctx.authService.login("20250003", "User@123");

        ctx.itemService.publish(zhang, "《Java 面向对象程序设计》教材", "九成新，仅前两章有少量铅笔笔记，附赠配套实验指导。可在东湖校区明德楼附近自取。",
                new BigDecimal("28.00"), "教材资料", "哈东校区", "java-book.png", illustration("Java", "面向对象程序设计教材", new Color(0x1D4ED8), new Color(0x60A5FA)));
        ctx.itemService.publish(li, "58 键青轴机械键盘", "宿舍自用，按键功能全部正常，键帽清洁无打油。含 Type-C 数据线和原装拔键器。",
                new BigDecimal("99.00"), "数码配件", "哈东校区", "keyboard.png", illustration("KEYBOARD", "58 键机械键盘 · 青轴", new Color(0x312E81), new Color(0x8B5CF6)));
        long lamp = ctx.itemService.publish(wang, "米家 LED 充电台灯", "三档色温，无频闪，续航良好。适合宿舍书桌和床头阅读，成色如图所示。",
                new BigDecimal("32.00"), "生活用品", "江北校区", "lamp.png", illustration("LIGHT", "LED 充电台灯", new Color(0xB45309), new Color(0xFDE68A)));
        long racket = ctx.itemService.publish(li, "羽毛球拍双拍套装", "入门训练双拍，已穿好手感线，附三个羽毛球和拍套。周末体育馆可约试打。",
                new BigDecimal("45.00"), "运动户外", "哈东校区", "badminton.png", illustration("SPORT", "羽毛球拍双拍套装", new Color(0x166534), new Color(0x86EFAC)));
        ctx.itemService.publish(zhang, "四六级听力调频耳机", "考试专用AF模式，信号稳定，耳塞已消毒。换新耳机后闲置，功能正常。",
                new BigDecimal("26.00"), "教材资料", "哈东校区", "earphone.png", illustration("CET", "四六级听力耳机", new Color(0x0F766E), new Color(0x5EEAD4)));
        ctx.itemService.publish(wang, "学院风帆布托特包", "大容量米白色帆布包，可放下14寸笔记本，肩带牢固，已清洗干净。",
                new BigDecimal("18.00"), "服饰鞋包", "江北校区", "bag.png", illustration("BAG", "帆布托特包", new Color(0x9F1239), new Color(0xFDA4AF)));

        // 一笔已完成闲置交易：李四购买王五的台灯并确认收货。
        long completedOrder = ctx.itemService.buy(li, lamp);
        ctx.itemService.confirmReceipt(li, completedOrder);

        // 一笔已完成代取：张三发布，李四接单并按状态机推进。
        long completedTask = ctx.taskService.publish(zhang, "帮送实验报告到博学楼", "报告已装文件袋，送到博学楼 A 座 305 教室门卫桌即可，请拍照留言确认。",
                "明德楼 3 栋一楼大厅", "博学楼 A 座 305", "哈东校区", "资料代办", new BigDecimal("10.00"), LocalDateTime.now().plusHours(7));
        ctx.taskService.accept(li, completedTask, 0);
        ctx.taskService.markPicked(li, completedTask, 1);
        ctx.taskService.markDelivered(li, completedTask, 2);
        ctx.taskService.confirm(zhang, completedTask);

        LocalDateTime tomorrow = LocalDateTime.now().plusDays(1).withHour(18).withMinute(0).withSecond(0).withNano(0);
        ctx.taskService.publish(zhang, "帮取顺丰快递到明德楼", "有一个小件快递，取件码接单后留言发送。请轻拿轻放，送到明德楼 3 栋楼下即可。",
                "东区菜鸟驿站 3 号货架", "明德楼 3 栋楼下", "哈东校区", "快递代取", new BigDecimal("8.00"), tomorrow);
        ctx.taskService.publish(wang, "二食堂香锅代送到图书馆", "晚餐时间走不开，帮忙从二食堂二楼取一份微辣香锅到图书馆北门，餐费已另付。",
                "二食堂二楼 8 号窗口", "图书馆北门", "江北校区", "外卖代取", new BigDecimal("6.00"), tomorrow.plusHours(1));
        ctx.taskService.publish(li, "顺路送课程资料到三教", "两份课程资料送到三号教学楼 201，体积很小，不着急，免费互助，顺路的同学帮忙即可。",
                "博学楼 5 栋值班室", "三号教学楼 201", "哈东校区", "物品代送", new BigDecimal("0.00"), tomorrow.plusDays(1));

        // 一笔争议中的担保订单，用于演示留言、投诉与管理员仲裁入口。
        long disputedOrder = ctx.itemService.buy(wang, racket);
        ctx.messageService.send(wang, "ORDER", disputedOrder, "你好，球拍今天方便在东区操场取吗？");
        ctx.messageService.send(li, "ORDER", disputedOrder, "可以，晚上六点后我都在。先核对一下拍套和羽毛球数量。");
        ctx.messageService.send(wang, "ORDER", disputedOrder, "图片里看到只有两个球，但描述写了三个，麻烦确认一下。");
        ctx.complaintService.file(wang, "ORDER", disputedOrder, "收到的羽毛球数量与描述不一致，卖家暂未补充，请管理员核实处理。", "商品描述写明附三个羽毛球，沟通记录可供核实。");
    }

    private static byte[] illustration(String big, String small, Color from, Color to) {
        try {
            BufferedImage image = new BufferedImage(720, 440, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, from, 720, 440, to));
            g.fillRect(0, 0, 720, 440);
            g.setColor(new Color(255, 255, 255, 30));
            g.fillOval(470, -80, 330, 330);
            g.fillOval(560, 250, 230, 230);
            g.setColor(new Color(255, 255, 255, 28));
            g.fillRoundRect(48, 56, 300, 140, 34, 34);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 54));
            g.drawString(big, 54, 250);
            g.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 25));
            g.setColor(new Color(255, 255, 255, 220));
            g.drawString(small, 56, 308);
            g.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 18));
            g.drawString("校易帮 · 闲置示例图", 56, 386);
            g.dispose();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception ex) {
            return null;
        }
    }
}
