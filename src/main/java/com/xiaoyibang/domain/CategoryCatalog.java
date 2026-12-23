package com.xiaoyibang.domain;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class CategoryCatalog {
    public static final List<String> ITEM = Collections.unmodifiableList(
            Arrays.asList("全部", "教材资料", "数码配件", "生活用品", "运动户外", "服饰鞋包", "其他闲置"));
    public static final List<String> TASK = Collections.unmodifiableList(
            Arrays.asList("全部", "快递代取", "外卖代取", "资料代办", "物品代送", "其他互助"));
    public static final List<String> CAMPUS = Collections.unmodifiableList(
            Arrays.asList("哈东校区", "江北校区"));

    private CategoryCatalog() {
    }
}
