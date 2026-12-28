package com.whitecloud233.modid.omniparticles.settings;
import java.util.List;
/** Text, order, discrete values and per-device defaults from the authored touch menu. */
public final class LayoutChoices {
    public record Row(String id,String label,String initial,List<String> values,List<String> captions){}
    public static final List<Row> ROWS=List.of(
            new Row("size","drawer.omniparticles.layout.size","1.0",List.of("0.8","1.0","1.2","1.4"),List.of("80%","100%","120%","140%")),
            new Row("offset_x","drawer.omniparticles.layout.offset_x","0",List.of("-48","-24","-12","0","12","24","48","96"),List.of("-48","-24","-12","0","12","24","48","96")),
            new Row("offset_y","drawer.omniparticles.layout.offset_y","0",List.of("-48","-24","-12","0","12","24","48"),List.of("-48","-24","-12","0","12","24","48")),
            new Row("show_quick","drawer.omniparticles.layout.show_quick","true",List.of("true","false"),List.of("drawer.omniparticles.layout_value.0","drawer.omniparticles.layout_value.1")),
            new Row("swipes","drawer.omniparticles.layout.swipes","true",List.of("true","false"),List.of("drawer.omniparticles.layout_value.0","drawer.omniparticles.layout_value.1")),
            new Row("sensitivity","drawer.omniparticles.layout.sensitivity","0.5",List.of("0.0","0.25","0.5","0.8","1.2"),List.of("drawer.omniparticles.layout_value.1","0.25","0.5","0.8","1.2")),
            new Row("own_fx","drawer.omniparticles.layout.own_fx","faded",List.of("full","faded","off"),List.of("drawer.omniparticles.layout_value.2","drawer.omniparticles.layout_value.3","drawer.omniparticles.layout_value.4")),
            new Row("input_mode","drawer.omniparticles.layout.input_mode","auto",List.of("auto","touch","pc"),List.of("drawer.omniparticles.layout_value.5","drawer.omniparticles.layout_value.6","drawer.omniparticles.layout_value.7")),
            new Row("first_person_border","drawer.omniparticles.layout.first_person_border","false",List.of("false","true"),List.of("drawer.omniparticles.layout_value.1","drawer.omniparticles.layout_value.0")),
            new Row("menu_font","drawer.omniparticles.layout.menu_font","standard",List.of("compact","standard","large","extra"),List.of("drawer.omniparticles.font.compact","drawer.omniparticles.font.standard","drawer.omniparticles.font.large","drawer.omniparticles.font.extra")),
            new Row("awake_detail","drawer.omniparticles.layout.awakening_quality","auto",List.of("auto","low","high"),
                    List.of("drawer.omniparticles.quality.auto","drawer.omniparticles.quality.low","drawer.omniparticles.quality.high")),
            new Row("hide_awakening_intro","drawer.omniparticles.layout.hide_awakening_intro","false",List.of("false","true"),List.of("drawer.omniparticles.layout_value.0","drawer.omniparticles.layout_value.1")),
            new Row("hide_awakening_water","drawer.omniparticles.layout.hide_awakening_water","false",List.of("false","true"),List.of("drawer.omniparticles.layout_value.0","drawer.omniparticles.layout_value.1")),
            new Row("swell_camera","drawer.omniparticles.layout.swell_camera","soft",List.of("soft","classic","off"),List.of("drawer.omniparticles.layout_value.8","drawer.omniparticles.layout_value.9","drawer.omniparticles.layout_value.10")));
    public static Row find(String k){for(var row:ROWS)if(row.id.equals(k))return row;return null;}
    private LayoutChoices(){}
}
