package com.xiaoyibang.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;

/** 登录与注册前可查阅的本地服务及隐私协议。 */
final class AgreementDialog extends JDialog {
    static final String TITLE = "校易帮用户服务与隐私协议";
    static final String VERSION = "版本 V1.0 · 生效日期：2026 年 12 月 23 日";

    AgreementDialog(java.awt.Window owner) {
        super(owner, TITLE, ModalityType.APPLICATION_MODAL);
        setSize(760, 690);
        setMinimumSize(new Dimension(680, 580));
        setLocationRelativeTo(owner);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(22, 26, 18, 26));

        JPanel heading = new JPanel(new BorderLayout(0, 6));
        heading.setOpaque(false);
        JLabel title = Ui.label(TITLE, 22, Font.BOLD, Theme.TEXT);
        JLabel version = Ui.label(VERSION, 11, Font.PLAIN, Theme.MUTED);
        heading.add(title, BorderLayout.NORTH);
        heading.add(version, BorderLayout.SOUTH);
        root.add(heading, BorderLayout.NORTH);

        JTextArea content = Ui.textArea(24, 58);
        content.setEditable(false);
        content.setLineWrap(true);
        content.setWrapStyleWord(true);
        content.setFont(Theme.font(Font.PLAIN, 13));
        content.setText(BODY);
        content.setCaretPosition(0);
        content.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        root.add(Ui.areaScroll(content), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bottom.setOpaque(false);
        JLabel tip = Ui.label("阅读并理解后，请关闭本窗口并勾选同意选项。", 11, Font.PLAIN, Theme.MUTED);
        JButton close = Ui.primary("我已阅读，返回勾选");
        close.addActionListener(e -> dispose());
        bottom.add(tip);
        bottom.add(close);
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(close);
    }

    static void show(java.awt.Window owner) {
        new AgreementDialog(owner).setVisible(true);
    }

