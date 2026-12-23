package com.xiaoyibang.service;

import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.TrustDao;
import com.xiaoyibang.entity.TrustLog;
import com.xiaoyibang.entity.User;

import java.util.List;

public class TrustService {
    private final Database db;
    private final TrustDao trust = new TrustDao();

    public TrustService(Database db) {
        this.db = db;
    }

    public List<TrustLog> logs(User actor) {
        return db.read(c -> trust.logsByUser(c, actor.id));
    }
}
