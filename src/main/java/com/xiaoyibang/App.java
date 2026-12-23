package com.xiaoyibang;

import com.xiaoyibang.config.AppContext;
import com.xiaoyibang.ui.LoginFrame;
import com.xiaoyibang.ui.Theme;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.EventQueue;
import java.awt.Font;

public final class App {
    private App() {
    }

    public static void main(String[] args) {
        System.setProperty("file.encoding", "UTF-8");
        Theme.initializeFromPreferences();
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        UIManager.put("OptionPane.messageFont", Theme.font(Font.PLAIN, 13));
        UIManager.put("OptionPane.buttonFont", Theme.font(Font.BOLD, 13));
        UIManager.put("TabbedPane.font", Theme.font(Font.BOLD, 13));
        UIManager.put("ToolTip.font", Theme.font(Font.PLAIN, 12));
        EventQueue.invokeLater(() -> {
            try {
                AppContext context = AppContext.create();
                new LoginFrame(context).setVisible(true);
            } catch (Throwable error) {
                error.printStackTrace();
                String message = "校易帮启动失败。\n\n请确认本机 MySQL 8 服务已启动，且课程数据库账号可连接。\n"
                        + "默认连接：127.0.0.1:3306 / campus_loop\n\n详细信息：" + rootMessage(error);
                JOptionPane.showMessageDialog(null, message, "启动失败", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) current = current.getCause();
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }
}
