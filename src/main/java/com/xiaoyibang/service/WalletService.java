package com.xiaoyibang.service;

import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.WalletDao;
import com.xiaoyibang.entity.User;
import com.xiaoyibang.entity.Wallet;
import com.xiaoyibang.entity.WalletLog;

import java.math.BigDecimal;
import java.util.List;

public class WalletService {
    private final Database db;
    private final WalletDao wallets = new WalletDao();

    public WalletService(Database db) {
        this.db = db;
    }

    public Wallet get(User actor) {
        return db.read(c -> wallets.find(c, actor.id));
    }

    public List<WalletLog> logs(User actor) {
        return db.read(c -> wallets.logsByUser(c, actor.id));
    }

    public BigDecimal escrowPool() {
        return db.read(wallets::totalFrozen);
    }
}
