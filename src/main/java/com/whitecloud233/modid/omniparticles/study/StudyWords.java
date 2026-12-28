package com.whitecloud233.modid.omniparticles.study;

import java.util.Locale;
import java.util.Map;

/** Human aliases are resolved before entering the restricted ASCII intent channel. */
public final class StudyWords {
    private static final Map<String,String> ALIASES = Map.ofEntries(
            Map.entry("武装","arms"), Map.entry("极变","motion"), Map.entry("法则","law"),
            Map.entry("创造","craft"), Map.entry("仿生","bio"), Map.entry("分体","echo"),
            Map.entry("研究","status"), Map.entry("路线","main"), Map.entry("演练","drill"),
            Map.entry("留样","sample"), Map.entry("确认","yes"), Map.entry("取消","cancel"),
            Map.entry("觉醒","awake"), Map.entry("使用","act"), Map.entry("造物","build"),
            Map.entry("收回","recall"), Map.entry("关闭","off"), Map.entry("开启","on"),
            Map.entry("筛选面","screen"), Map.entry("工坊","workshop"), Map.entry("简化分体","node"),
            Map.entry("第二身体","body"));
    private StudyWords() {}

    public static boolean shortcut(String text) {
        return text.equalsIgnoreCase("!vm") || text.regionMatches(true,0,"!vm ",0,4);
    }
    public static String encode(String text) {
        String clean = text.trim().toLowerCase(Locale.ROOT);
        if (clean.isEmpty()) return "status";
        if (clean.length() > 96) return "help";
        String[] words = clean.split("\\s+");
        if (words.length > 4) return "help";
        for (int i=0; i<words.length; i++) words[i] = ALIASES.getOrDefault(words[i],words[i]);
        String value = String.join("/", words);
        return value.matches("[a-z0-9_./:|\\-]{1,64}") ? value : "help";
    }
}