    private static final String BODY =
            "欢迎使用“校易帮”——校园闲置流转与代取协同系统。本协议说明您在注册、登录及使用本机桌面程序时的权利与责任。"
                    + "请在使用前完整阅读；只有勾选“我已阅读并同意”后，才能登录或创建账号。\n\n"
                    + "一、服务说明\n"
                    + "1. 校易帮是一款在您本机运行的 Java 桌面程序，用于校园闲置物品发布、担保交易、顺路代取任务协作、留言沟通、投诉仲裁和信用记录。"
                    + "程序不提供公开互联网交易市场，不运行 Web 服务，也不连接第三方支付、云数据库、短信、邮件或人工智能接口。\n"
                    + "2. 钱包余额、冻结担保、放款与退款均为本机虚拟记账，用于演示和理解交易流程，不代表真实货币、存款或支付账户，不能充值、提现或兑换现金。\n"
                    + "3. 本系统服务对象是完成注册的校园用户。您应使用本人真实、有效的学号和姓名完成实名认证，不得冒用他人身份或批量注册恶意账号。\n\n"
                    + "二、实名认证与对外昵称\n"
                    + "1. 学号、真实姓名属于实名认证信息，用于区分账号、核实校园身份、处理交易争议和管理员审核。真实姓名不会在闲置集市、任务大厅、订单列表和留言区向其他普通用户直接展示。\n"
                    + "2. 昵称是您自主设置的对外展示身份。您可自定义 1 至 20 个字符的昵称，并随时在“个人资料”中修改；修改后，新发布的物品、任务、订单、留言及后续页面将使用新昵称。\n"
                    + "3. 您也可以留空，由系统生成“同学＋学号后四位”的默认昵称。请勿使用侮辱、歧视、冒充管理员或他人、违法及明显误导性的昵称；管理员有权对违规昵称提出整改要求。\n"
                    + "4. 管理员为履行账号管理、内容审核、投诉仲裁和日志审计职责，可以在受权限保护的管理端同时看到您的对外昵称、真实姓名、学号、校区、信任分及相关订单信息。\n\n"
                    + "三、账号与使用安全\n"
                    + "1. 您应妥善保管学号账号和密码。系统采用随机盐的 PBKDF2 哈希保存密码，不保存可直接读取的明文密码；请勿将账号借给他人使用。\n"
                    + "2. 您应对使用本人账号发布的物品、任务、留言、投诉和确认操作负责。发现账号被冒用、数据异常或遗忘密码时，应及时停止操作并联系课程管理员或指导人员处理。\n"
                    + "3. 不得利用本系统发布违法违规、虚假、欺诈、侵权、暴力、色情、赌博或其他损害校园秩序的信息，不得恶意哄抬价格、虚假交易、恶意抢单、频繁取消、骚扰他人或提交虚假证据。\n\n"
                    + "四、闲置交易与代取履约\n"
                    + "1. 发布者应如实描述物品名称、价格、成色、图片、校区及任务取送地点、赏金和期望完成时间。交易或任务内容以页面记录为准，重要约定应通过订单或任务留言确认。\n"
                    + "2. 购买闲置物品时，系统将等额担保款从买家可用余额转入冻结余额；买家实际收到并核验物品后确认收货，担保款才向卖家放款。任务完成须由接单人依次标记取件、送达，并由发布者确认。\n"
                    + "3. 取消、超时或争议处理应遵守页面提示和信任分规则。正常完成、及时确认、无故取消、有效投诉和管理员审核扣分都会写入本地记录；信任分低于 40 分时发布功能受限。\n"
                    + "4. 管理员可在证据基础上对担保款作出退款、放款或仅处理信用的裁定，并可对违规内容作下架、扣分、禁用账号等处理。已生效的仲裁、放款和退款不可重复执行。\n\n"
                    + "五、个人信息与隐私保护\n"
                    + "1. 我们遵循最小必要原则，仅在本地收集完成校园协作所需的信息：学号、真实姓名、昵称、校区、宿舍楼、角色、信任分、头像、钱包与交易记录、留言、投诉和管理员审计日志。\n"
                    + "2. 头像由您主动从本地选择，仅保存到本机数据库用于个人资料、侧栏及业务展示；您可以不设置头像。其他用户只能看到您的昵称、校区、宿舍楼及您主动发布的业务内容，不能从普通页面直接查看真实姓名和学号。\n"
                    + "3. 数据保存在您选择的本机 MySQL 数据目录或便携包 data 目录中，不上传至开发者服务器，不进行跨设备同步、用户画像营销或广告追踪。管理员仅在本地管理端权限范围内查询。\n"
                    + "4. 由于本系统是单机程序，数据的可用性依赖您所在设备与文件夹的安全。请自行做好设备访问控制、系统账户口令和定期备份；不要将含有个人数据的便携包随意发送给无关人员。\n"
                    + "5. 卸载、删除数据目录、重装系统或清理数据库可能导致资料和交易记录永久丢失。需要保留时，应由您或课程管理人员事先导出备份。\n\n"
                    + "六、信息管理、保存与责任边界\n"
                    + "1. 为保障交易安全与可追溯，订单、钱包流水、信任分流水、投诉和审计记录将在本地保存，直至您或管理人员依法依约清理。为满足教学演示需要，系统可提供演示账号和演示数据。\n"
                    + "2. 管理员有权依据本协议和课堂管理规则处理违规内容，并在必要范围内访问实名身份信息。超越职责查询、泄露或篡改他人信息属于不当使用，应承担相应责任。\n"
                    + "3. 本系统为课程设计作品，不承诺提供商业级实时性、跨终端同步或真实资金清算服务。因用户提供虚假信息、线下自行交易、设备故障、误删除或不可抗力造成的损失，由相关责任方依法依约承担。\n\n"
                    + "七、协议的接受与更新\n"
                    + "1. 您勾选同意并继续登录或注册，即表示您已经阅读、理解并接受本协议全部内容，并同意系统按本协议处理必要信息。\n"
                    + "2. 本协议随系统版本更新。若文案有重要变化，将在新的程序版本登录或注册界面展示；继续使用前，您需要重新阅读并勾选同意。\n"
                    + "3. 如您不同意本协议或不同意系统为提供校园协作服务而处理必要信息，请停止注册或登录，并不要使用相关功能。\n\n"
                    + "如对本协议或个人信息处理有疑问，请通过课程设计小组或指导教师提供的联系方式反馈。";
}
