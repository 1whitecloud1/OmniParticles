package com.whitecloud233.modid.omniparticles.elements;

import java.util.List;
import java.util.Map;

/** The 54 source identities. Inclusion here is not an implementation of the variant's behavior. */
public final class VariantNames {
    private static final Map<String, List<String>> NAMES = Map.of(
        "human", List.of("霜焰行者", "雷铠重装", "跃动脉冲体", "森灯守望者", "深海潮汐手", "晶响律者"),
        "cube", List.of("蒸汽锅炉", "磁暴避雷墩", "红石弹簧踏板", "光合盆栽", "深海配重块", "蜂蜜音箱"),
        "ball", List.of("冰火保龄球", "磁轨铁球", "红石弹珠", "蒲公英光球", "水压涡轮球", "块魂粘球"),
        "swarm", List.of("沸汽炙蜂", "雷云蝗群", "跳弹蜂阵", "萤火精灵", "水滴鱼群", "蜜蜂工坊"),
        "puddle", List.of("间歇温泉", "电磁雷池", "果冻蹦床", "莲灯星潭", "深渊涡流", "金蜜晶潭"),
        "ribbon", List.of("沸汽炙鞭", "高压闪电链", "弹射跳索", "生命光藤", "激流水蛟", "黄金黏丝"),
        "paper", List.of("孔明纸", "引雷符纸", "回旋纸鹤", "树叶隐画", "油纸折船", "镇魔符箓"),
        "sand", List.of("火山热沙", "磁铁黑砂", "震波沙虫", "沃土萤沙", "深海流沙", "流晶沙漏"),
        "shell", List.of("沸汽机甲", "电磁重甲", "弹簧外骨骼", "古木守卫", "深潜水甲", "紫晶反甲")
    );
    private VariantNames() {}
    public static String name(String form, Element element) {
        var names = NAMES.get(form);
        if (names == null) return "";
        return names.get(switch (element) {
            case STEAM -> 0; case STORM -> 1; case PULSE -> 2;
            case LANTERN -> 3; case WATER -> 4; case AMBER -> 5;
        });
    }
}
