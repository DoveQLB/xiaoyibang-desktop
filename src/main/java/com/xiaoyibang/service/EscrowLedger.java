package com.xiaoyibang.service;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.dao.WalletDao;
import com.xiaoyibang.entity.Wallet;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * 担保账本的最小原子操作。所有方法必须在 Database.tx 事务中调用。
 * 可用余额 balance 与冻结余额 frozen 是用户侧两本账，所有 frozen 之和即系统托管池。
 */
final class EscrowLedger {
    private final WalletDao wallets;

    EscrowLedger(WalletDao wallets) {
        this.wallets = wallets;
    }

    void freeze(Connection c, long userId, BigDecimal amount, String bizType, long bizId, String remark)
            throws SQLException {
        Wallet wallet = wallets.findForUpdate(c, userId);
        if (wallet.balance.compareTo(amount) < 0) {
            throw new BusinessException("可用余额不足：应付 " + amount + " 元，当前可用 " + wallet.balance + " 元");
        }
        if (!wallets.freeze(c, wallet, amount)) {
            throw new BusinessException("钱包余额已发生变化，请刷新后重试");
        }
        wallets.addLog(c, userId, bizType, bizId, amount.negate(), amount,
                wallet.balance.subtract(amount), wallet.frozen.add(amount), remark);
    }

    void refund(Connection c, long userId, BigDecimal amount, String bizType, long bizId, String remark)
            throws SQLException {
        Wallet wallet = wallets.findForUpdate(c, userId);
        if (wallet.frozen.compareTo(amount) < 0) {
            throw new BusinessException("冻结金额异常，无法完成退款");
        }
        if (!wallets.refundFromFrozen(c, wallet, amount)) {
            throw new BusinessException("退款失败：担保状态已变化");
        }
        wallets.addLog(c, userId, bizType, bizId, amount, amount.negate(),
                wallet.balance.add(amount), wallet.frozen.subtract(amount), remark);
    }

    /** 付款方冻结额减少、收款方可用余额增加；两笔账在同一事务内提交或回滚。 */
    void release(Connection c, long payerId, long payeeId, BigDecimal amount,
                 String outBizType, String inBizType, long bizId, String remark) throws SQLException {
        Wallet payer = wallets.findForUpdate(c, payerId);
        Wallet payee = wallets.findForUpdate(c, payeeId);
        if (payer.frozen.compareTo(amount) < 0) {
            throw new BusinessException("冻结金额异常，无法放款");
        }
        if (!wallets.releaseFromFrozen(c, payer, amount)) {
            throw new BusinessException("放款失败：付款方担保状态已变化");
        }
        if (!wallets.creditBalance(c, payee, amount)) {
            throw new BusinessException("放款失败：收款方钱包状态已变化");
        }
        wallets.addLog(c, payerId, outBizType, bizId, BigDecimal.ZERO.setScale(2), amount.negate(),
                payer.balance, payer.frozen.subtract(amount), remark + "（付款方解冻）");
        wallets.addLog(c, payeeId, inBizType, bizId, amount, BigDecimal.ZERO.setScale(2),
                payee.balance.add(amount), payee.frozen, remark + "（收款方入账）");
    }
}
