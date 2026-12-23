package com.xiaoyibang.service;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.common.PasswordHasher;
import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.UserDao;
import com.xiaoyibang.dao.WalletDao;
import com.xiaoyibang.domain.Role;
import com.xiaoyibang.entity.User;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

public class AuthService {
    private static final Pattern STUDENT_NO = Pattern.compile("[A-Za-z0-9]{4,20}");
    private static final BigDecimal REGISTER_BONUS = new BigDecimal("200.00");

    private final Database db;
    private final UserDao users = new UserDao();
    private final WalletDao wallets = new WalletDao();

    public AuthService(Database db) {
        this.db = db;
    }

    public User login(String studentNo, String password) {
        String no = clean(studentNo);
        if (no.isEmpty() || password == null || password.isEmpty()) {
            throw new BusinessException("请输入学号/账号和密码");
        }
        User user = db.read(c -> users.findByStudentNo(c, no, false));
        if (user == null || !PasswordHasher.verify(password, user.passwordHash)) {
            throw new BusinessException("账号或密码不正确");
        }
        if (!user.enabled) throw new BusinessException("该账号已被管理员禁用，请联系管理员");
        return user;
    }

    public User register(String studentNo, String name, String nickname, String campus, String dorm, String password,
                         String confirmPassword) {
        String no = clean(studentNo);
        String realName = clean(name);
        if (!STUDENT_NO.matcher(no).matches()) throw new BusinessException("学号应为 4 至 20 位字母或数字");
        if (realName.length() < 2 || realName.length() > 20) throw new BusinessException("真实姓名应为 2 至 20 个字符");
        String displayNickname = normalizeNickname(nickname, no);
        if (campus == null || campus.trim().isEmpty()) throw new BusinessException("请选择校区");
        if (dorm == null || dorm.trim().isEmpty() || dorm.trim().length() > 40) throw new BusinessException("请填写宿舍楼");
        if (password == null || password.length() < 8) throw new BusinessException("密码至少 8 位");
        if (!password.equals(confirmPassword)) throw new BusinessException("两次输入的密码不一致");
        String hash = PasswordHasher.hash(password);
        long id = db.tx(c -> {
            if (users.findByStudentNo(c, no, true) != null) throw new BusinessException("该学号已注册");
            long userId = users.insert(c, no, hash, realName, displayNickname, campus.trim(), dorm.trim(), Role.USER.name());
            wallets.ensureWallet(c, userId, REGISTER_BONUS, "注册体验金（仅限本地虚拟记账）");
            return userId;
        });
        return refresh(id);
    }

    /** 兼容旧调用：未传昵称时自动生成不暴露实名的默认昵称。 */
    public User register(String studentNo, String name, String campus, String dorm, String password,
                         String confirmPassword) {
        return register(studentNo, name, "", campus, dorm, password, confirmPassword);
    }

    public User refresh(long userId) {
        User user = db.read(c -> users.findById(c, userId, false));
        if (user == null) throw new BusinessException("用户不存在");
        return user;
    }

    public User updateProfile(User actor, String nickname, String campus, String dorm) {
        if (actor == null) throw new BusinessException("请先登录");
        String displayNickname = normalizeNickname(nickname, actor.studentNo);
        if (campus == null || campus.trim().isEmpty()) throw new BusinessException("请选择校区");
        if (dorm == null || dorm.trim().isEmpty()) throw new BusinessException("请填写宿舍楼");
        db.tx(c -> {
            if (!users.updateProfile(c, actor.id, displayNickname, campus.trim(), dorm.trim())) {
                throw new BusinessException("个人资料更新失败");
            }
        });
        return refresh(actor.id);
    }

    public User updateAvatar(User actor, byte[] data) {
        if (data == null || data.length == 0) throw new BusinessException("请选择头像图片");
        if (data.length > 2 * 1024 * 1024) throw new BusinessException("头像图片不能超过 2 MB");
        String mime;
        if (data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            mime = "image/jpeg";
        } else if (data.length >= 8 && (data[0] & 0xFF) == 0x89 && data[1] == 0x50
                && data[2] == 0x4E && data[3] == 0x47) {
            mime = "image/png";
        } else if (data.length >= 6 && data[0] == 'G' && data[1] == 'I' && data[2] == 'F') {
            mime = "image/gif";
        } else if (data.length >= 2 && data[0] == 'B' && data[1] == 'M') {
            mime = "image/bmp";
        } else {
            throw new BusinessException("仅支持 JPG、PNG、GIF 或 BMP 图片");
        }
        db.tx(c -> {
            if (!users.updateAvatar(c, actor.id, data, mime)) throw new BusinessException("头像保存失败");
        });
        return refresh(actor.id);
    }

    public List<User> listUsers(User actor, String keyword) {
        requireAdmin(actor);
        return db.read(c -> users.listAll(c, keyword));
    }

    public void requireAdmin(User actor) {
        User current = actor == null ? null : refresh(actor.id);
        if (current == null || current.role != Role.ADMIN || !current.enabled) {
            throw new SecurityException("权限不足：该操作仅管理员可用");
        }
    }

    public User ensureSeedAccount(String studentNo, String password, String name, String nickname, Role role,
                                  String campus, String dorm, BigDecimal initialBalance) {
        User existing = db.read(c -> users.findByStudentNo(c, studentNo, false));
        if (existing != null) return existing;
        String hash = PasswordHasher.hash(password);
        return db.tx(c -> {
            if (users.findByStudentNo(c, studentNo, true) != null) return users.findByStudentNo(c, studentNo, false);
            long id = users.insert(c, studentNo, hash, name, nickname, campus, dorm, role.name());
            wallets.ensureWallet(c, id, initialBalance, initialBalance.signum() > 0
                    ? "演示账号初始体验金（仅限本地虚拟记账）" : "管理员钱包");
            return users.findById(c, id, false);
        });
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    /** 昵称是用户自定义的对外身份；留空时生成“同学+学号后四位”，不默认暴露实名。 */
    static String normalizeNickname(String value, String studentNo) {
        String nickname = clean(value);
        if (nickname.isEmpty()) {
            String no = clean(studentNo);
            String suffix = no.length() <= 4 ? no : no.substring(no.length() - 4);
            return "同学" + suffix;
        }
        int length = nickname.codePointCount(0, nickname.length());
        if (length > 20) throw new BusinessException("对外昵称不能超过 20 个字符");
        if (nickname.codePoints().anyMatch(Character::isISOControl)) {
            throw new BusinessException("对外昵称不能包含换行或控制字符");
        }
        return nickname;
    }
}
